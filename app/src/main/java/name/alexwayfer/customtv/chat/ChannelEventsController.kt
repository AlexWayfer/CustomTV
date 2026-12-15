package name.alexwayfer.customtv.chat

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * How long an ended prediction or hype train stays: the minute Twitch keeps an ended poll before
 * archiving it. Twitch sends no event that hides either of them.
 */
private val ENDED_EVENT_SHOWN = 1.minutes

/**
 * How long past [ChannelHypeTrain.endsAtMillis] a running train waits for a late progression or
 * `hype-train-end` PubSub frame before rechecking GQL and ending itself, matching Twitch's web player.
 */
private val ACTIVE_HYPE_TRAIN_END_GRACE = 15.seconds

/**
 * When a shown hype train hides by itself: an ended one after [ENDED_EVENT_SHOWN], an approach
 * once its time to start runs out. A running train rechecks GQL after [ACTIVE_HYPE_TRAIN_END_GRACE].
 */
internal fun hypeTrainHidesAfter(train: ChannelHypeTrain, nowMillis: Long): Duration? = when (train.phase) {
    HypeTrainPhase.Ended -> ENDED_EVENT_SHOWN
    HypeTrainPhase.Approaching -> (train.endsAtMillis - nowMillis).coerceAtLeast(0L).milliseconds
    HypeTrainPhase.Active -> null
}

internal fun activeHypeTrainOverdueAfter(train: ChannelHypeTrain, nowMillis: Long): Duration? =
    if (train.phase == HypeTrainPhase.Active) {
        (train.endsAtMillis - nowMillis).coerceAtLeast(0L).milliseconds + ACTIVE_HYPE_TRAIN_END_GRACE
    } else {
        null
    }

internal fun resolveOverdueHypeTrain(
    overdue: ChannelHypeTrain,
    reloaded: ChannelHypeTrain?,
    nowMillis: Long,
): ChannelHypeTrain? = when {
    reloaded != null -> reloaded
    nowMillis - overdue.endsAtMillis >= ENDED_EVENT_SHOWN.inWholeMilliseconds -> null
    else -> overdue.copy(phase = HypeTrainPhase.Ended)
}

private fun mergeLoadedHypeTrain(
    current: ChannelHypeTrain?,
    loaded: ChannelHypeTrain?,
    keepEnded: Boolean,
): ChannelHypeTrain? =
    if (keepEnded && loaded == null && current?.phase == HypeTrainPhase.Ended) current else loaded

private fun mergeLoadedPrediction(
    current: ChannelPrediction?,
    loaded: ChannelPrediction?,
    keepEnded: Boolean,
): ChannelPrediction? =
    if (keepEnded && loaded == null && current?.status == ChannelPredictionStatus.Resolved) current else loaded

private fun withSnapshotTheme(current: ChannelHypeTrain?, snapshot: ChannelHypeTrain?): ChannelHypeTrain? {
    val unthemed = current?.takeIf { it.theme == null } ?: return current
    return if (snapshot?.id == unthemed.id && snapshot.theme != null) {
        unthemed.copy(theme = snapshot.theme)
    } else {
        current
    }
}

private fun isSameActiveDeadline(current: ChannelHypeTrain?, target: ChannelHypeTrain): Boolean =
    current?.id == target.id && current.phase == HypeTrainPhase.Active && current.endsAtMillis == target.endsAtMillis

/**
 * The channel's poll, prediction, and hype train over chat. A load brings the ones already
 * running; PubSub brings every change after that. A load that finishes after a PubSub change of
 * the same kind is older than it, so it does not replace it.
 */
internal class ChannelEventsController(
    private val scope: CoroutineScope,
    private val fetch: suspend (String) -> ChannelEvents?,
    private val wait: suspend (Duration) -> Unit = { delay(it) },
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val _events = MutableStateFlow(ChannelEvents())
    val events: StateFlow<ChannelEvents> = _events

    private var channelId: String? = null
    private var poll: ChannelPoll? = null
    private var prediction: ChannelPrediction? = null
    private var hypeTrain: ChannelHypeTrain? = null
    private val hiddenIds = mutableSetOf<String>()
    private val liveIds = mutableSetOf<String>()
    private var pollGeneration = 0
    private var predictionGeneration = 0
    private var hypeTrainGeneration = 0
    private var loadJob: Job? = null
    private var themeJob: Job? = null
    private var lastThemeAttempt: Pair<String, Int>? = null
    private val predictionHide = HideTimer()
    private val hypeTrainHide = HideTimer()

    fun load(channelId: String, keepEnded: Boolean = false) {
        if (this.channelId != channelId) {
            if (keepEnded) return
            clear()
        }
        this.channelId = channelId
        val pollStarted = pollGeneration
        val predictionStarted = predictionGeneration
        val hypeTrainStarted = hypeTrainGeneration
        loadJob?.cancel()
        loadJob = scope.launch {
            val loaded = fetch(channelId)
            if (this@ChannelEventsController.channelId != channelId) return@launch
            if (loaded != null) {
                if (pollGeneration == pollStarted) poll = loaded.poll
                if (predictionGeneration == predictionStarted) {
                    prediction = mergeLoadedPrediction(prediction, loaded.prediction, keepEnded)
                    if (prediction == null) predictionHide.cancel()
                }
                if (hypeTrainGeneration == hypeTrainStarted) {
                    updateHypeTrain(mergeLoadedHypeTrain(hypeTrain, loaded.hypeTrain, keepEnded))
                } else {
                    hypeTrain = withSnapshotTheme(hypeTrain, loaded.hypeTrain)
                }
            } else if (hypeTrainGeneration == hypeTrainStarted && hypeTrain != null) {
                updateHypeTrain(hypeTrain)
            }
            if (hypeTrainGeneration != hypeTrainStarted && hypeTrain?.id != loaded?.hypeTrain?.id) loadMissingTheme()
            publish()
        }
    }

    fun clear() {
        loadJob?.cancel()
        themeJob?.cancel()
        lastThemeAttempt = null
        predictionHide.cancel()
        hypeTrainHide.cancel()
        channelId = null
        poll = null
        prediction = null
        hypeTrain = null
        hiddenIds.clear()
        liveIds.clear()
        pollGeneration++
        predictionGeneration++
        hypeTrainGeneration++
        publish()
    }

    fun onPoll(update: ChannelPoll) {
        pollGeneration++
        liveIds += update.id
        poll = applyPollUpdate(poll, update)
        publish()
    }

    fun onPrediction(update: ChannelPrediction) {
        predictionGeneration++
        liveIds += update.id
        prediction = applyPredictionUpdate(prediction, update)
        publish()
        val current = prediction
        val after = if (current?.status == ChannelPredictionStatus.Resolved) ENDED_EVENT_SHOWN else null
        predictionHide.schedule(current?.id.takeIf { after != null }, after) {
            if (prediction?.id == current?.id) {
                prediction = null
                publish()
            }
        }
    }

    fun onHypeTrain(event: HypeTrainEvent) {
        val previous = hypeTrain
        hypeTrainGeneration++
        val updated = applyHypeTrainEvent(previous, event, channelId)
        if (updated != null && updated !== previous) liveIds += updated.id
        updateHypeTrain(updated)
        val channel = channelId
        val otherChannelLeft = event is HypeTrainEvent.ChannelLeft && updated != null && previous?.id == event.id
        if (otherChannelLeft && channel != null) {
            load(channel, keepEnded = true)
        } else if (loadJob?.isActive != true) {
            loadMissingTheme()
        }
        publish()
    }

    /** PubSub sends the train without the stream categories. One lookup covers all its contributions. */
    private fun loadMissingTheme() {
        val channel = channelId ?: return
        val train = hypeTrain ?: return
        if (train.theme != null || train.phase == HypeTrainPhase.Ended) return
        val key = train.id to train.level
        if (lastThemeAttempt == key || lastThemeAttempt?.first == train.id && themeJob?.isActive == true) return
        themeJob?.cancel()
        lastThemeAttempt = key
        themeJob = scope.launch {
            val snapshot = fetch(channel)?.hypeTrain
            if (channelId == channel && snapshot?.id == train.id) {
                hypeTrain = withSnapshotTheme(hypeTrain, snapshot)
                publish()
            }
        }
    }

    private fun updateHypeTrain(train: ChannelHypeTrain?) {
        val previous = hypeTrain
        if (previous?.id != train?.id) {
            themeJob?.cancel()
            lastThemeAttempt = null
        }
        val next = if (train != null && train.theme == null && previous?.id == train.id) {
            train.copy(theme = previous.theme)
        } else {
            train
        }
        hypeTrain = next
        val nowMillis = now()
        val key = when (next?.phase) {
            HypeTrainPhase.Approaching -> "approaching:${next.id}:${next.endsAtMillis}"
            HypeTrainPhase.Active -> "active:${next.id}:${next.endsAtMillis}"
            HypeTrainPhase.Ended -> "ended:${next.id}"
            null -> null
        }
        val after = next?.let { hypeTrainHidesAfter(it, nowMillis) ?: activeHypeTrainOverdueAfter(it, nowMillis) }
        hypeTrainHide.schedule(key, after) {
            if (next != null) onHypeTrainTimer(next)
        }
    }

    private suspend fun onHypeTrainTimer(scheduled: ChannelHypeTrain) {
        val current = hypeTrain
        if (current?.id != scheduled.id || current.phase != scheduled.phase) return
        if (scheduled.phase != HypeTrainPhase.Active) {
            updateHypeTrain(null)
            publish()
        } else if (isSameActiveDeadline(current, scheduled)) {
            val channel = channelId
            val started = hypeTrainGeneration
            val activeLoad = loadJob?.takeIf { it.isActive }
            val reloaded = when {
                activeLoad != null -> {
                    activeLoad.join()
                    null
                }
                channel != null -> fetch(channel)?.hypeTrain
                else -> null
            }
            if (channelId == channel && hypeTrainGeneration == started) {
                val latest = hypeTrain
                if (latest != null && isSameActiveDeadline(latest, scheduled)) {
                    updateHypeTrain(resolveOverdueHypeTrain(latest, reloaded, now()))
                    publish()
                }
            }
        }
    }

    /** Hides this poll, prediction, or hype train for this viewer; a new one shows again. */
    fun hide(id: String) {
        hiddenIds += id
        publish()
    }

    private fun publish() {
        _events.value = visibleChannelEvents(poll, prediction, hypeTrain, hiddenIds, liveIds.toSet())
    }

    /** One pending hide. A repeat of the same key keeps its first timer; another key replaces it. */
    private inner class HideTimer {
        private var job: Job? = null
        private var key: String? = null
        private var generation = 0

        fun schedule(newKey: String?, after: Duration?, hide: suspend () -> Unit) {
            if (newKey == null || after == null) {
                cancel()
                return
            }
            if (newKey == key) return
            val previous = job
            val run = ++generation
            key = newKey
            val launched = scope.launch {
                wait(after)
                if (generation == run) hide()
            }
            if (generation == run) job = launched
            previous?.cancel()
        }

        fun cancel() {
            generation++
            val previous = job
            job = null
            key = null
            previous?.cancel()
        }
    }
}
