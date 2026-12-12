package name.alexwayfer.customtv.ui.watch

import androidx.compose.ui.graphics.Color
import name.alexwayfer.customtv.chat.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatListControlsTest {
    @Test
    fun `a row after the last one in view lies below`() {
        assertTrue(chatRowsBelow(lastVisibleIndex = 8, totalItems = 10))
    }

    @Test
    fun `the last row cut by the bottom edge is not a row below`() {
        assertFalse(chatRowsBelow(lastVisibleIndex = 9, totalItems = 10))
    }

    @Test
    fun `an empty list has no rows below`() {
        assertFalse(chatRowsBelow(lastVisibleIndex = null, totalItems = 0))
    }

    @Test
    fun `a chat that stays put with rows below shows the button`() {
        assertTrue(moreMessagesBelowVisible(stickToBottom = false) { true })
    }

    @Test
    fun `a chat stopped by a held row with nothing below hides the button`() {
        assertFalse(moreMessagesBelowVisible(stickToBottom = false) { false })
    }

    @Test
    fun `a following chat hides the button without reading the rows below`() {
        assertFalse(moreMessagesBelowVisible(stickToBottom = true) { error("read rows below") })
    }

    @Test
    fun `paused new message count stays zero until new rows arrive and resets on follow`() {
        val m1 = testMessage("1")
        val m2 = testMessage("2")
        val m3 = testMessage("3")
        val m4 = testMessage("4")
        var state = nextPausedNewMessages(PausedNewMessages(), listOf(m1, m2), following = true)
        assertEquals(PausedNewMessages(count = 0, tailMessageId = "2"), state)

        state = nextPausedNewMessages(state, listOf(m1, m2), following = false)
        assertEquals(PausedNewMessages(count = 0, tailMessageId = "2"), state)

        state = nextPausedNewMessages(state, listOf(m1, m2, m3, m4), following = false)
        assertEquals(PausedNewMessages(count = 2, tailMessageId = "4"), state)

        state = nextPausedNewMessages(state, listOf(m1, m2, m3, m4), following = true)
        assertEquals(PausedNewMessages(count = 0, tailMessageId = "4"), state)
    }

    @Test
    fun `paused new message count keeps growing when older rows drop from the top`() {
        val m2 = testMessage("2")
        val m3 = testMessage("3")
        val m4 = testMessage("4")
        val start = PausedNewMessages(count = 1, tailMessageId = "3")

        val state = nextPausedNewMessages(start, listOf(m2, m3, m4), following = false)
        assertEquals(PausedNewMessages(count = 2, tailMessageId = "4"), state)
    }

    @Test
    fun `paused new message count re-anchors without adding when the tail row is removed`() {
        val m1 = testMessage("1")
        val m2 = testMessage("2")
        val start = PausedNewMessages(count = 3, tailMessageId = "3")

        val state = nextPausedNewMessages(start, listOf(m1, m2), following = false)
        assertEquals(PausedNewMessages(count = 3, tailMessageId = "2"), state)
    }

    @Test
    fun `paused new message count counts rows arriving to a chat paused while empty`() {
        val m1 = testMessage("1")
        val m2 = testMessage("2")
        val start = nextPausedNewMessages(PausedNewMessages(), emptyList(), following = false)

        val state = nextPausedNewMessages(start, listOf(m1, m2), following = false)
        assertEquals(PausedNewMessages(count = 2, tailMessageId = "2"), state)
    }

    private fun testMessage(id: String) = ChatMessage(
        id = id,
        userLogin = "user",
        displayName = "User",
        color = Color.White,
        rawText = "text",
        parts = emptyList(),
        timestampMillis = 1L,
    )
}
