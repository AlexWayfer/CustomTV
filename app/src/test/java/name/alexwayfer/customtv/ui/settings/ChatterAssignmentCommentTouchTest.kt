package name.alexwayfer.customtv.ui.settings

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import name.alexwayfer.customtv.data.ChatterAssignmentEdit
import name.alexwayfer.customtv.data.ChatterLabelAssignee
import name.alexwayfer.customtv.data.ChatterLabelAssignmentInfo
import name.alexwayfer.customtv.ui.ComposeHost
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ChatterAssignmentCommentTouchTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val tapped = mutableListOf<String>()
    private var edits by mutableStateOf<Map<String, ChatterAssignmentEdit>>(emptyMap())
    private var assignee by mutableStateOf(ChatterLabelAssignee("1", "anna", "Anna", null))

    private fun show(enabled: Boolean = true) {
        compose.setContent {
            ChatterLabelAssignees(
                assignees = listOf(assignee),
                searching = true,
                enabled = enabled,
                onChatterTap = { tapped += it.userId },
                onChatterDelete = {},
                edits = edits,
                onEditChange = { target, edit -> edits = edits + (target.userId to edit) },
            )
        }
    }

    @Test
    fun `the details chevron opens fields without opening the profile and has no row save button`() {
        show()
        compose.onNodeWithText(FIELD).assertDoesNotExist()

        compose.onNodeWithContentDescription(TOGGLE).performClick()

        compose.onNodeWithText(FIELD).assertExists()
        compose.onNodeWithText("Faded badge").assertExists()
        compose.onNodeWithText("Removed").assertExists()
        compose.onNodeWithContentDescription("Save").assertDoesNotExist()
        assertEquals(emptyList<String>(), tapped)
    }

    @Test
    fun `saved details auto-expand and collapsing shows Faded and Comment chips`() {
        assignee = ChatterLabelAssignee(
            userId = "1",
            login = "anna",
            displayName = "Anna",
            info = ChatterLabelAssignmentInfo(comment = "old", faded = true),
        )
        show()
        compose.onNodeWithText(FIELD).assertTextContains("old")
        compose.onNodeWithText("Faded").assertDoesNotExist()
        compose.onNodeWithText("Comment").assertDoesNotExist()

        compose.onNodeWithContentDescription(TOGGLE).performClick()

        compose.onNodeWithText(FIELD).assertDoesNotExist()
        compose.onNodeWithText("Faded").assertExists()
        compose.onNodeWithText("Comment").assertExists()
    }

    @Test
    fun `toggling Removed resets Faded badge reveals removal reason and updates pending edits`() {
        show()
        compose.onNodeWithContentDescription(TOGGLE).performClick()

        compose.onNodeWithText("Faded badge").performClick()
        compose.onNodeWithText("Faded badge").assertIsOn()
        compose.onNodeWithText("Removed").performClick()
        compose.onNodeWithText("Faded badge").assertIsOff()
        compose.onNodeWithText(REMOVAL_FIELD).performTextReplacement("spam")

        assertEquals(
            ChatterAssignmentEdit(comment = "", faded = false, removed = true, removedComment = "spam"),
            edits["1"],
        )
    }

    @Test
    fun `closing and reopening details keeps an unsaved draft`() {
        show()
        compose.onNodeWithContentDescription(TOGGLE).performClick()
        compose.onNodeWithText(FIELD).performTextReplacement("draft")

        compose.onNodeWithContentDescription(TOGGLE).performClick()
        compose.onNodeWithText("Comment").assertExists()
        compose.onNodeWithContentDescription(TOGGLE).performClick()

        compose.onNodeWithText(FIELD).assertTextContains("draft")
    }

    @Test
    fun `details cannot be opened while the page is busy`() {
        show(enabled = false)

        compose.onNodeWithContentDescription(TOGGLE).assertIsNotEnabled()
        compose.onNodeWithText(FIELD).assertDoesNotExist()
    }

    private companion object {
        const val FIELD = "Comment (optional)"
        const val REMOVAL_FIELD = "Removal reason (optional)"
        const val TOGGLE = "Details for Anna"
    }
}
