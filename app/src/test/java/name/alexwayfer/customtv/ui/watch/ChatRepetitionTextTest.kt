package name.alexwayfer.customtv.ui.watch

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import name.alexwayfer.customtv.chat.ChatMessage
import name.alexwayfer.customtv.chat.ChatPart
import name.alexwayfer.customtv.chat.copyableText
import name.alexwayfer.customtv.ui.theme.TwitchLive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatRepetitionTextTest {
    @Test
    fun `appends red repetition count before deleted note without including it in copied text`() {
        val message = ChatMessage(
            id = "1",
            userLogin = "spammer",
            displayName = "Spammer",
            color = Color.Green,
            rawText = "привет чат",
            parts = listOf(ChatPart.Text("привет чат")),
            timestampMillis = 0L,
            repetitionCount = 3,
        )
        val annotated = chatMessageText(
            message = message,
            look = testLook(),
            deletedNote = "(deleted)",
            inlineContent = linkedMapOf<String, InlineTextContent>(),
            actions = emptyActions(),
        )

        assertEquals("Spammer: привет чат ×3 (deleted)", annotated.text)
        val markerStart = annotated.text.indexOf("×3")
        assertTrue(
            annotated.spanStyles.any { span ->
                span.item.color == TwitchLive && span.start <= markerStart && span.end >= markerStart + 2
            },
        )
        assertEquals("привет чат", message.copyableText())
    }

    @Test
    fun `leaves ordinary unrepeated messages without a suffix`() {
        val message = ChatMessage(
            id = "1",
            userLogin = "viewer",
            displayName = "Viewer",
            color = Color.Green,
            rawText = "привет чат",
            parts = listOf(ChatPart.Text("привет чат")),
            timestampMillis = 0L,
        )
        val annotated = chatMessageText(
            message = message,
            look = testLook(),
            deletedNote = null,
            inlineContent = linkedMapOf<String, InlineTextContent>(),
            actions = emptyActions(),
        )

        assertEquals("Viewer: привет чат", annotated.text)
    }

    private fun testLook() = ChatMessageLook(
        nickColor = Color.Green,
        actionItalic = false,
        actionColor = false,
        sizes = ChatTextSizes(
            text = 14.sp,
            timestamp = 12.sp,
            emote = 20.dp,
            emoteHeight = 20.sp,
            badge = 16.dp,
            badgeSlotWidth = 18.sp,
            badgeSlotHeight = 16.sp,
        ),
        badgeUrls = emptyMap(),
        chatterLabels = emptyMap(),
        nickColors = emptyMap(),
        readableColors = false,
        linksClickable = false,
        includeAuthor = true,
        timestampText = null,
    )

    private fun emptyActions() = ChatMessageTextActions(
        openAuthor = {},
        longClick = {},
        openLink = {},
        openEmote = {},
        openGif = {},
        closePreview = {},
    )
}
