package name.alexwayfer.customtv.player

/**
 * The app shows or hides the chrome: the player's controls follow once per change. A repeated call
 * with the same state, such as a second expand, does not tap the player again, and a player out of sight
 * ([playerOutOfSight]: its stream hidden for the chat) is not tapped at all.
 */
internal fun chromeChangeSyncsControls(
    headerExpanded: Boolean,
    minimizeControl: Boolean,
    visible: Boolean,
    playerOutOfSight: Boolean,
): Boolean = !playerOutOfSight && (headerExpanded != visible || minimizeControl != visible)

internal enum class PlayerControlsSync { None, Tap, ShowWithoutTap, HideWithoutTap }

/**
 * How the player's controls follow the wanted state, only when they differ from it. On a playing stream a tap toggles
 * them. On a recording, and on a [paused] stream, a tap on the video would also play it, so the page shows or hides
 * the controls without one.
 */
internal fun playerControlsSync(
    recording: Boolean,
    paused: Boolean,
    wanted: Boolean,
    controlsVisible: Boolean,
): PlayerControlsSync =
    when {
        wanted == controlsVisible -> PlayerControlsSync.None
        !recording && !paused -> PlayerControlsSync.Tap
        wanted -> PlayerControlsSync.ShowWithoutTap
        else -> PlayerControlsSync.HideWithoutTap
    }

internal fun playerTapShowsChrome(controlsVisible: Boolean): Boolean = !controlsVisible

internal enum class PlayerTapAction { Ignore, Expand, FollowChrome, SyncChrome }

/**
 * What a tap on the player does to the app's chrome: picture-in-picture and open Twitch menus or dialogs
 * ([settingsMenuOpen]) leave it alone, the mini player expands, and a tap that reached the page lets the chrome
 * follow the player's controls instead of toggling them again.
 */
internal fun playerTapAction(
    inPictureInPicture: Boolean,
    tapExpands: Boolean,
    settingsMenuOpen: Boolean,
    reachedPage: Boolean,
): PlayerTapAction = when {
    inPictureInPicture -> PlayerTapAction.Ignore
    tapExpands -> PlayerTapAction.Expand
    settingsMenuOpen -> PlayerTapAction.Ignore
    reachedPage -> PlayerTapAction.FollowChrome
    else -> PlayerTapAction.SyncChrome
}

/**
 * A tap on a recording's bare video, or on a full screen stream's bare video while [fullscreenChatDoubleTap] watches
 * for a double tap, stays with the app: a recording's page would play or pause on it, and full screen switches the chat
 * mode on a quick second tap. A tap on a button, a note, or an open menu still reaches the page.
 */
internal fun playerTapStaysOffPage(
    recording: Boolean,
    touchOnVideo: Boolean,
    fullscreenChatDoubleTap: Boolean = false,
): Boolean = touchOnVideo && (recording || fullscreenChatDoubleTap)

internal enum class PlayerTouchEnd {
    /** A tap the page gets too, such as on a button; the chrome follows the controls the page toggles with it. */
    PageTap,
    /** A tap only the app gets: it shows or hides the chrome, seeks, or expands the mini player. */
    AppTap,
    /** A tap on a disclosure, such as the audience plaque: the page opens or closes it, and the chrome stays. */
    DisclosureTap,
    /** The finger moved past a tap without starting a drag; the page gets the touch as it is. */
    PageTouch,
    /** The same touch where only the app takes taps: the page, which would pause a recording on it, does not get it. */
    Dropped,
}

/** What a finger lifted from the player without a drag does; [offPage]: a tap there is the app's alone. */
internal fun playerTouchEnd(withinTapSlop: Boolean, offPage: Boolean, onDisclosure: Boolean): PlayerTouchEnd =
    when {
        offPage -> if (withinTapSlop) PlayerTouchEnd.AppTap else PlayerTouchEnd.Dropped
        !withinTapSlop -> PlayerTouchEnd.PageTouch
        onDisclosure -> PlayerTouchEnd.DisclosureTap
        else -> PlayerTouchEnd.PageTap
    }

/**
 * The stream info collapses on a timer, except while something on it, such as a menu, is open, or while the video
 * loads; a video out of sight ([playerOutOfSight]) does not hold it.
 */
internal fun headerCollapseTimerRuns(
    headerExpanded: Boolean,
    minimizeControl: Boolean,
    held: Boolean,
    videoLoading: Boolean,
    playerOutOfSight: Boolean,
): Boolean = !held && (!videoLoading || playerOutOfSight) && (headerExpanded || minimizeControl)

internal enum class ShrinkChrome { Hide, Show, Keep }

/**
 * The chrome hides while the player is shrunk, into the corner or picture-in-picture, and shows in full once the
 * player is back to its full size, so the stream info and the controls come back together.
 */
internal fun chromeOnPlayerShrink(shrunk: Boolean, wasShrunk: Boolean): ShrinkChrome =
    when {
        shrunk -> ShrinkChrome.Hide
        wasShrunk -> ShrinkChrome.Show
        else -> ShrinkChrome.Keep
    }

internal data class ControlsChromeState(
    val headerExpanded: Boolean,
    val minimizeControl: Boolean,
    val minimized: Boolean,
    val playerOutOfSight: Boolean,
    val zoomed: Boolean,
    val settingsMenuOpen: Boolean = false,
)

/**
 * Controls that appear on their own, such as when the video starts, bring the stream info along; not on a player
 * out of sight ([ControlsChromeState.playerOutOfSight]), whose controls show as its stream pauses, on a zoomed
 * picture ([ControlsChromeState.zoomed]), or while a Twitch settings menu or modal
 * ([ControlsChromeState.settingsMenuOpen]) is open.
 */
internal fun controlsShowChrome(controlsVisible: Boolean, state: ControlsChromeState): Boolean {
    val suppressed = state.minimized || state.playerOutOfSight || state.zoomed || state.settingsMenuOpen
    return controlsVisible && !suppressed && !(state.headerExpanded && state.minimizeControl)
}

/**
 * The stream info under the player leaves beside a full screen player, and while the keyboard or the emote picker is
 * open, even with the controls up, so the chat keeps its room.
 */
internal fun streamInfoShownUnderPlayer(fullscreen: Boolean, composerOpen: Boolean): Boolean =
    !fullscreen && !composerOpen

/**
 * Once the timer is over, the stream info still waits while the player's own controls are on screen; not for a player
 * out of sight ([playerOutOfSight]), whose paused page keeps them up.
 */
internal fun headerCollapsesAfterTimer(playerControlsVisible: Boolean, playerOutOfSight: Boolean): Boolean =
    playerOutOfSight || !playerControlsVisible
