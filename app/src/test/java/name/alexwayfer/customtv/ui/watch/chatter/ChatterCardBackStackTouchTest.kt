package name.alexwayfer.customtv.ui.watch.chatter

import android.app.Application
import androidx.activity.ComponentDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
import name.alexwayfer.customtv.ui.watch.LocalSheetKeyboard
import name.alexwayfer.customtv.ui.watch.OneShotRequest
import name.alexwayfer.customtv.ui.watch.SheetKeyboard
import name.alexwayfer.customtv.ui.watch.highlights.TemporaryHighlightPins
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

private const val FIRST_LOGIN = "first_chatter_test"
private const val FIRST_NAME = "FirstChatter"
private const val OTHER_LOGIN = "other_chatter_test"
private const val OTHER_NAME = "OtherChatter"
private const val MENTION_TEXT = "@$FIRST_LOGIN look here"

private val MENTION_MESSAGE = ChatMessage(
    id = "00000000-0000-0000-0000-000000000002",
    userLogin = OTHER_LOGIN,
    displayName = OTHER_NAME,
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
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w393dp-h800dp")
class ChatterCardBackStackTouchTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Test
    fun `pressing back from a chatter opened via mentions returns to the mentions page`() {
        val cardOpen = OneShotRequest(
            ChatterCardRequest(
                login = FIRST_LOGIN,
                displayName = FIRST_NAME,
                userId = "1",
                badges = emptyList(),
                badgeUrls = emptyMap(),
            ),
        )
        compose.setContent { MentionsHost(cardOpen) }
        compose.waitForIdle()

        val mentionsItemText = RuntimeEnvironment.getApplication().resources
            .getQuantityString(R.plurals.chatter_card_last_mentions_count, 1, 1)
        compose.onNodeWithText(mentionsItemText).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(MENTION_TEXT, substring = true).assertIsDisplayed()

        compose.onNodeWithText(OTHER_NAME, substring = true)
            .performTouchInput { click(topLeft + Offset(24.dp.toPx(), 10.dp.toPx())) }
        compose.waitForIdle()
        compose.onNodeWithText(OTHER_NAME).assertIsDisplayed()
        compose.onNodeWithText(MENTION_TEXT, substring = true).assertDoesNotExist()

        pressSheetBack()
        compose.waitForIdle()
        compose.onNodeWithText(FIRST_NAME).assertIsDisplayed()
        compose.onNodeWithText(MENTION_TEXT, substring = true).assertIsDisplayed()

        pressSheetBack()
        compose.waitForIdle()
        compose.onNodeWithText(FIRST_NAME).assertIsDisplayed()
        compose.onNodeWithText(MENTION_TEXT, substring = true).assertDoesNotExist()

        pressSheetBack()
        compose.waitForIdle()
        compose.onNodeWithText(FIRST_NAME).assertDoesNotExist()
    }

    private fun pressSheetBack() {
        compose.runOnIdle {
            val dialog = ShadowDialog.getLatestDialog() as ComponentDialog
            dialog.onBackPressedDispatcher.onBackPressed()
        }
    }

    @Composable
    private fun MentionsHost(cardOpen: OneShotRequest<ChatterCardRequest>) {
        val history = remember {
            MutableStateFlow(
                ChatterHistory(
                    mentions = mapOf(FIRST_LOGIN to listOf(MENTION_MESSAGE)),
                ),
            )
        }
        val sheetKeyboard = remember { SheetKeyboard(open = { it() }, onDismiss = {}) }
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
                    replyingToMessageId = null,
                    onReply = null,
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
}
