package name.alexwayfer.customtv.ui.watch

import name.alexwayfer.customtv.chat.ChatterFollow
import name.alexwayfer.customtv.chat.FollowForChatMode
import name.alexwayfer.customtv.chat.SubForChatMode
import name.alexwayfer.customtv.data.TwitchCategory
import name.alexwayfer.customtv.ui.components.ChannelPreview
import name.alexwayfer.customtv.ui.settings.SettingsScrollTarget

/** Where the stream screen leads: the player's moves and the app's other sections. */
internal data class WatchNavigation(
    val onMinimize: () -> Unit,
    val onExpand: () -> Unit,
    val onClose: () -> Unit,
    /** The full player covers the app, so the section under it may change unseen. */
    val onFullPlayerCovering: () -> Unit,
    val onFullPlayerExpanded: () -> Unit,
    val onMinimizeDragDismissesKeyboard: () -> Unit = {},
    val onLiveStatus: (Boolean) -> Unit = {},
    val onOpenChannel: (ChannelPreview) -> Unit = {},
    val onOpenChannelProfile: (ChannelPreview) -> Unit = {},
    /** Opens the settings at the target; a sheet that opened them is reopened by Back from them. */
    val onOpenSettings: (SettingsScrollTarget, PlayerSheetReturn?) -> Unit = { _, _ -> },
    /** The sheet to reopen as the stream expands from the settings it opened. */
    val sheetReopen: OneShotRequest<PlayerSheetReturn>? = null,
    /** Opens the stream's category in Explore; null in an edition without Explore. */
    val onOpenCategory: ((TwitchCategory) -> Unit)? = null,
    /** The player minimized over a section that opened from it, such as a channel profile or the settings. */
    val onMinimizeOverSection: () -> Unit = {},
    /** Back returns to the channel watched before, which the back stack holds, instead of minimizing. */
    val returnsToPreviousChannel: Boolean = false,
    val onReturnToPreviousChannel: () -> Unit = {},
)

/** The signed-in user, as the stream screen needs them: to send, follow, and pass the chat's modes. */
data class WatchAccount(
    val onLogIn: () -> Unit,
    val signedIn: Boolean = false,
    val userId: String? = null,
    val login: String? = null,
    val displayName: String? = null,
    val raidToken: suspend () -> String? = { null },
    val ownChatterFollow: suspend (broadcasterId: String) -> ChatterFollow? = { null },
    val readOwnFollow: suspend (broadcasterId: String) -> FollowForChatMode = { FollowForChatMode.Unknown },
    val readOwnSubscription: suspend (broadcasterId: String) -> SubForChatMode = { SubForChatMode.Unknown },
    val refreshOwnEmotes: suspend () -> Unit = {},
    val followedChannelIds: Set<String>? = null,
    val onFollowsChanged: () -> Unit = {},
)

/** How the stream screen shows: in picture-in-picture, in the corner, and above the app's navigation bar. */
data class WatchPlacement(
    val inPictureInPicture: Boolean = false,
    val minimized: Boolean = false,
    val hidden: Boolean = false,
    /** Settles straight to full screen or mini without animating into or out of the corner, as behind the settings. */
    val snapCollapse: Boolean = false,
    val appNavigationBarHeightPx: Int = 0,
)
