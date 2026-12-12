package name.alexwayfer.customtv.ui.components

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import name.alexwayfer.customtv.ui.ComposeHost
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ChatterAssignmentCommentFieldTouchTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private var value by mutableStateOf("")

    private fun show(suggestions: List<String>) {
        compose.setContent {
            ChatterAssignmentCommentField(
                value = value,
                subject = "Friend",
                enabled = true,
                onValueChange = { value = it },
                suggestions = suggestions,
            )
        }
    }

    @Test
    fun `focusing opens suggestions, typing filters by substring, and tapping picks one`() {
        show(listOf("Pro player", "Regular viewer", "Player two"))

        compose.onNodeWithText("Comment (optional)").performClick()
        compose.onNodeWithText("Pro player").assertExists()
        compose.onNodeWithText("Regular viewer").assertExists()

        compose.onNodeWithText("Comment (optional)").performTextReplacement("two")
        compose.onNodeWithText("Player two").assertExists()
        compose.onNodeWithText("Pro player").assertDoesNotExist()

        compose.onNodeWithText("Player two").performClick()
        assertEquals("Player two", value)
        compose.onNodeWithText("Pro player").assertDoesNotExist()
    }
}
