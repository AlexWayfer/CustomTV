package name.alexwayfer.customtv.ui.watch

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.chat.ChatReplySession
import name.alexwayfer.customtv.chat.ChatThreadEntry
import name.alexwayfer.customtv.chat.ChatterHistory
import name.alexwayfer.customtv.data.ChannelProfile
import name.alexwayfer.customtv.ui.ComposeHost
import name.alexwayfer.customtv.ui.settings.SettingsViewModel
import name.alexwayfer.customtv.ui.watch.highlights.TemporaryHighlightPins
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val THREAD_SESSION = ChatReplySession(
    starterId = "s",
    targetId = "r",
    entries = listOf(
        ChatThreadEntry(id = "s", login = "starter", displayName = "Starter", body = "hi", timestampMillis = 0L),
        ChatThreadEntry(id = "r", login = "replyer", displayName = "Replyer", body = "hello", timestampMillis = 0L),
    ),
)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// The plain application: the app's own starts its stores and workers, which the pane does not need.
@Config(application = Application::class, qualifiers = "w393dp-h800dp")
class ChatPaneThreadChatterCardTouchTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val app = RuntimeEnvironment.getApplication()
    private var closed = 0

    @Test
    fun `clicking a nick in the thread opens the chatter card without closing the thread`() {
        compose.setContent {
            val chatSettingsViewModel = remember { ChatSettingsViewModel(app) }
            val settingsViewModel = remember { SettingsViewModel(app) }
            val sheetKeyboard = remember { SheetKeyboard(open = { it() }, onDismiss = {}) }
            CompositionLocalProvider(LocalSheetKeyboard provides sheetKeyboard) {
                Column(Modifier.size(393.dp, 800.dp)) {
                    ChatPane(
                        channel = "channel",
                        channelProfile = ChannelProfile(
                            id = "1",
                            login = "channel",
                            displayName = "Channel",
                            avatarUrl = null,
                        ),
                        messages = { emptyList() },
                        chatterHistory = MutableStateFlow(ChatterHistory()),
                        badgeUrls = emptyMap(),
                        sevenTvEmotes = emptyMap(),
                        ffzEmotes = emptyMap(),
                        bttvEmotes = emptyMap(),
                        nickColors = { emptyMap() },
                        listState = rememberLazyListState(),
                        highlightPins = remember { TemporaryHighlightPins() },
                        stickToBottom = true,
                        onStickToBottomChange = {},
                        onOpenLink = {},
                        onOpenChatterProfile = {},
                        backgroundAlpha = { 1f },
                        chatSettingsViewModel = chatSettingsViewModel,
                        settingsViewModel = settingsViewModel,
                        belowList = { appearance ->
                            ChatThreadPanel(
                                session = THREAD_SESSION,
                                onChoose = {},
                                onCancel = {},
                                onClose = { closed++ },
                                appearance = appearance,
                            )
                        },
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Replyer: hello", substring = true).performTouchInput {
            click(Offset(x = 20f, y = centerY))
        }
        compose.waitForIdle()

        compose.onNodeWithText(app.getString(R.string.chatter_card_last_messages_count, 0)).assertIsDisplayed()
        assertEquals(0, closed)
        compose.onNodeWithText(app.getString(R.string.chat_thread_with, "Starter")).assertIsDisplayed()
    }
}
