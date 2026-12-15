package name.alexwayfer.customtv.ui.watch.chatter

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.ChatterAssignmentChannel
import name.alexwayfer.customtv.data.ChatterAssignmentEdit
import name.alexwayfer.customtv.data.ChatterCheckChannel
import name.alexwayfer.customtv.data.ChatterCheckMessage
import name.alexwayfer.customtv.data.ChatterCheckProgress
import name.alexwayfer.customtv.data.ChatterCheckResult
import name.alexwayfer.customtv.data.ChatterLabelIcon
import name.alexwayfer.customtv.data.LabeledChatter
import name.alexwayfer.customtv.ui.ComposeHost
import name.alexwayfer.customtv.ui.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ChatterLabelAssignmentTouchTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private var checked by mutableStateOf(false)
    private var comment by mutableStateOf("saved")

    private fun show(enabled: Boolean) {
        compose.setContent {
            ChatterLabelAssignmentRow(
                label = ChatterLabelIcon("a", "Friend", byteArrayOf()),
                checked = checked,
                enabled = enabled,
                edit = ChatterAssignmentEdit(comment = comment),
                onCheckedChange = { checked = it },
                onEditChange = { comment = it.comment },
            )
        }
    }

    @Test
    fun `checking reveals the field and unchecking then checking retains its draft`() {
        show(enabled = true)
        compose.onNodeWithText(FIELD).assertDoesNotExist()

        compose.onNodeWithText("Friend").performClick()
        compose.onNodeWithText(FIELD).performTextReplacement("draft")
        compose.onNodeWithText("Friend").performClick()
        compose.onNodeWithText(FIELD).assertDoesNotExist()
        compose.onNodeWithText("Friend").performClick()

        compose.onNodeWithText(FIELD).assertTextContains("draft")
        assertEquals("draft", comment)
    }

    @Test
    fun `saving disables the checked label and its comment`() {
        checked = true
        show(enabled = false)

        compose.onNodeWithText("Friend").assertIsNotEnabled()
        compose.onNodeWithText(FIELD).assertIsNotEnabled()
    }

    @Test
    fun `browser login checks show a disabled button and explain why`() {
        compose.setContent {
            ChatterLabelCheck(
                script = "return document.cookie",
                user = LabeledChatter("123", "chatter", "Chatter"),
                channel = null,
                enabled = true,
            )
        }

        compose.onNodeWithText("Check").assertIsNotEnabled()
        compose.onNodeWithText("This check is only available in the Chatter Labels browser extension.").assertExists()
    }

    @Test
    fun `Twitch helper shows the edition specific explanation without experimental login`() {
        compose.setContent {
            ChatterLabelCheck(
                script = "return await twitch.gql(query)",
                user = LabeledChatter("123", "chatter", "Chatter"),
                channel = null,
                enabled = true,
            )
        }

        val message = ApplicationProvider.getApplicationContext<Application>()
            .getString(R.string.chatter_check_twitch_session_required)
        compose.onNodeWithText("Check").assertIsNotEnabled()
        compose.onNodeWithText(message).assertExists()
    }

    @Test
    fun `archive check can be started without Twitch web login`() {
        compose.setContent {
            ChatterLabelCheck(
                script = "return await bestLogs.countMessages(['twitch'])",
                user = LabeledChatter("123", "chatter", "Chatter"),
                channel = null,
                enabled = true,
            )
        }

        compose.onNodeWithText("Check").assertIsEnabled()
    }

    @Test
    fun `running check shows request progress, candidate counts, and live matched messages`() {
        lateinit var report: (ChatterCheckProgress) -> Unit
        val finish = CompletableDeferred<ChatterCheckResult>()
        compose.setContent {
            ChatterLabelCheck(
                script = "return await bestLogs.countMessages(['twitch'])",
                user = LabeledChatter("123", "chatter", "Chatter"),
                channel = ChatterCheckChannel("streamer", "789"),
                enabled = true,
                runner = { _, onProgress ->
                    report = onProgress
                    finish.await()
                },
            )
        }

        compose.onNodeWithText("Check").performClick()
        compose.onNodeWithText("Checking…").assertIsNotEnabled()
        compose.onNodeWithText("Stop").assertIsEnabled()

        compose.runOnIdle { report(ChatterCheckProgress(1, 1, 3, checked = 0, count = 0)) }
        compose.onNodeWithText("1/3")
            .assertIsNotEnabled()
            .assertContentDescriptionEquals("Request 1 of 3")
        compose.onNodeWithText("0 of 0 candidates").assertExists()

        compose.runOnIdle { report(ChatterCheckProgress(2, 2, 3, checked = 1, count = 0)) }
        compose.onNodeWithText("0 of 1 candidate").assertExists()

        val message = ChatterCheckMessage("я видела", "2026-11-12T00:01:00Z", "m1", "789")
        compose.runOnIdle { report(ChatterCheckProgress(3, 3, 4, checked = 14, count = 1, messages = listOf(message))) }
        compose.onNodeWithText("3/4")
            .assertContentDescriptionEquals("Request 3 of 4")
        compose.onNodeWithText("1 of 14 candidates").assertExists()
        compose.onNodeWithText("Messages (1)").assertExists()

        finish.complete(ChatterCheckResult.Done(UiText.Resource(R.string.chatter_check_yes)))
    }

    @Test
    fun `Stop cancels the check, keeps partial results and messages, and allows a fresh check`() {
        lateinit var report: (ChatterCheckProgress) -> Unit
        var runs = 0
        var cancelled = false
        compose.setContent {
            ChatterLabelCheck(
                script = "return await bestLogs.countMessages(['twitch'])",
                user = LabeledChatter("123", "chatter", "Chatter"),
                channel = ChatterCheckChannel("streamer", "789"),
                enabled = true,
                runner = { _, onProgress ->
                    runs++
                    if (runs == 1) {
                        report = onProgress
                        try {
                            awaitCancellation()
                        } finally {
                            cancelled = true
                        }
                    } else {
                        ChatterCheckResult.Done(UiText.Resource(R.string.chatter_check_yes))
                    }
                },
            )
        }

        compose.onNodeWithText("Check").performClick()
        val message = ChatterCheckMessage("я видела", "2026-11-12T00:01:00Z", "m1", "789")
        compose.runOnIdle {
            report(ChatterCheckProgress(1, 2, 5, checked = 3, count = 1, messages = listOf(message)))
        }
        compose.onNodeWithText("Stop").performClick()

        compose.runOnIdle { assertTrue(cancelled) }
        compose.onNodeWithText("Stop").assertDoesNotExist()
        compose.onNodeWithText("1 of 3 candidates").assertExists()
        compose.onNodeWithText("Messages (1)").performClick()
        compose.onNodeWithText("я видела").assertExists()
        compose.onNodeWithText("Close").performClick()

        compose.onNodeWithText("Check").performClick()
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Yes").assertExists()
        compose.onNodeWithText("Check").assertDoesNotExist()
    }

    @Test
    fun `Stop before progress arrives shows Stopped and allows checking again`() {
        var cancelled = false
        compose.setContent {
            ChatterLabelCheck(
                script = "return await bestLogs.countMessages(['twitch'])",
                user = LabeledChatter("123", "chatter", "Chatter"),
                channel = ChatterCheckChannel("streamer", "789"),
                enabled = true,
                runner = { _, _ ->
                    try {
                        awaitCancellation()
                    } finally {
                        cancelled = true
                    }
                },
            )
        }

        compose.onNodeWithText("Check").performClick()
        compose.onNodeWithText("Stop").performClick()

        compose.runOnIdle { assertTrue(cancelled) }
        compose.onNodeWithText("Stopped.").assertExists()
        compose.onNodeWithText("Check").assertIsEnabled()
    }

    @Test
    fun `saving shows a spinner in the disabled Save button and restores the form on failure`() {
        val finish = CompletableDeferred<UiText?>()
        compose.setContent {
            ChatterCardLabelsContent(
                chatter = LabeledChatter("123", "chatter", "Chatter"),
                labels = listOf(ChatterLabelIcon("a", "Friend", byteArrayOf())),
                assigned = emptyList(),
                onBack = null,
                saver = { _, _, _, _, _ -> finish.await() },
            )
        }
        val saveSpinner = hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate) and hasParent(hasText("Save"))

        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNode(saveSpinner).assertDoesNotExist()

        compose.onNodeWithText("Friend").performClick()
        compose.onNodeWithText("Save").assertIsEnabled()
        compose.onNode(saveSpinner).assertDoesNotExist()

        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNode(saveSpinner).assertExists()
        compose.onNodeWithText("Friend").assertIsNotEnabled()

        finish.complete(UiText.Raw("Offline"))
        compose.mainClock.advanceTimeBy(600)

        compose.onNode(saveSpinner).assertDoesNotExist()
        compose.onNodeWithText("Offline").assertExists()
        compose.onNodeWithText("Save").assertIsEnabled()
        compose.onNodeWithText("Friend").assertIsEnabled()
    }

    @Test
    fun `saving success shows Saved! for 1500 ms and returns to disabled Save`() {
        val finish = CompletableDeferred<UiText?>()
        val label = ChatterLabelIcon("a", "Friend", byteArrayOf())
        compose.setContent {
            var assigned by remember { mutableStateOf(emptyList<ChatterLabelIcon>()) }
            ChatterCardLabelsContent(
                chatter = LabeledChatter("123", "chatter", "Chatter"),
                labels = listOf(label),
                assigned = assigned,
                onBack = null,
                saver = { _, _, toSave, _, _ ->
                    val failure = finish.await()
                    if (failure == null) {
                        assigned = if (label.id in toSave) listOf(label) else emptyList()
                    }
                    failure
                },
            )
        }

        compose.onNodeWithText("Friend").performClick()
        compose.onNodeWithText("Save").performClick()
        finish.complete(null)
        compose.mainClock.advanceTimeBy(600)

        compose.onNodeWithText("Saved!").assertIsNotEnabled()
        compose.onNodeWithText("Save").assertDoesNotExist()

        compose.mainClock.advanceTimeBy(1500)

        compose.onNodeWithText("Saved!").assertDoesNotExist()
        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun `editing a label while Saved! is shown clears Saved! immediately`() {
        val label = ChatterLabelIcon("a", "Friend", byteArrayOf())
        compose.setContent {
            var assigned by remember { mutableStateOf(emptyList<ChatterLabelIcon>()) }
            ChatterCardLabelsContent(
                chatter = LabeledChatter("123", "chatter", "Chatter"),
                labels = listOf(label),
                assigned = assigned,
                onBack = null,
                saver = { _, _, toSave, _, _ ->
                    assigned = if (label.id in toSave) listOf(label) else emptyList()
                    null
                },
            )
        }

        compose.onNodeWithText("Friend").performClick()
        compose.onNodeWithText("Save").performClick()
        compose.mainClock.advanceTimeBy(600)

        compose.onNodeWithText("Saved!").assertIsNotEnabled()

        compose.onNodeWithText("Friend").performClick()

        compose.onNodeWithText("Saved!").assertDoesNotExist()
        compose.onNodeWithText("Save").assertIsEnabled()
    }

    @Test
    fun `saving passes the current channel to the saver`() {
        var savedChannel: ChatterAssignmentChannel? = null
        compose.setContent {
            ChatterCardLabelsContent(
                chatter = LabeledChatter("123", "chatter", "Chatter"),
                labels = listOf(ChatterLabelIcon("a", "Friend", byteArrayOf())),
                assigned = emptyList(),
                onBack = null,
                channel = ChatterCheckChannel(login = "Forsen", id = "42"),
                saver = { _, _, _, _, channel ->
                    savedChannel = channel
                    null
                },
            )
        }

        compose.onNodeWithText("Friend").performClick()
        compose.onNodeWithText("Save").performClick()
        compose.mainClock.advanceTimeBy(600)

        assertEquals(ChatterAssignmentChannel(id = "42", login = "forsen"), savedChannel)
    }

    @Test
    fun `toggling Removed resets Faded badge reveals removal reason and passes edits on Save`() {
        var savedEdits: Map<String, ChatterAssignmentEdit> = emptyMap()
        compose.setContent {
            ChatterCardLabelsContent(
                chatter = LabeledChatter("123", "chatter", "Chatter"),
                labels = listOf(ChatterLabelIcon("a", "Friend", byteArrayOf())),
                assigned = listOf(ChatterLabelIcon("a", "Friend", byteArrayOf(), assignedAtMillis = 0L)),
                onBack = null,
                saver = { _, _, _, edits, _ ->
                    savedEdits = edits
                    null
                },
            )
        }

        compose.onNodeWithText("Removal reason (optional)").assertDoesNotExist()
        compose.onNodeWithText("Faded badge").performClick()
        compose.onNodeWithText("Removed").performClick()
        compose.onNodeWithText("Removal reason (optional)").performTextReplacement("Turned toxic")
        compose.onNodeWithText("Faded badge").performClick()
        compose.onNodeWithText("Save").performClick()
        compose.mainClock.advanceTimeBy(600)

        assertEquals(
            mapOf(
                "a" to ChatterAssignmentEdit(
                    comment = "",
                    faded = true,
                    removed = true,
                    removedComment = "Turned toxic",
                ),
            ),
            savedEdits,
        )
    }

    private companion object {
        const val FIELD = "Comment (optional)"
    }
}
