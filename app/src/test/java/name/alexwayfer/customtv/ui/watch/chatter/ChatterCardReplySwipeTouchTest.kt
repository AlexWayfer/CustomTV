package name.alexwayfer.customtv.ui.watch.chatter

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import name.alexwayfer.customtv.chat.ChatMessage
import name.alexwayfer.customtv.chat.ChatPart
import name.alexwayfer.customtv.chat.ChatReplySession
import name.alexwayfer.customtv.chat.ChatterHistory
import name.alexwayfer.customtv.chat.replySessionFor
import name.alexwayfer.customtv.data.LinkPreviewMode
import name.alexwayfer.customtv.ui.ComposeHost
import name.alexwayfer.customtv.ui.dragInSteps
import name.alexwayfer.customtv.ui.watch.ChatAppearance
import name.alexwayfer.customtv.ui.watch.ChatChatterCardHost
import name.alexwayfer.customtv.ui.watch.ChatFeed
import name.alexwayfer.customtv.ui.watch.ChatList
import name.alexwayfer.customtv.ui.watch.ChatListLayout
import name.alexwayfer.customtv.ui.watch.ChatListSettings
import name.alexwayfer.customtv.ui.watch.ChatMentions
import name.alexwayfer.customtv.ui.watch.LocalSheetKeyboard
import name.alexwayfer.customtv.ui.watch.OneShotRequest
import name.alexwayfer.customtv.ui.watch.SheetKeyboard
import name.alexwayfer.customtv.ui.watch.highlights.TemporaryHighlightPins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val CARD_NAME = "Chatter"
private const val RECENT_TEXT = "hello from recent"
private const val MENTION_TEXT = "hey chatter look"

private val RECENT_MESSAGE = ChatMessage(
    id = "00000000-0000-0000-0000-000000000001",
    userLogin = "chatter",
    displayName = CARD_NAME,
    color = Color.Red,
    rawText = RECENT_TEXT,
    parts = listOf(ChatPart.Text(RECENT_TEXT)),
    timestampMillis = 0L,
)

private val MENTION_MESSAGE = ChatMessage(
    id = "00000000-0000-0000-0000-000000000002",
    userLogin = "other",
    displayName = "Other",
    color = Color.Blue,
    rawText = MENTION_TEXT,
    parts = listOf(ChatPart.Text(MENTION_TEXT)),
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
// The plain application: the app's own starts its stores and workers, which the chatter card does not need.
@Config(application = Application::class, qualifiers = "w393dp-h800dp")
class ChatterCardReplySwipeTouchTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private var replySession: ChatReplySession? = null
    private var sheetKeyboardDismissed = 0
    private var inputFocused = false

    private fun openCard(page: ChatterCardPage) {
        val cardOpen = OneShotRequest(
            ChatterCardRequest(
                // An empty login skips the network profile fetch while matching the history key.
                login = "",
                displayName = CARD_NAME,
                userId = "1",
                badges = emptyList(),
                badgeUrls = emptyMap(),
                page = page,
            ),
        )
        compose.setContent { CardAndReplyField(cardOpen) }
        compose.waitForIdle()
    }

    @Composable
    private fun CardAndReplyField(cardOpen: OneShotRequest<ChatterCardRequest>) {
        val history = remember {
            MutableStateFlow(
                ChatterHistory(
                    messages = mapOf("" to listOf(RECENT_MESSAGE)),
                    mentions = mapOf("" to listOf(MENTION_MESSAGE)),
                ),
            )
        }
        var session by remember { mutableStateOf<ChatReplySession?>(null) }
        var replyFocusRequest by remember { mutableStateOf<OneShotRequest<Unit>?>(null) }
        val focusRequester = remember { FocusRequester() }
        val sheetKeyboard = remember {
            SheetKeyboard(open = { it() }, onDismiss = { sheetKeyboardDismissed++ })
        }
        LaunchedEffect(replyFocusRequest) {
            replyFocusRequest?.take() ?: return@LaunchedEffect
            focusRequester.requestFocus()
        }
        CompositionLocalProvider(LocalSheetKeyboard provides sheetKeyboard) {
            Column(Modifier.size(393.dp, 800.dp)) {
                val feed = ChatFeed(
                    messages = { emptyList() },
                    chatterHistory = history,
                    listState = rememberLazyListState(),
                    highlightPins = remember { TemporaryHighlightPins() },
                    stickToBottom = true,
                    onStickToBottomChange = {},
                    timelineJumpGeneration = 0,
                    replyingToMessageId = session?.targetId,
                    onReply = { message ->
                        session = replySessionFor(message, listOf(message))
                        replySession = session
                        if (session != null) replyFocusRequest = OneShotRequest(Unit)
                    },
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
                BasicTextField(
                    state = rememberTextFieldState(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { inputFocused = it.isFocused },
                )
            }
        }
    }

    @Test
    fun `swiping left on a recent message in the chatter card closes the card and focuses the reply field`() {
        openCard(ChatterCardPage.Messages)

        compose.dragInSteps(
            compose.onNodeWithText(RECENT_TEXT, substring = true),
            dx = (-12).dp,
            dy = 0.dp,
            steps = 10,
        )

        compose.onNodeWithText(CARD_NAME).assertDoesNotExist()
        assertEquals(RECENT_MESSAGE.id, replySession?.targetId)
        assertEquals(0, sheetKeyboardDismissed)
        assertTrue(inputFocused)
    }

    @Test
    fun `swiping left on a recent mention in the chatter card closes the card and focuses the reply field`() {
        openCard(ChatterCardPage.Mentions)

        compose.dragInSteps(
            compose.onNodeWithText(MENTION_TEXT, substring = true),
            dx = (-12).dp,
            dy = 0.dp,
            steps = 10,
        )

        compose.onNodeWithText(CARD_NAME).assertDoesNotExist()
        assertEquals(MENTION_MESSAGE.id, replySession?.targetId)
        assertEquals(0, sheetKeyboardDismissed)
        assertTrue(inputFocused)
    }

    @Test
    fun `a short swipe left in the chatter card leaves the card open without replying`() {
        openCard(ChatterCardPage.Messages)

        compose.dragInSteps(
            compose.onNodeWithText(RECENT_TEXT, substring = true),
            dx = (-12).dp,
            dy = 0.dp,
            steps = 5,
        )

        compose.onNodeWithText(CARD_NAME).assertIsDisplayed()
        assertNull(replySession)
        assertFalse(inputFocused)
    }
}
