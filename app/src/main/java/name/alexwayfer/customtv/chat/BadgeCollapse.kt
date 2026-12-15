package name.alexwayfer.customtv.chat

import name.alexwayfer.customtv.data.AppSettings
import name.alexwayfer.customtv.data.BADGE_LIMIT_ALL
import name.alexwayfer.customtv.data.BadgeCategory
import name.alexwayfer.customtv.data.ChatterLabelIcon

/** How many places before a chatter's name show, and which icons stay when there are more. */
internal data class BadgeCollapse(
    /** The places shown, with the hidden count in the last one when there are more; null shows them all. */
    val limit: Int?,
    val order: List<BadgeCategory> = BadgeCategory.entries,
    /** Each label's place in the user's list of labels, by ID: when one label fits, the higher one stays. */
    val labelRank: Map<String, Int> = emptyMap(),
)

internal val NoBadgeCollapse = BadgeCollapse(limit = null)

/** The settings' limit and order, with [labels] in the user's order for the places of the labels. */
internal fun badgeCollapse(settings: AppSettings, labels: List<ChatterLabelIcon>): BadgeCollapse = BadgeCollapse(
    limit = settings.badgeLimit.takeIf { it != BADGE_LIMIT_ALL },
    order = settings.badgeOrder,
    labelRank = labels.withIndex().associate { [index, label] -> label.id to index },
)

/** The category of a Twitch badge set. */
internal fun twitchBadgeCategory(setId: String): BadgeCategory = when (setId) {
    in RoleBadgeSets -> BadgeCategory.Role
    "predictions" -> BadgeCategory.Prediction
    "subscriber", "founder" -> BadgeCategory.Subscription
    else -> BadgeCategory.OtherTwitch
}

private val RoleBadgeSets = setOf(
    "broadcaster",
    "moderator",
    "lead_moderator",
    "vip",
    "staff",
    "admin",
    "global_mod",
    "artist-badge",
)

/** The icons before a chatter's name that show, each group in its usual order, and how many are folded away. */
internal data class AuthorIcons(
    val topChatter: Boolean,
    val badges: List<ShownBadge>,
    val labels: List<ChatterLabelIcon>,
    val hidden: Int,
)

/**
 * The icons that show of the [topChatter] badge, the [badges], and the [labels]. Over the limit, the hidden count takes
 * the last place and the categories first in the order take the rest, with only one label among them: the other labels
 * come after every other icon.
 */
internal fun authorIcons(
    topChatter: Boolean,
    badges: List<ShownBadge>,
    labels: List<ChatterLabelIcon>,
    collapse: BadgeCollapse,
): AuthorIcons {
    val visibleLabels = labels.filter { it.shownInChat }
    val slots = buildList {
        if (topChatter) add(BadgeSlot(BadgeCategory.TopChatter))
        badges.forEach { add(BadgeSlot(it.category)) }
        visibleLabels.forEach { add(BadgeSlot(BadgeCategory.Label, collapse.labelRank[it.id] ?: Int.MAX_VALUE)) }
    }
    val shown = shownSlots(slots, collapse)
    val badgesStart = if (topChatter) 1 else 0
    val labelsStart = badgesStart + badges.size
    return AuthorIcons(
        topChatter = topChatter && 0 in shown,
        badges = badges.filterIndexed { index, _ -> badgesStart + index in shown },
        labels = visibleLabels.filterIndexed { index, _ -> labelsStart + index in shown },
        hidden = slots.size - shown.size,
    )
}

private data class BadgeSlot(val category: BadgeCategory, val rank: Int = 0)

private fun shownSlots(slots: List<BadgeSlot>, collapse: BadgeCollapse): Set<Int> {
    val limit = collapse.limit
    if (limit == null || slots.size <= limit) return slots.indices.toSet()
    val kept = (limit - 1).coerceAtLeast(1)
    val priority = collapse.order.withIndex().associate { [index, category] -> category to index }
    // A stable sort: icons of one category and rank keep their order.
    val ranked = slots.indices.sortedWith(
        compareBy({ priority[slots[it].category] ?: Int.MAX_VALUE }, { slots[it].rank }),
    )
    val shown = LinkedHashSet<Int>()
    var labelShown = false
    for (index in ranked) {
        val label = slots[index].category == BadgeCategory.Label
        if (shown.size < kept && !(label && labelShown)) {
            shown += index
            labelShown = labelShown || label
        }
    }
    // The labels passed over fill what is left.
    ranked.filterNot { it in shown }.take(kept - shown.size).forEach { shown += it }
    return shown
}
