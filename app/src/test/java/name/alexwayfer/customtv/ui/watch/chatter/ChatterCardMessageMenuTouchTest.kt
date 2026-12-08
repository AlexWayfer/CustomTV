package name.alexwayfer.customtv.ui.watch.chatter

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.ComponentDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.chat.ChatMessage
import name.alexwayfer.customtv.chat.ChatPart
import name.alexwayfer.customtv.chat.ChatterHistory
import name.alexwayfer.customtv.data.LinkPreviewMode
import name.alexwayfer.customtv.ui.ComposeHost
import name.alexwayfer.customtv.ui.watch.ChatAppearance
import name.alexwayfer.customtv.ui.watch.ChatChatterCardHost
import name.alexwayfer.customtv.ui.watch.ChatFeed
import name.alexwayfer.customtv.ui.watch.ChatList
import name.alexwayfer.customtv.ui.watch.ChatListLayout
import name.alexwayfer.customtv.ui.watch.ChatListSettings
import name.alexwayfer.customtv.ui.watch.ChatMentions
import name.alexwayfer.customtv.ui.watch.LocalOnChatMention
import name.alexwayfer.customtv.ui.watch.LocalOnChatPaste
import name.alexwayfer.customtv.ui.watch.LocalSheetKeyboard
import name.alexwayfer.customtv.ui.watch.OneShotRequest
import name.alexwayfer.customtv.ui.watch.SheetKeyboard
import name.alexwayfer.customtv.ui.watch.highlights.TemporaryHighlightPins
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

private const val CARD_NAME = "Chatter"
private const val RECENT_TEXT = "hello from recent"

private val RECENT_MESSAGE = ChatMessage(
    id = "00000000-0000-0000-0000-000000000001",
    userLogin = "chatter",
    displayName = CARD_NAME,
    color = Color.Red,
    rawText = RECENT_TEXT,
    parts = listOf(ChatPart.Text(RECENT_TEXT)),
    timestampMillis = 0L,
)

private val APPEARANCE = ChatAppearance(
    readableColors = false,
    textSize = 14,
    meMessageItalic = false,
    badgeUrls = emptyMap(),
    thirdPartyEmotes = emptyMap(),
    modifierPlatforms = emptySet(),
    platformLogos = emptyMap(),
)

private val SETTINGS = ChatListSettings(
    appearance = APPEARANCE,
    showTimestamps = false,
    smoothScroll = false,
    highlightColor = Color.Yellow,
    channelColor = Color.Magenta,
    highlightRewardCost = 0,
    channelPointsIconUrl = null,
    highlightFirstMessages = false,
    linkPreviewMode = LinkPreviewMode.None,
    mentions = ChatMentions(highlightMentions = false, selfLogin = "viewer", selfDisplayName = "Viewer", emptyList()),
    pinHighlights = false,
    highlightPinSeconds = 0,
)

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w393dp-h800dp")
class ChatterCardMessageMenuTouchTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val app = RuntimeEnvironment.getApplication()
    private var mentioned: Pair<String, String>? = null
    private var pasted: String? = null
    private var repliedId: String? = null

    private fun openRecentMessages() {
        val cardOpen = OneShotRequest(
            ChatterCardRequest(
                login = "",
                displayName = CARD_NAME,
                userId = "1",
                badges = emptyList(),
                badgeUrls = emptyMap(),
                page = ChatterCardPage.Messages,
            ),
        )
        compose.setContent { CardHost(cardOpen) }
        compose.waitForIdle()
    }

    @Composable
    private fun CardHost(cardOpen: OneShotRequest<ChatterCardRequest>) {
        val history = remember {
            MutableStateFlow(ChatterHistory(messages = mapOf("" to listOf(RECENT_MESSAGE))))
        }
        val sheetKeyboard = remember { SheetKeyboard(open = { it() }, onDismiss = {}) }
        CompositionLocalProvider(
            LocalSheetKeyboard provides sheetKeyboard,
            LocalOnChatMention provides { login, name -> mentioned = login to name },
            LocalOnChatPaste provides { text -> pasted = text },
        ) {
            Column(Modifier.size(393.dp, 800.dp)) {
                val feed = ChatFeed(
                    messages = { emptyList() },
                    chatterHistory = history,
                    listState = rememberLazyListState(),
                    highlightPins = remember { TemporaryHighlightPins() },
                    stickToBottom = true,
                    onStickToBottomChange = {},
                    timelineJumpGeneration = 0,
                    replyingToMessageId = null,
                    onReply = { message -> repliedId = message.id },
                    fieldCardOpen = cardOpen,
                )
                ChatChatterCardHost(feed = feed, settings = SETTINGS) {
                    ChatList(
                        feed = feed,
                        settings = SETTINGS,
                        layout = ChatListLayout(topInset = 0.dp),
                        listBottom = {},
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }

    @Test
    fun `long press on recent message opens context menu and copies without nick`() {
        openRecentMessages()

        compose.onNodeWithText(RECENT_TEXT, substring = true)
            .performTouchInput { longClick() }
        compose.waitForIdle()

        compose.onNodeWithText(app.getString(R.string.chat_reply)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.chat_mention)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.chat_copy)).performClick()
        compose.waitForIdle()

        compose.onNodeWithText(app.getString(R.string.chat_copy_without_nick)).performClick()
        compose.waitForIdle()

        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals(RECENT_TEXT, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        compose.onNodeWithText(app.getString(R.string.chat_copy_without_nick)).assertDoesNotExist()
        compose.onNodeWithText(CARD_NAME).assertIsDisplayed()
    }

    @Test
    fun `mention from recent message menu closes the card and mentions the chatter`() {
        openRecentMessages()

        compose.onNodeWithText(RECENT_TEXT, substring = true)
            .performTouchInput { longClick() }
        compose.waitForIdle()

        compose.onNodeWithText(app.getString(R.string.chat_mention)).performClick()
        compose.waitForIdle()

        compose.onNodeWithText(CARD_NAME).assertDoesNotExist()
        assertEquals("chatter" to CARD_NAME, mentioned)
    }

    @Test
    fun `copy and paste from recent message menu closes the card and pastes text`() {
        openRecentMessages()

        compose.onNodeWithText(RECENT_TEXT, substring = true)
            .performTouchInput { longClick() }
        compose.waitForIdle()

        compose.onNodeWithText(app.getString(R.string.chat_copy)).performClick()
        compose.onNodeWithText(app.getString(R.string.chat_copy_and_paste)).performClick()
        compose.waitForIdle()

        compose.onNodeWithText(CARD_NAME).assertDoesNotExist()
        assertEquals(RECENT_TEXT, pasted)
    }

    @Test
    fun `back closes the recent message menu before leaving the recent messages page`() {
        openRecentMessages()

        compose.onNodeWithText(RECENT_TEXT, substring = true)
            .performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText(app.getString(R.string.chat_reply)).assertIsDisplayed()

        compose.runOnIdle {
            val dialog = ShadowDialog.getLatestDialog() as ComponentDialog
            dialog.onBackPressedDispatcher.onBackPressed()
        }
        compose.waitForIdle()

        compose.onNodeWithText(app.getString(R.string.chat_reply)).assertDoesNotExist()
        compose.onNodeWithText(RECENT_TEXT, substring = true).assertIsDisplayed()
        assertEquals(null, repliedId)
    }
}
