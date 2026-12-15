package name.alexwayfer.customtv.chat

import name.alexwayfer.customtv.data.AppSettings
import name.alexwayfer.customtv.data.BADGE_LIMIT_ALL
import name.alexwayfer.customtv.data.BadgeCategory
import name.alexwayfer.customtv.data.ChatterLabelAssignmentInfo
import name.alexwayfer.customtv.data.ChatterLabelIcon
import name.alexwayfer.customtv.data.ChatterLabelRemovalInfo
import name.alexwayfer.customtv.data.DEFAULT_BADGE_LIMIT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BadgeCollapseTest {
    private val ignore = label("ignore")
    private val friend = label("friend")
    private val angry = label("angry")
    private val collapse = BadgeCollapse(
        limit = 4,
        labelRank = mapOf(ignore.id to 0, friend.id to 1, angry.id to 2),
    )

    @Test
    fun withoutLimitEveryIconShows() {
        val icons = authorIcons(
            topChatter = true,
            badges = listOf(badge(BadgeCategory.Subscription), badge(BadgeCategory.OtherTwitch)),
            labels = listOf(angry, friend, ignore),
            collapse = NoBadgeCollapse,
        )

        assertTrue(icons.topChatter)
        assertEquals(2, icons.badges.size)
        assertEquals(listOf(angry, friend, ignore), icons.labels)
        assertEquals(0, icons.hidden)
    }

    @Test
    fun limitCountsTheHiddenCounterAsTheLastPlace() {
        val threePlaces = BadgeCollapse(limit = 3)
        val exact = authorIcons(
            topChatter = false,
            badges = listOf(badge(BadgeCategory.Subscription), badge(BadgeCategory.OtherTwitch)),
            labels = listOf(angry),
            collapse = threePlaces,
        )
        val over = authorIcons(
            topChatter = false,
            badges = listOf(
                badge(BadgeCategory.Role),
                badge(BadgeCategory.Subscription),
                badge(BadgeCategory.OtherTwitch),
            ),
            labels = listOf(angry),
            collapse = threePlaces,
        )

        assertEquals(2, exact.badges.size)
        assertEquals(1, exact.labels.size)
        assertEquals(0, exact.hidden)
        assertEquals(1, over.badges.size)
        assertEquals(1, over.labels.size)
        assertEquals(2, over.hidden)
    }

    @Test
    fun crowdedChatterKeepsTopChatterSubscriptionAndTheHighestLabel() {
        val subscription = badge(BadgeCategory.Subscription)
        val icons = authorIcons(
            topChatter = true,
            badges = listOf(subscription, badge(BadgeCategory.OtherTwitch)),
            labels = listOf(angry, ignore, friend),
            collapse = collapse,
        )

        assertTrue(icons.topChatter)
        assertEquals(listOf(subscription), icons.badges)
        assertEquals(listOf(ignore), icons.labels)
        assertEquals(3, icons.hidden)
    }

    @Test
    fun roleAndCustomTvOutrankTopChatterAndSubscription() {
        val moderator = badge(BadgeCategory.Role)
        val customTv = badge(BadgeCategory.CustomTv)
        val icons = authorIcons(
            topChatter = true,
            badges = listOf(moderator, badge(BadgeCategory.Subscription), badge(BadgeCategory.ThirdParty), customTv),
            labels = emptyList(),
            collapse = collapse,
        )

        assertTrue(icons.topChatter)
        assertEquals(listOf(moderator, customTv), icons.badges)
        assertEquals(2, icons.hidden)
    }

    @Test
    fun predictionFollowsTheRoleAndPushesTheSubscriptionOut() {
        val vip = badge(BadgeCategory.Role)
        val prediction = badge(BadgeCategory.Prediction)
        val icons = authorIcons(
            topChatter = false,
            badges = listOf(vip, badge(BadgeCategory.Subscription), prediction),
            labels = listOf(friend, ignore),
            collapse = collapse,
        )

        assertEquals(listOf(vip, prediction), icons.badges)
        assertEquals(listOf(ignore), icons.labels)
        assertEquals(2, icons.hidden)
    }

    @Test
    fun moreLabelsComeAfterEverythingElse() {
        val bits = badge(BadgeCategory.OtherTwitch)
        val icons = authorIcons(
            topChatter = false,
            badges = listOf(bits),
            labels = listOf(angry, friend, ignore, label("unranked")),
            collapse = collapse,
        )

        assertEquals(listOf(bits), icons.badges)
        assertEquals(listOf(friend, ignore), icons.labels)
        assertEquals(2, icons.hidden)
    }

    @Test
    fun labelsAloneFillEveryPlace() {
        val icons = authorIcons(
            topChatter = false,
            badges = emptyList(),
            labels = listOf(angry, friend, ignore, label("unranked"), label("another")),
            collapse = collapse,
        )

        assertEquals(listOf(angry, friend, ignore), icons.labels)
        assertEquals(2, icons.hidden)
    }

    @Test
    fun excludesRemovedLabelsUnlessFadedFromChatAndCollapseLimit() {
        val activeFaded = ChatterLabelIcon(
            "faded",
            "faded",
            byteArrayOf(),
            ChatterLabelAssignmentInfo(faded = true),
        )
        val removedHidden = ChatterLabelIcon(
            "removed",
            "removed",
            byteArrayOf(),
            ChatterLabelAssignmentInfo(removal = ChatterLabelRemovalInfo(removedAtMillis = 100L)),
        )
        val removedFaded = ChatterLabelIcon(
            "removed_faded",
            "removed_faded",
            byteArrayOf(),
            ChatterLabelAssignmentInfo(faded = true, removal = ChatterLabelRemovalInfo(removedAtMillis = 100L)),
        )
        val icons = authorIcons(
            topChatter = false,
            badges = listOf(badge(BadgeCategory.Role)),
            labels = listOf(removedHidden, activeFaded, removedFaded),
            collapse = BadgeCollapse(limit = 3),
        )

        assertEquals(listOf(activeFaded, removedFaded), icons.labels)
        assertEquals(0, icons.hidden)
    }

    @Test
    fun customOrderDecidesWhatStays() {
        val subscription = badge(BadgeCategory.Subscription)
        val bits = badge(BadgeCategory.OtherTwitch)
        val icons = authorIcons(
            topChatter = true,
            badges = listOf(badge(BadgeCategory.Role), subscription, bits, badge(BadgeCategory.Prediction)),
            labels = emptyList(),
            collapse = BadgeCollapse(
                limit = 3,
                order = listOf(BadgeCategory.OtherTwitch, BadgeCategory.Subscription) +
                    BadgeCategory.entries.filterNot {
                        it == BadgeCategory.OtherTwitch || it == BadgeCategory.Subscription
                    },
            ),
        )

        assertFalse(icons.topChatter)
        assertEquals(listOf(subscription, bits), icons.badges)
        assertEquals(3, icons.hidden)
    }

    @Test
    fun settingsGiveTheLimitTheOrderAndTheLabelsPlaces() {
        val labels = listOf(ignore, angry)
        val collapse = badgeCollapse(AppSettings(), labels)

        assertEquals(DEFAULT_BADGE_LIMIT, collapse.limit)
        assertEquals(BadgeCategory.entries, collapse.order)
        assertEquals(mapOf(ignore.id to 0, angry.id to 1), collapse.labelRank)
        assertNull(badgeCollapse(AppSettings(badgeLimit = BADGE_LIMIT_ALL), labels).limit)
    }

    @Test
    fun twitchBadgeSetsFallIntoCategories() {
        listOf("broadcaster", "moderator", "lead_moderator", "vip", "staff", "admin", "global_mod").forEach {
            assertEquals(it, BadgeCategory.Role, twitchBadgeCategory(it))
        }
        assertEquals(BadgeCategory.Prediction, twitchBadgeCategory("predictions"))
        assertEquals(BadgeCategory.Subscription, twitchBadgeCategory("subscriber"))
        assertEquals(BadgeCategory.Subscription, twitchBadgeCategory("founder"))
        listOf("bits", "sub-gifter", "premium", "turbo", "no_audio", "glhf-pledge").forEach {
            assertEquals(it, BadgeCategory.OtherTwitch, twitchBadgeCategory(it))
        }
    }

    @Test
    fun customTvBadgeHasItsOwnCategory() {
        val customTv = ThirdPartyBadge(url = "android.resource://app/1", title = "CustomTV", customTv = true)
        val sevenTv = ThirdPartyBadge(url = "https://7tv/badge", title = "7TV Subscriber")

        val shown = shownBadges(twitch = emptyList(), badgeUrls = emptyMap(), extra = listOf(sevenTv, customTv))

        assertEquals(listOf(BadgeCategory.ThirdParty, BadgeCategory.CustomTv), shown.map { it.category })
    }

    private fun badge(category: BadgeCategory) =
        ShownBadge(url = "https://badge/$category", description = "", category = category)

    private fun label(id: String) = ChatterLabelIcon(id = id, name = id, image = ByteArray(0))
}
