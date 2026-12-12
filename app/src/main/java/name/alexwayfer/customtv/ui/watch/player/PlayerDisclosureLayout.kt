package name.alexwayfer.customtv.ui.watch.player

import name.alexwayfer.customtv.player.DEFAULT_DISCLOSURE_TOP_DP
import name.alexwayfer.customtv.player.PlayerDisclosureRoom
import kotlin.math.roundToInt

private const val DISCLOSURE_EDGE_GAP_DP = 8
private const val DISCLOSURE_BELOW_INFO_GAP_DP = 4
private const val FULLSCREEN_INFO_SIDE_DP = 14
private const val DEFAULT_FULLSCREEN_INFO_HEIGHT_DP = 90

// The chat settings gear and the sleep timer, 44.dp each, plus an 8.dp gap.
private const val FULLSCREEN_DISCLOSURE_END_DP = 96

/** The chat bounds the settings ask for and the player's resting layout around them. */
internal data class SettledFullscreenChat(
    val bounds: FullscreenChatBounds?,
    val rest: FullscreenPlacement,
) {
    val buttonsEndPx: Int get() = fullscreenPlayerButtonsEndPx(bounds, rest)
}

internal fun settledFullscreenChat(
    scene: PlayerScene,
    frame: PlayerFrame,
    layout: FullscreenChatLayout,
): SettledFullscreenChat {
    val bounds = if (scene.fullscreenActive) {
        fullscreenChatBounds(scene.fullscreen.chatMode, scene.fullscreen.chatSide, layout.areaWidthPx)
    } else {
        null
    }
    val rest = fullscreenPlacement(
        bounds = bounds,
        areaWidthPx = layout.areaWidthPx,
        areaHeightPx = frame.maxHeightPx,
        keyboard = FullscreenKeyboard(),
        insets = FullscreenChatInsets(controlBarPx = 0),
    )
    return SettledFullscreenChat(bounds = bounds, rest = rest)
}

/** The room Twitch's audience plaque keeps clear of the video's edges and stream info on this player. */
internal fun playerDisclosureRoom(
    scene: PlayerScene,
    frame: PlayerFrame,
    layout: FullscreenChatLayout,
    density: Float,
): PlayerDisclosureRoom {
    if (!scene.fullscreenActive) return PlayerDisclosureRoom()
    val settled = settledFullscreenChat(scene, frame, layout)
    val infoSlotReserved = !scene.ui.chatComposerOpen && !scene.ui.playerZoomed
    val infoHeightPx = if (!infoSlotReserved) {
        0
    } else {
        scene.ui.fullscreenInfoHeightPx.takeIf { it > 0 }
            ?: (DEFAULT_FULLSCREEN_INFO_HEIGHT_DP * density).roundToInt()
    }
    val overlayChat = if (scene.ui.chatComposerOpen) FullscreenOverlayChatHeight.None else layout.overlayChat
    return fullscreenDisclosureRoom(
        bounds = settled.bounds,
        rest = settled.rest,
        overlayChat = overlayChat,
        density = density,
        infoHeightPx = infoHeightPx,
    )
}

/**
 * Where Twitch's audience plaque sits on a full screen video. While the stream info panel holds the top of the video
 * column ([infoHeightPx] > 0), the plaque drops below the part of that panel that reaches past [FullscreenPlacement.videoY]
 * into the video and steps to the side away from an overlaid chat; when the keyboard or zoom hides the panel, it
 * returns to the top edge clear of the corner buttons and full overlaid chat.
 */
internal fun fullscreenDisclosureRoom(
    bounds: FullscreenChatBounds?,
    rest: FullscreenPlacement,
    overlayChat: FullscreenOverlayChatHeight,
    density: Float,
    infoHeightPx: Int = 0,
): PlayerDisclosureRoom {
    val scale = density.takeIf { it > 0f } ?: 1f
    if (infoHeightPx > 0) {
        return belowStreamInfoDisclosureRoom(bounds, rest, scale, infoHeightPx)
    }
    val startOverlayPx = fullscreenPlayerTopStartPx(bounds, rest, overlayChat)
    val endOverlayPx = if (overlayChat == FullscreenOverlayChatHeight.Full) {
        fullscreenPlayerButtonsEndPx(bounds, rest).coerceAtMost(rest.videoWidth)
    } else {
        0
    }
    return PlayerDisclosureRoom(
        startDp = (startOverlayPx / scale).roundToInt() + DISCLOSURE_EDGE_GAP_DP,
        endDp = (endOverlayPx / scale).roundToInt() + FULLSCREEN_DISCLOSURE_END_DP,
        topDp = DEFAULT_DISCLOSURE_TOP_DP,
        alignStart = false,
    )
}

private fun belowStreamInfoDisclosureRoom(
    bounds: FullscreenChatBounds?,
    rest: FullscreenPlacement,
    scale: Float,
    infoHeightPx: Int,
): PlayerDisclosureRoom {
    val overlapPx = infoHeightPx - rest.videoY
    val topDp = maxOf(
        DEFAULT_DISCLOSURE_TOP_DP,
        (overlapPx / scale).roundToInt() + DISCLOSURE_BELOW_INFO_GAP_DP,
    )
    val overRight = bounds != null && bounds.overPlayer && !bounds.chatOnLeft
    val overLeft = bounds != null && bounds.overPlayer && bounds.chatOnLeft
    val startChatPx = if (overLeft) fullscreenOverlaidChatStartPx(bounds, rest) else 0
    val endChatPx = if (overRight) fullscreenPlayerButtonsEndPx(bounds, rest).coerceAtMost(rest.videoWidth) else 0
    val startDp = if (overLeft) {
        maxOf(FULLSCREEN_INFO_SIDE_DP, (startChatPx / scale).roundToInt() + DISCLOSURE_EDGE_GAP_DP)
    } else {
        FULLSCREEN_INFO_SIDE_DP
    }
    val endDp = if (overRight) {
        maxOf(FULLSCREEN_INFO_SIDE_DP, (endChatPx / scale).roundToInt() + DISCLOSURE_EDGE_GAP_DP)
    } else {
        FULLSCREEN_INFO_SIDE_DP
    }
    return PlayerDisclosureRoom(
        startDp = startDp,
        endDp = endDp,
        topDp = topDp,
        alignStart = overRight,
    )
}
