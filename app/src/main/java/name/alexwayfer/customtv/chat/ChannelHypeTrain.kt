package name.alexwayfer.customtv.chat

import name.alexwayfer.customtv.data.booleanOrNull
import name.alexwayfer.customtv.data.instantMillisOrNull
import name.alexwayfer.customtv.data.trimmedText
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/** A hype train is about to start, runs level by level, or has ended and shows its last level. */
internal enum class HypeTrainPhase {
    Approaching,
    Active,
    Ended,
}

/** The viewer who gave the most in one currency during this train. */
internal data class HypeTrainConductor(val source: String, val displayName: String)

internal data class HypeTrainEmote(val id: String, val token: String)

internal data class ChannelHypeTrain(
    val id: String,
    val phase: HypeTrainPhase,
    val level: Int,
    val progress: Int,
    val goal: Int,
    val endsAtMillis: Long,
    val colorHex: String?,
    val conductors: List<HypeTrainConductor>,
    val rewards: List<HypeTrainEmote>,
    val eventsToStart: Int = 0,
    val theme: HypeTrainTheme? = null,
)

/** The share of the current level already filled, from 0 to 100. */
internal fun hypeTrainPercent(train: ChannelHypeTrain): Int =
    if (train.goal <= 0) 0 else (train.progress * 100f / train.goal).roundToInt().coerceIn(0, 100)

internal sealed interface HypeTrainEvent {
    /**
     * Viewers are close to starting a train: [eventsRemaining] more before [endsAtMillis]. [colorHex]
     * is the streamer's creator color, which Twitch shows as a stripe on the approach.
     */
    data class Approaching(
        val eventsRemaining: Int,
        val endsAtMillis: Long,
        val rewards: List<HypeTrainEmote>,
        val colorHex: String? = null,
    ) : HypeTrainEvent

    /** The whole train, as a start, a level-up, or a load from GQL sends it. */
    data class Execution(val train: ChannelHypeTrain) : HypeTrainEvent

    data class SharedConversion(val train: ChannelHypeTrain) : HypeTrainEvent

    /** A contribution moved the train along; it carries no color or conductors. */
    data class Progress(
        val id: String,
        val level: Int,
        val progress: Int,
        val goal: Int,
        val endsAtMillis: Long,
        val rewards: List<HypeTrainEmote>,
    ) : HypeTrainEvent

    data class Conductor(val trainId: String, val conductor: HypeTrainConductor) : HypeTrainEvent

    data class ChannelLeft(val id: String, val channelId: String) : HypeTrainEvent

    data class End(val id: String) : HypeTrainEvent
}

/**
 * How one event changes the train shown. An approach does not replace a running train. Progress
 * and conductors of a train that is not shown start it without the color, which the next level-up
 * brings. The end of another train leaves the current one.
 */
internal fun applyHypeTrainEvent(
    current: ChannelHypeTrain?,
    event: HypeTrainEvent,
    channelId: String? = null,
): ChannelHypeTrain? = when (event) {
    is HypeTrainEvent.Approaching -> if (current?.phase == HypeTrainPhase.Active) {
        current
    } else {
        ChannelHypeTrain(
            id = APPROACHING_ID,
            phase = HypeTrainPhase.Approaching,
            level = 0,
            progress = 0,
            goal = 0,
            endsAtMillis = event.endsAtMillis,
            colorHex = event.colorHex,
            conductors = emptyList(),
            rewards = event.rewards,
            eventsToStart = event.eventsRemaining,
        )
    }
    is HypeTrainEvent.Execution -> event.train
    is HypeTrainEvent.SharedConversion -> if (current?.id == event.train.id) {
        // Conversion frames can arrive after newer progress for this id.
        current.copy(theme = current.theme?.shared())
    } else {
        event.train
    }
    is HypeTrainEvent.Progress -> {
        val base = current?.takeIf { it.id == event.id }
        (base ?: ChannelHypeTrain(event.id, HypeTrainPhase.Active, 0, 0, 0, 0L, null, emptyList(), emptyList())).copy(
            phase = HypeTrainPhase.Active,
            level = event.level,
            progress = event.progress,
            goal = event.goal,
            endsAtMillis = event.endsAtMillis,
            rewards = event.rewards.ifEmpty { base?.rewards.orEmpty() },
        )
    }
    is HypeTrainEvent.Conductor -> if (current?.id == event.trainId) {
        current.copy(conductors = current.conductors.filter { it.source != event.conductor.source } + event.conductor)
    } else {
        current
    }
    is HypeTrainEvent.ChannelLeft -> if (current?.id == event.id && event.channelId == channelId) null else current
    is HypeTrainEvent.End -> if (current?.id == event.id) current.copy(phase = HypeTrainPhase.Ended) else current
}

internal object HypeTrainParser {
    /** A `hype-train-events-v2.<channel id>` PubSub frame; times count from [nowMillis]. */
    fun parseFrame(text: String, nowMillis: Long): HypeTrainEvent? {
        val message = pubSubMessage(text) ?: return null
        val data = message.optJSONObject("data") ?: return null
        return when (message.optString("type")) {
            "hype-train-approaching" -> approaching(data, nowMillis)
            "hype-train-start" -> execution(data, nowMillis)?.let(HypeTrainEvent::Execution)
            "hype-train-level-up" -> execution(data.optJSONObject("hype_train"), nowMillis)
                ?.let(HypeTrainEvent::Execution)
            "hype-train-shared-conversion", "hype-train-shared-merge-trains" ->
                execution(data.optJSONObject("hypeTrain"), nowMillis)?.let(HypeTrainEvent::SharedConversion)
            "hype-train-progression" -> progress(data, nowMillis)
            "hype-train-conductor-update" -> conductor(data)
            "hype-train-shared-channel-left" -> channelLeft(data)
            "hype-train-end" -> data.trimmedText("id")?.let(HypeTrainEvent::End)
            else -> null
        }
    }

    /**
     * A running train in the shape both GQL `channel.hypeTrain.execution` and PubSub starts and
     * level-ups use. The end counts from the train's own update time, so a phone clock that is
     * off does not move the timer.
     */
    fun execution(json: JSONObject?, nowMillis: Long): ChannelHypeTrain? {
        if (json == null) return null
        val id = json.trimmedText("id") ?: return null
        val progress = json.optJSONObject("progress") ?: return null
        val level = progress.optJSONObject("level")
        val remainingMillis = if (progress.has("remainingSeconds")) {
            progress.optLong("remainingSeconds").coerceAtLeast(0L) * 1_000L
        } else {
            val expires = instant(json.trimmedText("expiresAt"))
            val base = instant(json.trimmedText("updatedAt")) ?: nowMillis
            if (expires != null) (expires - base).coerceAtLeast(0L) else 0L
        }
        val ended = json.trimmedText("endedAt") != null || json.booleanOrNull("isActive") == false
        return ChannelHypeTrain(
            id = id,
            phase = if (ended) HypeTrainPhase.Ended else HypeTrainPhase.Active,
            level = level?.optInt("value") ?: 0,
            progress = progress.optInt("progression").coerceAtLeast(0),
            goal = progress.optInt("goal").coerceAtLeast(0),
            endsAtMillis = nowMillis + remainingMillis,
            colorHex = json.optJSONObject("config")?.trimmedText("primaryHexColor"),
            conductors = conductors(json.optJSONArray("conductors")),
            rewards = rewards(level?.optJSONArray("rewards")),
        )
    }

    /**
     * GQL `channel.hypeTrain.approaching`, so a train that is about to start shows when chat opens
     * too. Its end uses the phone clock. `eventsRemaining` reads as one object or a list.
     */
    fun gqlApproaching(json: JSONObject?, nowMillis: Long): ChannelHypeTrain? {
        if (json == null) return null
        val endsAt = instant(json.trimmedText("expiresAt"))?.takeIf { it > nowMillis } ?: return null
        val remaining = json.optJSONArray("eventsRemaining")
            ?.let { list ->
                (0 until list.length()).mapNotNull { list.optJSONObject(it)?.optInt("events") }.minOrNull()
            }
            ?: json.optJSONObject("eventsRemaining")?.optInt("events")
            ?: json.optInt("goal")
        val event = HypeTrainEvent.Approaching(
            eventsRemaining = remaining,
            endsAtMillis = endsAt,
            rewards = rewards(json.optJSONArray("levelOneRewards")),
            colorHex = json.trimmedText("creatorColor"),
        )
        return applyHypeTrainEvent(null, event)
    }

    private fun approaching(data: JSONObject, nowMillis: Long): HypeTrainEvent.Approaching? {
        val remaining = data.optJSONObject("events_remaining_durations") ?: return null
        val events = remaining.keys().asSequence().mapNotNull { it.toIntOrNull() }.minOrNull() ?: return null
        val seconds = remaining.optLong(events.toString()).coerceAtLeast(0L)
        return HypeTrainEvent.Approaching(
            eventsRemaining = events,
            endsAtMillis = nowMillis + seconds * 1_000L,
            rewards = rewards(data.optJSONArray("level_one_rewards")),
            colorHex = data.trimmedText("creator_color"),
        )
    }

    private fun progress(data: JSONObject, nowMillis: Long): HypeTrainEvent.Progress? {
        val id = data.trimmedText("id") ?: return null
        val progress = data.optJSONObject("progress") ?: return null
        val level = progress.optJSONObject("level")
        val endsAtMillis = if (progress.has("remaining_seconds")) {
            nowMillis + progress.optLong("remaining_seconds").coerceAtLeast(0L) * 1_000L
        } else {
            instant(data.trimmedText("expires_at"))?.coerceAtLeast(nowMillis) ?: nowMillis
        }
        return HypeTrainEvent.Progress(
            id = id,
            level = level?.optInt("value") ?: 0,
            progress = progress.optInt("value").coerceAtLeast(0),
            goal = progress.optInt("goal").coerceAtLeast(0),
            endsAtMillis = endsAtMillis,
            rewards = rewards(level?.optJSONArray("rewards")),
        )
    }

    private fun channelLeft(data: JSONObject): HypeTrainEvent.ChannelLeft? {
        val id = data.trimmedText("id") ?: return null
        val channelId = data.optJSONObject("user")?.trimmedText("id") ?: return null
        return HypeTrainEvent.ChannelLeft(id, channelId)
    }

    private fun conductor(data: JSONObject): HypeTrainEvent.Conductor? {
        val source = data.trimmedText("source") ?: return null
        val id = data.trimmedText("id")?.removeSuffix("-$source") ?: return null
        val user = data.optJSONObject("user") ?: return null
        val name = user.trimmedText("display_name") ?: user.trimmedText("login") ?: return null
        return HypeTrainEvent.Conductor(id, HypeTrainConductor(source, name))
    }

    private fun conductors(array: JSONArray?): List<HypeTrainConductor> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val conductor = array.optJSONObject(index) ?: return@mapNotNull null
            val source = conductor.trimmedText("source") ?: return@mapNotNull null
            val user = conductor.optJSONObject("user")
            val name = user?.trimmedText("displayName") ?: user?.trimmedText("login") ?: return@mapNotNull null
            HypeTrainConductor(source, name)
        }
    }

    /** Emote rewards, in either PubSub's flat shape or GQL's nested `emote`; other rewards are skipped. */
    private fun rewards(array: JSONArray?): List<HypeTrainEmote> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val reward = array.optJSONObject(index) ?: return@mapNotNull null
            val emote = reward.optJSONObject("emote")
                ?: reward.takeIf { it.optString("type") == "EMOTE" }
                ?: return@mapNotNull null
            val id = emote.trimmedText("id") ?: return@mapNotNull null
            HypeTrainEmote(id, emote.trimmedText("token").orEmpty())
        }
    }

    private fun instant(raw: String?): Long? =
        raw?.let(::instantMillisOrNull)
}

private const val APPROACHING_ID = "approaching"
