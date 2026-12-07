package name.alexwayfer.customtv.chat

import name.alexwayfer.customtv.secondsRoundedUp

internal data class OutgoingRaid(
    val id: String,
    val targetLogin: String,
    val targetDisplayName: String,
    val targetAvatarUrl: String? = null,
    val viewerCount: Int,
    val goAtMillis: Long,
    val leaving: Boolean,
)

internal fun outgoingRaidCreatedId(
    current: OutgoingRaid?,
    event: RaidPubSubEvent,
    dismissedIds: Set<String> = emptySet(),
): String? {
    return when (event) {
        is RaidPubSubEvent.Cancel -> null
        is RaidPubSubEvent.Update -> event.raid.id.takeIf { it != current?.id && it !in dismissedIds }
        is RaidPubSubEvent.Go -> event.raid.id.takeIf { current == null && it !in dismissedIds }
    }
}

internal fun applyRaidEvent(
    current: OutgoingRaid?,
    event: RaidPubSubEvent,
    dismissedIds: Set<String> = emptySet(),
): OutgoingRaid? {
    return when (event) {
        is RaidPubSubEvent.Cancel -> if (current?.id == event.raidId) null else current
        is RaidPubSubEvent.Update ->
            if (event.raid.id in dismissedIds) null else mergeRaid(current, event.raid, keepDeadline = true)
        is RaidPubSubEvent.Go ->
            if (event.raid.id in dismissedIds) null else mergeRaid(current, event.raid, keepDeadline = false)
    }
}

/** A raid the viewer has neither joined nor left yet, while its countdown is still waiting to go. */
internal fun outgoingRaidToJoin(
    raid: OutgoingRaid?,
    joinedIds: Set<String>,
    dismissedIds: Set<String>,
): String? {
    if (raid == null || raid.leaving) return null
    return raid.id.takeIf { it !in joinedIds && it !in dismissedIds }
}

internal fun raidSecondsRemaining(goAtMillis: Long, nowMillis: Long): Int {
    val left = goAtMillis - nowMillis
    if (left <= 0L) return 0
    return secondsRoundedUp(left).toInt()
}

internal fun raidFractionRemaining(goAtMillis: Long, nowMillis: Long, durationMillis: Long): Float {
    if (durationMillis <= 0L) return 0f
    val left = (goAtMillis - nowMillis).coerceAtLeast(0L)
    return (left.toFloat() / durationMillis.toFloat()).coerceIn(0f, 1f)
}

internal fun raidTargetToOpen(currentLogin: String, targetLogin: String): String? {
    val target = targetLogin.trim()
    if (target.isEmpty() || target.equals(currentLogin.trim(), ignoreCase = true)) return null
    return target
}

private fun mergeRaid(current: OutgoingRaid?, incoming: OutgoingRaid, keepDeadline: Boolean): OutgoingRaid {
    if (keepDeadline && current?.id == incoming.id) {
        return incoming.copy(goAtMillis = current.goAtMillis, leaving = current.leaving)
    }
    return incoming
}
