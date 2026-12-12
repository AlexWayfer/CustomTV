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
            PlayerDisclosureRoom(startDp = 52, endDp = 52, topDp = 8, alignStart = false),
            PlayerDisclosureRoom(),
        )
    }

    @Test
    fun inFullScreenWithoutOverlaidChatThePlaqueSitsBelowTheStreamInfoOnTheRight() {
        // 180 px of stream info at density 2 is 90 dp, plus a 4 dp gap; 14 dp matches the panel's side padding.
        val expected = PlayerDisclosureRoom(startDp = 14, endDp = 14, topDp = 94, alignStart = false)
        assertEquals(
            expected,
            room(bounds = null, overlayChat = FullscreenOverlayChatHeight.None),
        )
    }

    @Test
    fun aColumnChatLiftsTheStreamInfoIntoTheTopLetterboxAndRaisesThePlaque() {
        // The 1300 × 731 video centers at videoY = 84 px; only 180 - 84 = 96 px (48 dp) overlaps the video, + 4 dp gap.
        val expected = PlayerDisclosureRoom(startDp = 14, endDp = 14, topDp = 52, alignStart = false)
        assertEquals(
            expected,
            room(bounds = columnRight, overlayChat = FullscreenOverlayChatHeight.None),
        )
        assertEquals(
            expected,
            room(bounds = columnLeft, overlayChat = FullscreenOverlayChatHeight.None),
        )
        // When the top letterbox holds the whole header, the plaque stays 8 dp inside the video's top edge.
        assertEquals(
            PlayerDisclosureRoom(startDp = 14, endDp = 14, topDp = 8, alignStart = false),
            room(bounds = columnRight, overlayChat = FullscreenOverlayChatHeight.None, infoHeightPx = 80),
        )
    }

    @Test
    fun anOverlaidChatOnTheRightMovesThePlaqueBelowTheStreamInfoToTheLeft() {
        // 500 px of right chat over a centered 1600 px video at density 2 is 250 dp, plus an 8 dp gap.
        val expected = PlayerDisclosureRoom(startDp = 14, endDp = 258, topDp = 94, alignStart = true)
        assertEquals(
            expected,
            room(bounds = overlayRight, overlayChat = FullscreenOverlayChatHeight.Compact),
        )
        assertEquals(
            expected,
            room(bounds = overlayRight, overlayChat = FullscreenOverlayChatHeight.Full),
        )
    }

    @Test
    fun anOverlaidChatOnTheLeftKeepsThePlaqueBelowTheStreamInfoOnTheRight() {
        // 500 px of left chat over a centered 1600 px video at density 2 is 250 dp, plus an 8 dp gap.
        val expected = PlayerDisclosureRoom(startDp = 258, endDp = 14, topDp = 94, alignStart = false)
        assertEquals(
            expected,
            room(bounds = overlayLeft, overlayChat = FullscreenOverlayChatHeight.Compact),
        )
        assertEquals(
            expected,
            room(bounds = overlayLeft, overlayChat = FullscreenOverlayChatHeight.Full),
        )
    }

    @Test
    fun typingOrZoomingSuppressesTheStreamInfoAndKeepsThePlaqueAtTheTopClearOfButtons() {
        // Typing shrinks the video beside the chat (`overlayChat = None`), leaving only the corner buttons to clear.
        assertEquals(
            PlayerDisclosureRoom(startDp = 8, endDp = 96, topDp = 8, alignStart = false),
            room(
                bounds = overlayRight,
                overlayChat = FullscreenOverlayChatHeight.None,
                infoHeightPx = 0,
            ),
        )
        assertEquals(
            PlayerDisclosureRoom(startDp = 8, endDp = 96, topDp = 8, alignStart = false),
            room(
                bounds = overlayLeft,
                overlayChat = FullscreenOverlayChatHeight.None,
                infoHeightPx = 0,
            ),
        )
        // Zooming with a full overlaid chat keeps the video behind the chat, so the plaque clears both.
        assertEquals(
            PlayerDisclosureRoom(startDp = 8, endDp = 346, topDp = 8, alignStart = false),
            room(
                bounds = overlayRight,
                overlayChat = FullscreenOverlayChatHeight.Full,
                infoHeightPx = 0,
            ),
        )
        assertEquals(
            PlayerDisclosureRoom(startDp = 258, endDp = 96, topDp = 8, alignStart = false),
            room(
                bounds = overlayLeft,
                overlayChat = FullscreenOverlayChatHeight.Full,
                infoHeightPx = 0,
            ),
        )
    }

    private fun room(
        bounds: FullscreenChatBounds?,
        overlayChat: FullscreenOverlayChatHeight,
        infoHeightPx: Int = 180,
    ): PlayerDisclosureRoom {
        val rest = fullscreenPlacement(
            bounds = bounds,
            areaWidthPx = 2000,
            areaHeightPx = 900,
            keyboard = FullscreenKeyboard(),
            insets = FullscreenChatInsets(controlBarPx = 0),
        )
        return fullscreenDisclosureRoom(
            bounds = bounds,
            rest = rest,
            overlayChat = overlayChat,
            density = 2f,
            infoHeightPx = infoHeightPx,
        )
    }
}
