package name.alexwayfer.customtv.ui.watch.player

import name.alexwayfer.customtv.player.PlayerDisclosureRoom
import kotlin.math.roundToInt

private const val DISCLOSURE_EDGE_GAP_DP = 8

// The chat settings gear and the sleep timer, 44.dp each, plus an 8.dp gap.
private const val FULLSCREEN_DISCLOSURE_END_DP = 96

/** The room Twitch's audience plaque keeps clear of the video's edges on this player. */
internal fun playerDisclosureRoom(
    scene: PlayerScene,
    frame: PlayerFrame,
    layout: FullscreenChatLayout,
    density: Float,
): PlayerDisclosureRoom {
    val settledChat = if (scene.fullscreenActive) {
        fullscreenChatBounds(scene.fullscreen.chatMode, scene.fullscreen.chatSide, layout.areaWidthPx)
    } else {
        null
    }
    val restPlacement = fullscreenPlacement(
        bounds = settledChat,
        areaWidthPx = layout.areaWidthPx,
        areaHeightPx = frame.maxHeightPx,
        keyboard = FullscreenKeyboard(),
        insets = FullscreenChatInsets(controlBarPx = 0),
    )
    return playerDisclosureRoom(
        fullscreen = scene.fullscreenActive,
        bounds = settledChat,
        rest = restPlacement,
        overlayChat = layout.overlayChat,
        density = density,
    )
}

/**
 * How many dp Twitch's audience plaque keeps from the video's left and right edges. Outside full screen it clears
 * the minimize button on the left and the sleep timer on the right. In full screen the minimize button is gone, the
 * sleep timer steps aside for the chat settings gear, and a full overlaid chat pushes the side it covers inward.
 */
internal fun playerDisclosureRoom(
    fullscreen: Boolean,
    bounds: FullscreenChatBounds?,
    rest: FullscreenPlacement,
    overlayChat: FullscreenOverlayChatHeight,
    density: Float,
): PlayerDisclosureRoom {
    if (!fullscreen) return PlayerDisclosureRoom()
    val scale = density.takeIf { it > 0f } ?: 1f
    val startOverlayPx = if (bounds?.coversTopLeft(overlayChat) == true) {
        (rest.chatX + rest.chatWidth - rest.videoX).coerceIn(0, rest.videoWidth)
    } else {
        0
    }
    val endOverlayPx = if (overlayChat == FullscreenOverlayChatHeight.Compact) {
        0
    } else {
        fullscreenPlayerButtonsEndPx(bounds, rest).coerceAtMost(rest.videoWidth)
    }
    return PlayerDisclosureRoom(
        startDp = (startOverlayPx / scale).roundToInt() + DISCLOSURE_EDGE_GAP_DP,
        endDp = (endOverlayPx / scale).roundToInt() + FULLSCREEN_DISCLOSURE_END_DP,
    )
}

private fun FullscreenChatBounds.coversTopLeft(overlayChat: FullscreenOverlayChatHeight): Boolean =
    overPlayer && chatOnLeft && overlayChat == FullscreenOverlayChatHeight.Full
