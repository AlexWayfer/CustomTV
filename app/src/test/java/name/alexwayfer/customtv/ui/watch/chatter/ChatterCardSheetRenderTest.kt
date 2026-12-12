package name.alexwayfer.customtv.ui.watch.chatter

import android.app.Application
import android.graphics.Insets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.chat.ChatMessage
import name.alexwayfer.customtv.chat.ChatPart
import name.alexwayfer.customtv.chat.ChatterHistory
import name.alexwayfer.customtv.ui.watch.LocalChatSheetMaxHeightPx
import name.alexwayfer.customtv.ui.watch.LocalPlayerContentHidden
import name.alexwayfer.customtv.ui.ComposeHost
import name.alexwayfer.customtv.ui.renderAtEdgeSizes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import kotlin.math.roundToInt
import android.view.WindowInsets as AndroidWindowInsets

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ChatterCardSheetRenderTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Test
    fun `the card accepts empty and narrow constraints with a keyboard taller than its limit`() {
        compose.renderAtEdgeSizes {
            val height = remember { mutableStateOf(100.dp) }
            Box(
                Modifier.chatterCardHeight(
                    height,
                    sheetInsets = WindowInsets(bottom = 20),
                    imeInsets = WindowInsets(bottom = 600),
                ).fillMaxSize(),
            )
        }
    }

    @Test
    fun `the visible content shrinks by keyboard height beyond the system bar and returns after closing`() {
        var keyboardHeight by mutableStateOf(0.dp)
        compose.setContent {
            val density = LocalDensity.current
            val height = remember { mutableStateOf(600.dp) }
            Box(Modifier.requiredSize(360.dp, 800.dp)) {
                Box(
                    Modifier
                        .testTag(CARD)
                        .chatterCardHeight(
                            height,
                            sheetInsets = WindowInsets(bottom = with(density) { 20.dp.roundToPx() }),
                            imeInsets = WindowInsets(bottom = with(density) { keyboardHeight.roundToPx() }),
                        )
                        .fillMaxSize(),
                )
            }
        }
        assertEquals(600.dp, cardHeight())

        compose.runOnIdle { keyboardHeight = 200.dp }
        assertEquals(420.dp, cardHeight())

        compose.runOnIdle { keyboardHeight = 0.dp }
        assertEquals(600.dp, cardHeight())
    }

    @Test
    @Config(sdk = [35], qualifiers = "w393dp-h800dp")
    fun `the labels save button moves above the keyboard and returns after closing`() {
        val history = MutableStateFlow(ChatterHistory())
        compose.setContent {
            ChatterCardSheet(
                card = ChatterCardRequest(
                    login = "",
                    displayName = "Chatter",
                    userId = "1",
                    badges = emptyList(),
                    badgeUrls = emptyMap(),
                    page = ChatterCardPage.Labels,
                ),
                selfLogin = "viewer",
                chatterHistory = history,
                renderMessage = { _, _ -> },
                onDismiss = {},
                onReply = null,
                onMention = null,
            )
        }
        val saveText = RuntimeEnvironment.getApplication().getString(R.string.chatter_card_labels_save)
        val save = compose.onNodeWithText(saveText)
        val closedBottom = save.getUnclippedBoundsInRoot().bottom

        dispatchKeyboardInset(240.dp)
        val openBottom = save.getUnclippedBoundsInRoot().bottom
        assertTrue("Save moved from $closedBottom to $openBottom", openBottom <= closedBottom - 180.dp)

        dispatchKeyboardInset(0.dp)
        assertEquals(closedBottom, save.getUnclippedBoundsInRoot().bottom)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w393dp-h800dp")
    fun `the sheet leaves composition in the same pass when player content hides`() {
        var hidden by mutableStateOf(false)
        var dismissed = false
        val history = MutableStateFlow(ChatterHistory())
        compose.setContent {
            CompositionLocalProvider(LocalPlayerContentHidden provides hidden) {
                ChatterCardSheet(
                    card = ChatterCardRequest(
                        login = "",
                        displayName = "Chatter",
                        userId = "1",
                        badges = emptyList(),
                        badgeUrls = emptyMap(),
                    ),
                    selfLogin = "viewer",
                    chatterHistory = history,
                    renderMessage = { _, _ -> },
                    onDismiss = { dismissed = true },
                    onReply = null,
                    onMention = null,
                )
            }
        }
        compose.onNodeWithText("Chatter").assertExists()

        compose.runOnIdle { hidden = true }

        compose.onNodeWithText("Chatter").assertDoesNotExist()
        assertTrue(dismissed)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w393dp-h800dp")
    fun `recent messages page fills the chat height even with a single message`() {
        assertPageFillsChatHeight(ChatterCardPage.Messages)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w393dp-h800dp")
    fun `recent mentions page fills the chat height even with a single message`() {
        assertPageFillsChatHeight(ChatterCardPage.Mentions)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w393dp-h800dp")
    fun `opening recent messages from a full-height profile does not dip the sheet top`() {
        val message = ChatMessage(
            id = "m1",
            userLogin = "chatter",
            displayName = "Chatter",
            color = Color.Red,
            rawText = "hi",
            parts = listOf(ChatPart.Text("hi")),
            timestampMillis = 0L,
        )
        val history = MutableStateFlow(ChatterHistory(messages = mapOf("chatter" to listOf(message))))
        compose.setContent {
            // Small enough for the profile to fill it, so the sheet top should stay put across the transition.
            val chatHeightPx = with(LocalDensity.current) { 360.dp.roundToPx() }
            CompositionLocalProvider(LocalChatSheetMaxHeightPx provides { chatHeightPx }) {
                ChatterCardSheet(
                    card = ChatterCardRequest(
                        login = "chatter",
                        displayName = "Chatter",
                        userId = "1",
                        badges = emptyList(),
                        badgeUrls = emptyMap(),
                    ),
                    selfLogin = "viewer",
                    chatterHistory = history,
                    renderMessage = { _, _ -> },
                    onDismiss = {},
                    onReply = null,
                    onMention = null,
                )
            }
        }
        val header = compose.onNodeWithText("Chatter")
        val initialTop = header.getUnclippedBoundsInRoot().top
        val messagesItemText = RuntimeEnvironment.getApplication()
            .getString(R.string.chatter_card_last_messages_count, 1)

        compose.mainClock.autoAdvance = false
        compose.onNodeWithText(messagesItemText).performClick()
        var maxTop = initialTop
        repeat(30) {
            compose.mainClock.advanceTimeBy(16)
            val top = header.getUnclippedBoundsInRoot().top
            if (top > maxTop) maxTop = top
        }
        assertTrue(
            "Expected header top ($initialTop) not to dip during transition, but peaked at $maxTop",
            maxTop <= initialTop + 1.dp,
        )
    }

    private fun assertPageFillsChatHeight(page: ChatterCardPage) {
        val history = MutableStateFlow(ChatterHistory())
        compose.setContent {
            val chatHeightPx = with(LocalDensity.current) { 500.dp.roundToPx() }
            CompositionLocalProvider(LocalChatSheetMaxHeightPx provides { chatHeightPx }) {
                ChatterCardSheet(
                    card = ChatterCardRequest(
                        login = "",
                        displayName = "Chatter",
                        userId = "1",
                        badges = emptyList(),
                        badgeUrls = emptyMap(),
                        page = page,
                    ),
                    selfLogin = "viewer",
                    chatterHistory = history,
                    renderMessage = { _, _ -> },
                    onDismiss = {},
                    onReply = null,
                    onMention = null,
                )
            }
        }
        val backText = RuntimeEnvironment.getApplication().getString(R.string.chatter_card_back_to_profile)
        val backTop = compose.onNodeWithContentDescription(backText).getUnclippedBoundsInRoot().top
        assertTrue("Expected header near top of 500.dp chat sheet, but backTop was $backTop", backTop < 450.dp)
    }

    private fun dispatchKeyboardInset(height: Dp) {
        compose.runOnIdle {
            val decor = requireNotNull(ShadowDialog.getLatestDialog().window).decorView
            val ime = AndroidWindowInsets.Type.ime()
            val bottom = (height.value * decor.resources.displayMetrics.density).roundToInt()
            decor.dispatchApplyWindowInsets(
                AndroidWindowInsets.Builder()
                    .setInsets(ime, Insets.of(0, 0, 0, bottom))
                    .setVisible(ime, bottom > 0)
                    .build(),
            )
        }
    }

    private fun cardHeight(): Dp {
        val bounds = compose.onNodeWithTag(CARD).getUnclippedBoundsInRoot()
        return bounds.bottom - bounds.top
    }

    private companion object {
        const val CARD = "card"
    }
}
