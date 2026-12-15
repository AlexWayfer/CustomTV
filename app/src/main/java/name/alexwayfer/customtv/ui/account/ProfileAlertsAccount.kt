package name.alexwayfer.customtv.ui.account

import name.alexwayfer.customtv.chat.FollowForChatMode

/** What a channel profile reads to show its notification bell when the viewer follows the channel. */
internal class ProfileAlertsAccount(
    val ownUserId: String?,
    val followedIds: Set<String>?,
    val readOwnFollow: suspend (broadcasterId: String) -> FollowForChatMode,
    val onFollowsChanged: () -> Unit,
    val onOpenNotificationSettings: () -> Unit,
)

internal class ProfileAlerts(val visible: Boolean = false)
