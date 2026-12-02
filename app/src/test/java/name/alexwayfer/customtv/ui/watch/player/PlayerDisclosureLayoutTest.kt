package name.alexwayfer.customtv.ui.watch.player

import name.alexwayfer.customtv.data.FullscreenChatMode
import name.alexwayfer.customtv.data.FullscreenChatSide
import name.alexwayfer.customtv.player.PlayerDisclosureRoom
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerDisclosureLayoutTest {
    private val overlayRight = fullscreenChatBounds(FullscreenChatMode.Overlay, FullscreenChatSide.Right, 2000)
    private val overlayLeft = fullscreenChatBounds(FullscreenChatMode.Overlay, FullscreenChatSide.Left, 2000)
    private val columnRight = fullscreenChatBounds(FullscreenChatMode.Column, FullscreenChatSide.Right, 2000)
    private val columnLeft = fullscreenChatBounds(FullscreenChatMode.Column, FullscreenChatSide.Left, 2000)

    @Test
    fun outsideFullScreenThePlaqueClearsTheMinimizeAndSleepTimerButtons() {
        assertEquals(
            PlayerDisclosureRoom(startDp = 52, endDp = 52),
            room(fullscreen = false, bounds = null, overlayChat = FullscreenOverlayChatHeight.None),
        )
    }

    @Test
    fun inFullScreenWithoutOverlaidChatThePlaqueClearsBothTopRightButtons() {
        assertEquals(
            PlayerDisclosureRoom(startDp = 8, endDp = 96),
            room(fullscreen = true, bounds = null, overlayChat = FullscreenOverlayChatHeight.None),
        )
        assertEquals(
            PlayerDisclosureRoom(startDp = 8, endDp = 96),
            room(fullscreen = true, bounds = columnRight, overlayChat = FullscreenOverlayChatHeight.None),
        )
        assertEquals(
            PlayerDisclosureRoom(startDp = 8, endDp = 96),
            room(fullscreen = true, bounds = columnLeft, overlayChat = FullscreenOverlayChatHeight.None),
        )
    }

    @Test
    fun aCompactOverlaidChatLeavesThePlaqueAtTheVideoCorners() {
        assertEquals(
            PlayerDisclosureRoom(startDp = 8, endDp = 96),
            room(fullscreen = true, bounds = overlayRight, overlayChat = FullscreenOverlayChatHeight.Compact),
        )
        assertEquals(
            PlayerDisclosureRoom(startDp = 8, endDp = 96),
            room(fullscreen = true, bounds = overlayLeft, overlayChat = FullscreenOverlayChatHeight.Compact),
        )
    }

    @Test
    fun aFullOverlaidChatOnTheRightPushesThePlaquePastTheShiftedButtons() {
        // 500 px of chat over the right of a centered 1600 px video at density 2 is 250 dp, plus 96 dp for the buttons.
        assertEquals(
            PlayerDisclosureRoom(startDp = 8, endDp = 346),
            room(fullscreen = true, bounds = overlayRight, overlayChat = FullscreenOverlayChatHeight.Full),
        )
    }

    @Test
    fun aFullOverlaidChatOnTheLeftPushesThePlaquesLeftLimitInward() {
        // 500 px of chat over the left of a centered 1600 px video at density 2 is 250 dp, plus an 8 dp gap.
        assertEquals(
            PlayerDisclosureRoom(startDp = 258, endDp = 96),
            room(fullscreen = true, bounds = overlayLeft, overlayChat = FullscreenOverlayChatHeight.Full),
        )
    }

    @Test
    fun typingInAnOverlaidChatKeepsTheRightButtonsRoomAndFreesTheLeft() {
        assertEquals(
            PlayerDisclosureRoom(startDp = 8, endDp = 346),
            room(fullscreen = true, bounds = overlayRight, overlayChat = FullscreenOverlayChatHeight.None),
        )
        assertEquals(
            PlayerDisclosureRoom(startDp = 8, endDp = 96),
            room(fullscreen = true, bounds = overlayLeft, overlayChat = FullscreenOverlayChatHeight.None),
        )
    }

    private fun room(
        fullscreen: Boolean,
        bounds: FullscreenChatBounds?,
        overlayChat: FullscreenOverlayChatHeight,
    ): PlayerDisclosureRoom {
        val rest = fullscreenPlacement(
            bounds = bounds,
            areaWidthPx = 2000,
            areaHeightPx = 900,
            keyboard = FullscreenKeyboard(),
            insets = FullscreenChatInsets(controlBarPx = 0),
        )
        return playerDisclosureRoom(
            fullscreen = fullscreen,
            bounds = bounds,
            rest = rest,
            overlayChat = overlayChat,
            density = 2f,
        )
    }
}
