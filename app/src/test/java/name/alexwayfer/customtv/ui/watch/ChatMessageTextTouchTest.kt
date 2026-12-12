package name.alexwayfer.customtv.ui.watch

import android.app.Application
import android.content.Intent
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.chat.ChatBadge
import name.alexwayfer.customtv.chat.ChatMessage
import name.alexwayfer.customtv.chat.ChatPart
import name.alexwayfer.customtv.ui.ComposeHost
import name.alexwayfer.customtv.ui.watch.chatter.LocalOpenChatterCard
import name.alexwayfer.customtv.ui.watch.chatter.LocalOpenChatterCardLogin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// A file that is not there: the emote's image fails at once, without the network.
private val EMOTE = ChatPart.Emote(name = "Kappa", url = "file:///emotes/kappa.png")
private val MOD_BADGE = ChatBadge("moderator", "1")
private const val USER_MESSAGE = "user_message"
private const val WRAPPED_URL = "https://example.com/a/very-long-modpack-link-path"
private const val TWO_LINE_URL = "https://example.com/a/path"

private val MESSAGE = ChatMessage(
    id = "1",
    userLogin = "viewer",
    displayName = "Viewer",
    color = Color.Red,
    rawText = "hi Kappa",
    parts = listOf(ChatPart.Text("hi "), EMOTE),
    timestampMillis = 0L,
)

private val WRAPPED_LINK_MESSAGE = ChatMessage(
    id = "2",
    userLogin = "viewer",
    displayName = "Viewer",
    color = Color.Red,
    rawText = WRAPPED_URL,
    parts = listOf(ChatPart.Text(WRAPPED_URL)),
    badges = listOf(MOD_BADGE),
    timestampMillis = 0L,
)

private val LOCALIZED_AUTHOR_LINK_MESSAGE = ChatMessage(
    id = "3",
    userLogin = "viewer",
    displayName = "Алекс",
    color = Color.Red,
    rawText = TWO_LINE_URL,
    parts = listOf(ChatPart.Text(TWO_LINE_URL)),
    timestampMillis = 0L,
)

@RunWith(RobolectricTestRunner::class)
// Real text layout and Path bounds, as on the device.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// The plain application: the app's own starts its stores and workers, which a message's text does not need.
@Config(application = Application::class)
class ChatMessageTextTouchTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    /** Writes down what a touch of the message's text did, in order. */
    private val events = mutableListOf<String>()

    private val actions = ChatMessageTextActions(
        openAuthor = { events += "author" },
        longClick = { events += "select" },
        openLink = { events += "link $it" },
        openEmote = { events += "emote ${it.name}" },
        openGif = { events += "gif ${it.name}" },
        closePreview = { events += "close" },
    )

    private fun showPlainMessageText() {
        compose.setContent {
            val look = ChatMessageLook(
                nickColor = MESSAGE.color,
                actionItalic = false,
                actionColor = false,
                sizes = chatTextSizes(textSize = 14.sp, timestampSize = 12.sp, emoteSize = 28.dp, badgeSize = 18.dp),
                badgeUrls = emptyMap(),
                chatterLabels = emptyMap(),
                nickColors = emptyMap(),
                readableColors = false,
                linksClickable = true,
                includeAuthor = true,
                timestampText = null,
            )
            val inlineContent = linkedMapOf<String, InlineTextContent>()
            val text = chatMessageText(MESSAGE, look, deletedNote = null, inlineContent, actions)
            Text(text = text, inlineContent = inlineContent)
        }
    }

    private fun showUserMessage(message: ChatMessage, openCardLogin: String? = null) {
        compose.setContent {
            CompositionLocalProvider(
                LocalOpenChatterCard provides { events += "author ${it.login}" },
                LocalOpenChatterCardLogin provides openCardLogin,
                LocalOnChatLinkClick provides { events += "link $it" },
            ) {
                ChatUserMessage(
                    message = message,
                    readableColors = false,
                    timestampText = null,
                    textSize = 14.sp,
                    timestampSize = 12.sp,
                    lineHeight = 21.sp,
                    emoteSize = 22.dp,
                    gifSize = 96.dp,
                    badgeSize = 16.dp,
                    badgeUrls = mapOf(MOD_BADGE.key to "file:///badges/mod.png"),
                    meMessageItalic = false,
                    modifier = Modifier.width(240.dp).testTag(USER_MESSAGE),
                    onEmoteLongClick = { events += "select" },
                )
            }
        }
    }

    @Test
    fun `the emote is announced by its name`() {
        showPlainMessageText()

        compose.onNodeWithContentDescription(EMOTE.name).assertExists()
    }

    @Test
    fun `a tap on the emote previews it`() {
        showPlainMessageText()

        compose.onNodeWithContentDescription(EMOTE.name).performClick()

        assertEquals(listOf("emote Kappa"), events)
    }

    @Test
    fun `holding the emote selects the message`() {
        showPlainMessageText()

        compose.onNodeWithContentDescription(EMOTE.name).performTouchInput { longClick() }

        assertEquals(listOf("select"), events)
    }

    @Test
    fun `a tap on the author's name opens their card`() {
        showPlainMessageText()

        compose.onNodeWithText(MESSAGE.displayName, substring = true)
            .performTouchInput { click(centerLeft + Offset(4.dp.toPx(), 0f)) }

        assertEquals(listOf("author"), events)
    }

    @Test
    fun `a tap on the author's name above a wrapped link opens their card`() {
        showUserMessage(WRAPPED_LINK_MESSAGE)

        compose.onNodeWithTag(USER_MESSAGE).performTouchInput {
            click(Offset(40.dp.toPx(), 10.dp.toPx()))
            click(Offset(40.dp.toPx(), 19.dp.toPx()))
        }

        assertEquals(listOf("author viewer", "author viewer"), events)
    }

    @Test
    fun `holding the author's name above a wrapped link selects the message`() {
        showUserMessage(WRAPPED_LINK_MESSAGE)

        compose.onNodeWithTag(USER_MESSAGE).performTouchInput {
            longClick(Offset(40.dp.toPx(), 10.dp.toPx()))
        }

        assertEquals(listOf("select"), events)
    }

    @Test
    fun `a tap on a badge before the author's name above a wrapped link opens their card`() {
        showUserMessage(WRAPPED_LINK_MESSAGE)

        compose.onNodeWithContentDescription(MOD_BADGE.setId).performClick()

        assertEquals(listOf("author viewer"), events)
    }

    @Test
    fun `both lines of a wrapped link still open the link`() {
        showUserMessage(WRAPPED_LINK_MESSAGE)

        compose.onNodeWithTag(USER_MESSAGE).performTouchInput {
            click(Offset(150.dp.toPx(), 10.dp.toPx()))
            click(Offset(40.dp.toPx(), 30.dp.toPx()))
        }

        assertEquals(listOf("link $WRAPPED_URL", "link $WRAPPED_URL"), events)
    }

    @Test
    fun `a tap on the login suffix before a two-line link does not open the link`() {
        showUserMessage(LOCALIZED_AUTHOR_LINK_MESSAGE)

        compose.onNodeWithTag(USER_MESSAGE).performTouchInput {
            click(Offset(70.dp.toPx(), 12.dp.toPx()))
        }

        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun `a tap on the author's name in their own chatter card does nothing while holding selects the message`() {
        showUserMessage(WRAPPED_LINK_MESSAGE, openCardLogin = WRAPPED_LINK_MESSAGE.userLogin.uppercase())

        compose.onNodeWithTag(USER_MESSAGE).performTouchInput {
            click(Offset(40.dp.toPx(), 10.dp.toPx()))
            longClick(Offset(40.dp.toPx(), 10.dp.toPx()))
        }

        assertEquals(listOf("select"), events)
    }

    @Test
    fun `a tap on another chatter's name in a chatter card still opens their card`() {
        showUserMessage(WRAPPED_LINK_MESSAGE, openCardLogin = "other_chatter")

        compose.onNodeWithTag(USER_MESSAGE).performTouchInput {
            click(Offset(40.dp.toPx(), 10.dp.toPx()))
        }

        assertEquals(listOf("author viewer"), events)
    }

    @Test
    fun `holding a link offers Share under Copy and opens the system share sheet`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        showUserMessage(WRAPPED_LINK_MESSAGE)

        compose.onNodeWithTag(USER_MESSAGE).performTouchInput {
            longClick(Offset(150.dp.toPx(), 10.dp.toPx()))
        }

        val copyNode = compose.onNodeWithText(app.getString(R.string.chat_copy))
        val shareNode = compose.onNodeWithText(app.getString(R.string.chat_share_link))
        copyNode.assertIsDisplayed()
        shareNode.assertIsDisplayed()
        assertTrue(shareNode.getBoundsInRoot().top >= copyNode.getBoundsInRoot().bottom)

        shareNode.performClick()

        val chooser = Shadows.shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("text/plain", send.type)
        assertEquals(WRAPPED_URL, send.getStringExtra(Intent.EXTRA_TEXT))
        shareNode.assertDoesNotExist()
    }
}
