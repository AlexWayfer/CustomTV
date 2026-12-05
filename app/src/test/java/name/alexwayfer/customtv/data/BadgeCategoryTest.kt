package name.alexwayfer.customtv.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BadgeCategoryTest {
    @Test
    fun defaultOrderPutsRolePredictionAndLabelFirst() {
        assertEquals(
            listOf(
                BadgeCategory.Role,
                BadgeCategory.Prediction,
                BadgeCategory.Label,
                BadgeCategory.CustomTv,
                BadgeCategory.TopChatter,
                BadgeCategory.Subscription,
                BadgeCategory.OtherTwitch,
                BadgeCategory.ThirdParty,
            ),
            badgeOrderFromStored(null),
        )
    }

    @Test
    fun storedOrderRoundTrips() {
        val order = BadgeCategory.entries.reversed()

        assertEquals(order, badgeOrderFromStored(storedBadgeOrder(order)))
    }

    @Test
    fun unknownAndRepeatedNamesAreDroppedAndMissingCategoriesTakeTheirDefaultPlace() {
        val stored = "Subscription,Gone,Role,Subscription,ThirdParty,Label"

        assertEquals(
            listOf(
                BadgeCategory.Subscription,
                BadgeCategory.OtherTwitch,
                BadgeCategory.Role,
                BadgeCategory.Prediction,
                BadgeCategory.ThirdParty,
                BadgeCategory.Label,
                BadgeCategory.CustomTv,
                BadgeCategory.TopChatter,
            ),
            badgeOrderFromStored(stored),
        )
    }

    @Test
    fun missingFirstCategoryGoesToTheTop() {
        assertEquals(BadgeCategory.Role, badgeOrderFromStored("Label,Prediction").first())
    }

    @Test
    fun movingAShownCategoryLeavesAHiddenOneInItsPlace() {
        val order = badgeOrderFromStored(null)
        val shown = order.toSet() - BadgeCategory.TopChatter

        // In the shown list Subscription is fifth and CustomTV fourth.
        val moved = movedBadgeOrder(order, shown, from = 4, to = 3)

        assertEquals(
            listOf(
                BadgeCategory.Role,
                BadgeCategory.Prediction,
                BadgeCategory.Label,
                BadgeCategory.Subscription,
                BadgeCategory.TopChatter,
                BadgeCategory.CustomTv,
                BadgeCategory.OtherTwitch,
                BadgeCategory.ThirdParty,
            ),
            moved,
        )
    }

    @Test
    fun storedLimitClampsIntoTheSliderRangeAndKeepsAll() {
        assertEquals(3, DEFAULT_BADGE_LIMIT)
        assertEquals(DEFAULT_BADGE_LIMIT, badgeLimitFromStored(null))
        assertEquals(BADGE_LIMIT_ALL, badgeLimitFromStored(BADGE_LIMIT_ALL))
        assertEquals(MIN_BADGE_LIMIT, badgeLimitFromStored(1))
        assertEquals(3, badgeLimitFromStored(3))
        assertEquals(MAX_BADGE_LIMIT, badgeLimitFromStored(9))
    }
}
