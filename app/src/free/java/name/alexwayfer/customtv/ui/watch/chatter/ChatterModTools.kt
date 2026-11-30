package name.alexwayfer.customtv.ui.watch.chatter

import name.alexwayfer.customtv.ui.watch.ownBadgesModerate

import name.alexwayfer.customtv.chat.ChatBadge

/** Moderator tools are Premium: the free chatter card only knows whether to show them locked. */
internal class ChatterModTools(val locked: Boolean = false)

/**
 * A moderator of the channel sees Moderation locked on someone else's card, as Premium would offer it there. Twitch
 * takes no action on the broadcaster, so their card has none. [ownBadges] are the user's own in this channel.
 */
internal fun chatterCardModerationLocked(
    ownBadges: List<ChatBadge>?,
    broadcasterId: String?,
    targetUserId: String?,
): Boolean = ownBadgesModerate(ownBadges) &&
    !targetUserId.isNullOrBlank() &&
    targetUserId != broadcasterId
