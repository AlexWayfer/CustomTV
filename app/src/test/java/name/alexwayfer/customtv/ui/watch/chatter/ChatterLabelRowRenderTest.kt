package name.alexwayfer.customtv.ui.watch.chatter

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.test.core.app.ApplicationProvider
import name.alexwayfer.customtv.data.ChatterAssignmentChannel
import name.alexwayfer.customtv.data.ChatterAssignmentEdit
import name.alexwayfer.customtv.data.ChatterLabelAssignmentInfo
import name.alexwayfer.customtv.data.ChatterLabelIcon
import name.alexwayfer.customtv.data.ChatterLabelRemovalInfo
import name.alexwayfer.customtv.ui.ComposeHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ChatterLabelRowRenderTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Test
    fun `the saved comment appears between the label name and the assignment date`() {
        val label = ChatterLabelIcon("a", "Friend", byteArrayOf(), assignedAtMillis = 0L, comment = "Helpful chatter")
        val locale = ApplicationProvider.getApplicationContext<Application>().resources.configuration.locales[0]
        val date = formatChatterLabelAssignedAt(0L, locale)
        compose.setContent { ChatterLabelRow(label) }

        val nameBounds = compose.onNodeWithText(label.name).getUnclippedBoundsInRoot()
        val commentBounds = compose.onNodeWithText(label.comment).getUnclippedBoundsInRoot()
        val dateBounds = compose.onNodeWithText(date).getUnclippedBoundsInRoot()
        assertTrue(nameBounds.bottom <= commentBounds.top)
        assertTrue(commentBounds.bottom <= dateBounds.top)
    }

    @Test
    fun `a comment without an assignment date updates and disappears when cleared`() {
        var label by mutableStateOf(ChatterLabelIcon("a", "Friend", byteArrayOf(), comment = "  Original comment  "))
        compose.setContent { ChatterLabelRow(label) }

        compose.onNodeWithText("Original comment").assertExists()
        compose.runOnIdle { label = ChatterLabelIcon("a", "Friend", byteArrayOf(), comment = "Edited comment") }
        compose.onNodeWithText("Original comment").assertDoesNotExist()
        compose.onNodeWithText("Edited comment").assertExists()
        compose.runOnIdle { label = ChatterLabelIcon("a", "Friend", byteArrayOf(), comment = "  ") }
        compose.onNodeWithText("Edited comment").assertDoesNotExist()
        compose.onNodeWithText("  ").assertDoesNotExist()
    }

    @Test
    fun `the assignment editor shows its draft without repeating the saved comment`() {
        val label = ChatterLabelIcon("a", "Friend", byteArrayOf(), comment = "Saved comment")
        compose.setContent {
            ChatterLabelAssignmentRow(
                label = label,
                checked = true,
                enabled = true,
                edit = ChatterAssignmentEdit(comment = "Draft comment"),
                onCheckedChange = {},
                onEditChange = {},
            )
        }

        compose.onNodeWithText("Draft comment").assertExists()
        compose.onNodeWithText(label.comment).assertDoesNotExist()
    }

    @Test
    fun `shows the channel beside the date or on its own when the date is missing`() {
        val locale = ApplicationProvider.getApplicationContext<Application>().resources.configuration.locales[0]
        val date = formatChatterLabelAssignedAt(0L, locale)
        var label by mutableStateOf(
            ChatterLabelIcon(
                id = "a",
                name = "Friend",
                image = byteArrayOf(),
                assignedAtMillis = 0L,
                channel = ChatterAssignmentChannel("42", "forsen"),
            ),
        )
        compose.setContent { ChatterLabelRow(label) }

        val withDate = compose.onNodeWithText("$date on @forsen").fetchSemanticsNode()
            .config[SemanticsProperties.Text].single()
        assertTrue(
            withDate.spanStyles.any {
                it.item.fontWeight == FontWeight.SemiBold && withDate.text.substring(it.start, it.end) == "@forsen"
            },
        )
        compose.runOnIdle {
            label = ChatterLabelIcon(
                id = "a",
                name = "Friend",
                image = byteArrayOf(),
                assignedAtMillis = null,
                channel = ChatterAssignmentChannel("42", "forsen"),
            )
        }
        val withoutDate = compose.onNodeWithText("on @forsen").fetchSemanticsNode()
            .config[SemanticsProperties.Text].single()
        assertTrue(
            withoutDate.spanStyles.any {
                it.item.fontWeight == FontWeight.SemiBold && withoutDate.text.substring(it.start, it.end) == "@forsen"
            },
        )
    }

    @Test
    fun `unchecking a saved label hides its assignment metadata immediately and re-checking restores it`() {
        val locale = ApplicationProvider.getApplicationContext<Application>().resources.configuration.locales[0]
        val date = formatChatterLabelAssignedAt(0L, locale)
        val label = ChatterLabelIcon(
            id = "a",
            name = "Friend",
            image = byteArrayOf(),
            assignedAtMillis = 0L,
            channel = ChatterAssignmentChannel("42", "forsen"),
        )
        var checked by mutableStateOf(true)
        compose.setContent {
            ChatterLabelAssignmentRow(
                label = label,
                checked = checked,
                enabled = true,
                edit = ChatterAssignmentEdit(),
                onCheckedChange = { checked = it },
                onEditChange = {},
            )
        }

        compose.onNodeWithText("$date on @forsen").assertExists()
        compose.runOnIdle { checked = false }
        compose.onNodeWithText("$date on @forsen").assertDoesNotExist()
        compose.runOnIdle { checked = true }
        compose.onNodeWithText("$date on @forsen").assertExists()
    }

    @Test
    fun `a removed label on the card strikes through the name and shows removal reason and channel below`() {
        val locale = ApplicationProvider.getApplicationContext<Application>().resources.configuration.locales[0]
        val assignedDate = formatChatterLabelAssignedAt(0L, locale)
        val removedDate = formatChatterLabelAssignedAt(60_000L, locale)
        val label = ChatterLabelIcon(
            id = "a",
            name = "Friend",
            image = byteArrayOf(),
            assignment = ChatterLabelAssignmentInfo(
                assignedAtMillis = 0L,
                comment = "Helpful chatter",
                channel = ChatterAssignmentChannel("1", "forsen"),
                removal = ChatterLabelRemovalInfo(
                    removedAtMillis = 60_000L,
                    comment = "Turned toxic",
                    channel = ChatterAssignmentChannel("2", "nymn"),
                ),
            ),
        )
        compose.setContent { ChatterLabelRow(label) }

        val nameLayout = compose.onNodeWithText("Friend").fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        assertTrue(nameLayout.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results) == true)
        assertEquals(TextDecoration.LineThrough, results.single().layoutInput.style.textDecoration)
        val assignedBounds = compose.onNodeWithText("$assignedDate on @forsen").getUnclippedBoundsInRoot()
        val reasonBounds = compose.onNodeWithText("Turned toxic").getUnclippedBoundsInRoot()
        val removedNode = compose.onNodeWithText("Removed $removedDate on @nymn")
        val removedBounds = removedNode.getUnclippedBoundsInRoot()
        assertTrue(assignedBounds.bottom <= reasonBounds.top)
        assertTrue(reasonBounds.bottom <= removedBounds.top)
        val removedText = removedNode.fetchSemanticsNode().config[SemanticsProperties.Text].single()
        assertTrue(
            removedText.spanStyles.any {
                it.item.fontWeight == FontWeight.SemiBold && removedText.text.substring(it.start, it.end) == "@nymn"
            },
        )
    }
}
