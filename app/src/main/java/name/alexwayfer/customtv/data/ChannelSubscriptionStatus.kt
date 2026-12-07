package name.alexwayfer.customtv.data

import name.alexwayfer.customtv.chat.ChatMessage
import name.alexwayfer.customtv.chat.SubForChatMode
import java.util.concurrent.ConcurrentHashMap

/** Whether the user subscribes to the open channel, as far as the app knows. */
internal enum class ChannelSubscriptionStatus { Unknown, Subscribed, NotSubscribed, OwnChannel, Unavailable }

/** The star shows once the channel is known to offer subscriptions, except on the viewer's own channel. */
internal val ChannelSubscriptionStatus.showsSubscribeButton: Boolean
    get() = this == ChannelSubscriptionStatus.Subscribed || this == ChannelSubscriptionStatus.NotSubscribed

internal fun channelSubscriptionStatus(
    canSubscribe: Boolean?,
    channelId: String?,
    ownUserId: String?,
    subscribed: Boolean = false,
): ChannelSubscriptionStatus = when {
    canSubscribe != true -> ChannelSubscriptionStatus.Unavailable
    channelId.isNullOrBlank() -> ChannelSubscriptionStatus.Unknown
    isOwnChannel(channelId, ownUserId) -> ChannelSubscriptionStatus.OwnChannel
    subscribed -> ChannelSubscriptionStatus.Subscribed
    else -> ChannelSubscriptionStatus.NotSubscribed
}

/**
 * Whether the header star is filled: Helix's answer wins once known, and until it arrives a channel whose subscriber
 * emotes the viewer already holds starts filled while every other subscribable channel starts outlined.
 */
internal fun starShowsSubscribed(
    signedIn: Boolean,
    checked: SubForChatMode,
    emoteSubscribed: Boolean = false,
): Boolean = when {
    !signedIn -> false
    checked == SubForChatMode.Subscribed -> true
    checked == SubForChatMode.NotSubscribed -> false
    else -> emoteSubscribed
}

/**
 * Whether Twitch needs to be asked about the viewer's subscription: on another channel with a known ID while signed
 * in, unless a profile query has already ruled out paid subscriptions and chat is not subscribers-only. Starting
 * before [canSubscribe] arrives lets the Helix check run alongside the profile query on uncached channels.
 */
internal fun channelSubscriptionNeedsRequest(
    canSubscribe: Boolean?,
    subscribersOnly: Boolean,
    signedIn: Boolean,
    channelId: String?,
    ownUserId: String?,
): Boolean {
    if (!signedIn || channelId.isNullOrBlank()) return false
    if (canSubscribe == false && !subscribersOnly) return false
    return !isOwnChannel(channelId, ownUserId)
}

/**
 * Subscription answers already read in this run, keyed by account and broadcaster ID so reopening a channel starts
 * from its last known state on the first frame while a fresh check runs in the background.
 */
internal class ChannelSubscriptionCache {
    private data class Key(val userId: String, val channelId: String)

    private val entries = ConcurrentHashMap<Key, SubForChatMode>()

    fun get(userId: String?, channelId: String?): SubForChatMode {
        val key = keyOrNull(userId, channelId) ?: return SubForChatMode.Unknown
        return entries[key] ?: SubForChatMode.Unknown
    }

    fun put(userId: String?, channelId: String?, mode: SubForChatMode) {
        if (mode == SubForChatMode.Unknown) return
        val key = keyOrNull(userId, channelId) ?: return
        entries[key] = mode
    }

    private fun keyOrNull(userId: String?, channelId: String?): Key? {
        val cleanUser = userId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val cleanChannel = channelId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return Key(cleanUser, cleanChannel)
    }
}

internal val SessionChannelSubscriptions = ChannelSubscriptionCache()

/** A transient failure on a refresh keeps the subscription state already known for this channel. */
internal fun subscriptionAfterRead(previous: SubForChatMode, read: SubForChatMode): SubForChatMode =
    if (read == SubForChatMode.Unknown) previous else read

/** What the subscribers-only chat plaque reads from the shared channel subscription state. */
internal fun subscriptionForChatMode(
    signedIn: Boolean,
    ownsChannel: Boolean,
    checked: SubForChatMode,
): SubForChatMode = when {
    ownsChannel -> SubForChatMode.Unknown
    !signedIn -> SubForChatMode.NotSubscribed
    else -> checked
}

/**
 * Whether the viewer's badges and Twitch emotes should reload: when a channel that was unsubscribed becomes
 * subscribed, or when a live chat notice announces a new subscription during the session.
 */
internal fun subscriptionUnlockedInSession(
    previous: SubForChatMode,
    next: SubForChatMode,
    liveNotice: Boolean = false,
): Boolean {
    if (next != SubForChatMode.Subscribed || previous == SubForChatMode.Subscribed) return false
    return liveNotice || previous == SubForChatMode.NotSubscribed
}

/** Whether a live chat notice announces a subscription for [ownUserId] in the open channel. */
internal fun messageGrantsOwnSubscription(message: ChatMessage, ownUserId: String?): Boolean =
    !ownUserId.isNullOrBlank() && message.subscribedUserId == ownUserId.trim()
