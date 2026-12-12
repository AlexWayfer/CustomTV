package name.alexwayfer.customtv.ui.watch

import android.app.Application
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.ui.ComposeHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ChatMessageMenuTouchTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val app = RuntimeEnvironment.getApplication()

    @Test
    fun copyRowOpensSubmenuWithAllThreeChoicesAndBackReturnsToMainRows() {
        var chosen = ""
        compose.setContent {
            ChatMessageMenuPages(
                onReply = { chosen = "reply" },
                onMention = { chosen = "mention" },
                copy = ChatMessageCopyActions(
                    onWithoutNick = { chosen = "without_nick" },
                    onWithNick = { chosen = "with_nick" },
                    onAndPaste = { chosen = "and_paste" },
                ),
                moderation = emptyList(),
            )
        }

        compose.onNodeWithText(app.getString(R.string.chat_reply)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.chat_mention)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.chat_copy)).performClick()

        compose.onNodeWithText(app.getString(R.string.chat_copy_title)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.chat_reply)).assertDoesNotExist()
        compose.onNodeWithText(app.getString(R.string.chat_copy_without_nick)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.chat_copy_with_nick)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.chat_copy_and_paste)).performClick()
        assertEquals("and_paste", chosen)

        compose.onNodeWithContentDescription(app.getString(R.string.navigate_back)).performClick()
        compose.onNodeWithText(app.getString(R.string.chat_reply)).assertIsDisplayed()
    }

    @Test
    fun copySubmenuHidesAndPasteWhenChatHasNoInputField() {
        var chosen = ""
        compose.setContent {
            ChatMessageMenuPages(
                onReply = null,
                onMention = null,
                copy = ChatMessageCopyActions(
                    onWithoutNick = { chosen = "without_nick" },
                    onWithNick = { chosen = "with_nick" },
                    onAndPaste = null,
                ),
                moderation = emptyList(),
            )
        }

        compose.onNodeWithText(app.getString(R.string.chat_copy)).performClick()
        compose.onNodeWithText(app.getString(R.string.chat_copy_and_paste)).assertDoesNotExist()
        compose.onNodeWithText(app.getString(R.string.chat_copy_with_nick)).performClick()
        assertEquals("with_nick", chosen)
    }

    @Test
    fun moderationRowOpensModerationSubmenuAndBackReturnsToMainRows() {
        var deleted = false
        compose.setContent {
            ChatMessageMenuPages(
                onReply = {},
                onMention = null,
                copy = null,
                moderation = listOf(
                    ChatMessageMenuAction(
                        icon = rememberVectorPainter(Icons.Outlined.Delete),
                        label = "Delete item",
                        onClick = { deleted = true },
                    ),
                ),
            )
        }

        compose.onNodeWithText("Delete item").assertDoesNotExist()
        compose.onNodeWithText(app.getString(R.string.moderation_section)).performClick()

        compose.onNodeWithText(app.getString(R.string.chat_reply)).assertDoesNotExist()
        compose.onNodeWithText("Delete item").assertIsDisplayed()

        compose.onNodeWithContentDescription(app.getString(R.string.navigate_back)).performClick()
        compose.onNodeWithText(app.getString(R.string.chat_reply)).assertIsDisplayed()

        compose.onNodeWithText(app.getString(R.string.moderation_section)).performClick()
        compose.onNodeWithText("Delete item").performClick()
        assertEquals(true, deleted)
    }

    @Test
    fun bottomAnchoredModerationSubmenuSlidesHorizontallyWithoutVerticalDrift() {
        compose.setContent {
            val copy = ChatMessageCopyActions(
                onWithoutNick = {},
                onWithNick = {},
                onAndPaste = {},
            )
            val deleteIcon = rememberVectorPainter(Icons.Outlined.Delete)
            val warnIcon = rememberVectorPainter(Icons.Outlined.Warning)
            val moderation = listOf(
                ChatMessageMenuAction(deleteIcon, "Delete", onClick = {}),
                ChatMessageMenuAction(warnIcon, "Warn", onClick = {}),
                ChatMessageMenuAction(warnIcon, "Timeout", onClick = {}),
                ChatMessageMenuAction(warnIcon, "Ban", onClick = {}),
            )
            val envelope = rememberChatMessageMenuEnvelope(
                hasReply = true,
                hasMention = true,
                copy = copy,
                moderation = moderation,
            )
            ChatPopupEnvelope(
                envelope = envelope,
                anchorsBottom = true,
                onDismiss = {},
                modifier = Modifier.testTag("envelope"),
            ) {
                Surface(modifier = Modifier.testTag("surface")) {
                    ChatMessageMenuPages(
                        onReply = {},
                        onMention = {},
                        copy = copy,
                        moderation = moderation,
                        menuWidthPx = envelope.width,
                        anchorsBottom = true,
                    )
                }
            }
        }

        val envelopeBefore = compose.onNodeWithTag("envelope").fetchSemanticsNode().boundsInRoot
        val surfaceMain = compose.onNodeWithTag("surface").fetchSemanticsNode().boundsInRoot
        assertTrue(surfaceMain.top > envelopeBefore.top)
        assertEquals(envelopeBefore.bottom, surfaceMain.bottom, 0.5f)
        assertEquals(envelopeBefore.width, surfaceMain.width, 0.5f)

        compose.mainClock.autoAdvance = false
        compose.onNodeWithText(app.getString(R.string.moderation_section)).performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(64)

        val deleteMidTop = compose.onNodeWithText("Delete").fetchSemanticsNode().boundsInRoot.top
        val envelopeMid = compose.onNodeWithTag("envelope").fetchSemanticsNode().boundsInRoot
        assertEquals(envelopeBefore, envelopeMid)

        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        val deleteEndTop = compose.onNodeWithText("Delete").fetchSemanticsNode().boundsInRoot.top
        val surfaceMod = compose.onNodeWithTag("surface").fetchSemanticsNode().boundsInRoot
        assertEquals(deleteEndTop, deleteMidTop, 0.5f)
        assertEquals(envelopeBefore.top, surfaceMod.top, 0.5f)
        assertEquals(envelopeBefore.bottom, surfaceMod.bottom, 0.5f)
        assertEquals(envelopeBefore.width, surfaceMod.width, 0.5f)
    }

    @Test
    fun reportRowCallsOnReportFromMainPage() {
        var reported = false
        compose.setContent {
            ChatMessageMenuPages(
                onReply = {},
                onMention = null,
                copy = null,
                onReport = { reported = true },
                moderation = emptyList(),
            )
        }

        compose.onNodeWithText(app.getString(R.string.report_user)).performClick()
        assertTrue(reported)
    }
}
