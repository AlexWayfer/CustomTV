package name.alexwayfer.customtv.data

import androidx.compose.ui.graphics.Color
import name.alexwayfer.customtv.chat.ChatMessage
import name.alexwayfer.customtv.chat.SubForChatMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelSubscriptionStatusTest {
    @Test
    fun unmonetizedOrUnloadedChannelsDoNotShowTheStar() {
        assertEquals(
            ChannelSubscriptionStatus.Unavailable,
            channelSubscriptionStatus(
                canSubscribe = false,
                channelId = "123",
                ownUserId = "456",
                subscribed = false,
            ),
        )
        assertEquals(
            ChannelSubscriptionStatus.Unavailable,
            channelSubscriptionStatus(
                canSubscribe = null,
                channelId = "123",
                ownUserId = null,
                subscribed = false,
            ),
        )
        assertFalse(ChannelSubscriptionStatus.Unavailable.showsSubscribeButton)
    }

    @Test
    fun ownChannelNeverShowsTheStarOrRequestsSubscription() {
        assertEquals(
            ChannelSubscriptionStatus.OwnChannel,
            channelSubscriptionStatus(
                canSubscribe = true,
                channelId = "123",
                ownUserId = "123",
                subscribed = true,
            ),
        )
        assertFalse(ChannelSubscriptionStatus.OwnChannel.showsSubscribeButton)
        assertFalse(
            channelSubscriptionNeedsRequest(
                canSubscribe = true,
                subscribersOnly = true,
                signedIn = true,
                channelId = "123",
                ownUserId = "123",
            ),
        )
    }

    @Test
    fun loggedOutViewerGetsAnUnsubscribedStarWithoutARequest() {
        val subscribed = starShowsSubscribed(
            signedIn = false,
            checked = SubForChatMode.Subscribed,
            emoteSubscribed = true,
        )
        val status = channelSubscriptionStatus(
            canSubscribe = true,
            channelId = "123",
            ownUserId = null,
            subscribed = subscribed,
        )

        assertFalse(subscribed)
        assertEquals(ChannelSubscriptionStatus.NotSubscribed, status)
        assertTrue(status.showsSubscribeButton)
        assertFalse(
            channelSubscriptionNeedsRequest(
                canSubscribe = true,
                subscribersOnly = true,
                signedIn = false,
                channelId = "123",
                ownUserId = null,
            ),
        )
    }

    @Test
    fun signedInViewerShowsOptimisticOrEmoteSeededStarWhileHelixVerifies() {
        val missingId = channelSubscriptionStatus(
            canSubscribe = true,
            channelId = "",
            ownUserId = "456",
            subscribed = starShowsSubscribed(signedIn = true, checked = SubForChatMode.Unknown),
        )
        val optimistic = channelSubscriptionStatus(
            canSubscribe = true,
            channelId = "123",
            ownUserId = "456",
            subscribed = starShowsSubscribed(signedIn = true, checked = SubForChatMode.Unknown),
        )
        val emoteSeeded = channelSubscriptionStatus(
            canSubscribe = true,
            channelId = "123",
            ownUserId = "456",
            subscribed = starShowsSubscribed(
                signedIn = true,
                checked = SubForChatMode.Unknown,
                emoteSubscribed = true,
            ),
        )
        val expiredAfterHelix = channelSubscriptionStatus(
            canSubscribe = true,
            channelId = "123",
            ownUserId = "456",
            subscribed = starShowsSubscribed(
                signedIn = true,
                checked = SubForChatMode.NotSubscribed,
                emoteSubscribed = true,
            ),
        )
        val subscribedWithoutEmotes = channelSubscriptionStatus(
            canSubscribe = true,
            channelId = "123",
            ownUserId = "456",
            subscribed = starShowsSubscribed(
                signedIn = true,
                checked = SubForChatMode.Subscribed,
                emoteSubscribed = false,
            ),
        )

        assertEquals(ChannelSubscriptionStatus.Unknown, missingId)
        assertFalse(missingId.showsSubscribeButton)
        assertEquals(ChannelSubscriptionStatus.NotSubscribed, optimistic)
        assertTrue(optimistic.showsSubscribeButton)
        assertEquals(ChannelSubscriptionStatus.Subscribed, emoteSeeded)
        assertTrue(emoteSeeded.showsSubscribeButton)
        assertEquals(ChannelSubscriptionStatus.NotSubscribed, expiredAfterHelix)
        assertEquals(ChannelSubscriptionStatus.Subscribed, subscribedWithoutEmotes)
    }

    @Test
    fun helixRequestRunsAlongsideProfileQueryUnlessChannelHasNoSubscriptions() {
        assertTrue(
            channelSubscriptionNeedsRequest(
                canSubscribe = true,
                subscribersOnly = false,
                signedIn = true,
                channelId = "123",
                ownUserId = "456",
            ),
        )
        assertTrue(
            channelSubscriptionNeedsRequest(
                canSubscribe = null,
                subscribersOnly = false,
                signedIn = true,
                channelId = "123",
                ownUserId = "456",
            ),
        )
        assertTrue(
            channelSubscriptionNeedsRequest(
                canSubscribe = false,
                subscribersOnly = true,
                signedIn = true,
                channelId = "123",
                ownUserId = "456",
            ),
        )
        assertFalse(
            channelSubscriptionNeedsRequest(
                canSubscribe = false,
                subscribersOnly = false,
                signedIn = true,
                channelId = "123",
                ownUserId = "456",
            ),
        )
        assertFalse(
            channelSubscriptionNeedsRequest(
                canSubscribe = true,
                subscribersOnly = false,
                signedIn = true,
                channelId = "",
                ownUserId = "456",
            ),
        )
    }

    @Test
    fun sessionCacheKeepsKnownSubscriptionsPerAccountAndChannel() {
        val cache = ChannelSubscriptionCache()

        assertEquals(SubForChatMode.Unknown, cache.get("u1", "c1"))

        cache.put(" u1 ", " c1 ", SubForChatMode.Subscribed)
        assertEquals(SubForChatMode.Subscribed, cache.get("u1", "c1"))
        assertEquals(SubForChatMode.Unknown, cache.get("u2", "c1"))
        assertEquals(SubForChatMode.Unknown, cache.get("u1", "c2"))

        cache.put("u1", "c1", SubForChatMode.Unknown)
        assertEquals(SubForChatMode.Subscribed, cache.get("u1", "c1"))

        cache.put("u1", "c1", SubForChatMode.NotSubscribed)
        assertEquals(SubForChatMode.NotSubscribed, cache.get("u1", "c1"))
    }

    @Test
    fun transientFailedRefreshKeepsKnownSubscriptionWhileRealChangeUpdatesIt() {
        assertEquals(
            SubForChatMode.Subscribed,
            subscriptionAfterRead(SubForChatMode.Subscribed, SubForChatMode.Unknown),
        )
        assertEquals(
            SubForChatMode.NotSubscribed,
            subscriptionAfterRead(SubForChatMode.NotSubscribed, SubForChatMode.Unknown),
        )
        assertEquals(
            SubForChatMode.NotSubscribed,
            subscriptionAfterRead(SubForChatMode.Subscribed, SubForChatMode.NotSubscribed),
        )
        assertEquals(
            SubForChatMode.Subscribed,
            subscriptionAfterRead(SubForChatMode.NotSubscribed, SubForChatMode.Subscribed),
        )
    }

    @Test
    fun chatModeSubscriptionReflectsOwnerSignOutAndReadState() {
        assertEquals(
            SubForChatMode.Unknown,
            subscriptionForChatMode(signedIn = true, ownsChannel = true, checked = SubForChatMode.NotSubscribed),
        )
        assertEquals(
            SubForChatMode.NotSubscribed,
            subscriptionForChatMode(signedIn = false, ownsChannel = false, checked = SubForChatMode.Unknown),
        )
        assertEquals(
            SubForChatMode.Subscribed,
            subscriptionForChatMode(signedIn = true, ownsChannel = false, checked = SubForChatMode.Subscribed),
        )
    }

    @Test
    fun badgesAndEmotesReloadOnlyWhenSubscriptionStartsDuringTheSession() {
        assertFalse(subscriptionUnlockedInSession(SubForChatMode.Unknown, SubForChatMode.Subscribed))
        assertTrue(subscriptionUnlockedInSession(SubForChatMode.NotSubscribed, SubForChatMode.Subscribed))
        assertTrue(
            subscriptionUnlockedInSession(SubForChatMode.Unknown, SubForChatMode.Subscribed, liveNotice = true),
        )
        assertFalse(
            subscriptionUnlockedInSession(SubForChatMode.Subscribed, SubForChatMode.Subscribed, liveNotice = true),
        )
        assertFalse(subscriptionUnlockedInSession(SubForChatMode.Subscribed, SubForChatMode.NotSubscribed))
    }

    @Test
    fun liveNoticeGrantsOwnSubscriptionOnlyToMatchingViewer() {
        val message = ChatMessage(
            id = "n1",
            userLogin = "gifter",
            displayName = "Gifter",
            color = Color.Unspecified,
            rawText = "gifted a sub",
            parts = emptyList(),
            timestampMillis = 1L,
            subscribedUserId = "456",
        )

        assertTrue(messageGrantsOwnSubscription(message, ownUserId = "456"))
        assertFalse(messageGrantsOwnSubscription(message, ownUserId = "789"))
        assertFalse(messageGrantsOwnSubscription(message, ownUserId = null))
    }
}
