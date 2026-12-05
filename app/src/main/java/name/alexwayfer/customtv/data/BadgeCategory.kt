package name.alexwayfer.customtv.data

/** A kind of icon before a chatter's name. The entries are in the default order, the most important first. */
enum class BadgeCategory {
    /** The broadcaster, a moderator, a VIP, or Twitch staff. */
    Role,
    Prediction,
    Label,
    CustomTv,
    TopChatter,
    Subscription,
    OtherTwitch,

    /** 7TV, FFZ, and BTTV badges. */
    ThirdParty,
}

/** Every icon before a name shows, with none folded into a count. */
internal const val BADGE_LIMIT_ALL = 0
internal const val MIN_BADGE_LIMIT = 2
internal const val DEFAULT_BADGE_LIMIT = 3
internal const val MAX_BADGE_LIMIT = 5

internal fun badgeLimitFromStored(stored: Int?): Int = when (stored) {
    null -> DEFAULT_BADGE_LIMIT
    BADGE_LIMIT_ALL -> BADGE_LIMIT_ALL
    else -> stored.coerceIn(MIN_BADGE_LIMIT, MAX_BADGE_LIMIT)
}

/**
 * The order saved as [storedBadgeOrder]. A name no longer known is dropped, and a category it lacks, such as one added
 * in a later version, goes after the one it follows by default.
 */
internal fun badgeOrderFromStored(stored: String?): List<BadgeCategory> {
    val byName = BadgeCategory.entries.associateBy { it.name }
    val order = stored.orEmpty().split(',').mapNotNull { byName[it.trim()] }.distinct().toMutableList()
    BadgeCategory.entries.forEachIndexed { index, category ->
        if (category !in order) {
            val previous = BadgeCategory.entries.subList(0, index).lastOrNull { it in order }
            order.add(previous?.let { order.indexOf(it) + 1 } ?: 0, category)
        }
    }
    return order
}

internal fun storedBadgeOrder(order: List<BadgeCategory>): String = order.joinToString(",") { it.name }

/**
 * [order] after a drag in a list that shows only the [shown] categories moved one [from] a place [to] another; a
 * category the list does not show keeps its place.
 */
internal fun movedBadgeOrder(
    order: List<BadgeCategory>,
    shown: Set<BadgeCategory>,
    from: Int,
    to: Int,
): List<BadgeCategory> {
    val visible = order.filter { it in shown }.toMutableList()
    visible.add(to, visible.removeAt(from))
    val moved = visible.iterator()
    return order.map { if (it in shown) moved.next() else it }
}
