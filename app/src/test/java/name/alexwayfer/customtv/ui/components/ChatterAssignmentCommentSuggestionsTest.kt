package name.alexwayfer.customtv.ui.components

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import name.alexwayfer.customtv.data.ChatterLabelAssignmentInfo
import name.alexwayfer.customtv.data.ChatterLabelIcon
import name.alexwayfer.customtv.data.ChatterLabelRemovalInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatterAssignmentCommentSuggestionsTest {
    private fun label(id: String, comment: String, assignedAtMillis: Long? = null) = ChatterLabelIcon(
        id = id,
        name = id,
        image = byteArrayOf(),
        assignedAtMillis = assignedAtMillis,
        comment = comment,
    )

    @Test
    fun `suggestions come only from the requested label and skip blank comments`() {
        val byUser = mapOf(
            "1" to listOf(label("a", "streamer"), label("b", "other label")),
            "2" to listOf(label("a", "   "), label("a", "")),
        )

        assertEquals(listOf("streamer"), chatterLabelCommentSuggestions(byUser, "a"))
    }

    @Test
    fun `suggestions are sorted by frequency then latest assignment then alphabetically`() {
        val byUser = mapOf(
            "1" to listOf(label("a", "beta", 100L)),
            "2" to listOf(label("a", "alpha", 200L)),
            "3" to listOf(label("a", "alpha", 50L)),
            "4" to listOf(label("a", "gamma", 300L)),
            "5" to listOf(label("a", "delta", null)),
            "6" to listOf(label("a", "aardvark", null)),
        )

        assertEquals(
            listOf("alpha", "gamma", "beta", "aardvark", "delta"),
            chatterLabelCommentSuggestions(byUser, "a"),
        )
    }

    @Test
    fun `case variants merge under the most frequent spelling`() {
        val byUser = mapOf(
            "1" to listOf(label("a", "Streamer", 300L)),
            "2" to listOf(label("a", "streamer", 100L)),
            "3" to listOf(label("a", "streamer", 200L)),
        )

        assertEquals(listOf("streamer"), chatterLabelCommentSuggestions(byUser, "a"))
    }

    @Test
    fun `filtering matches any substring ignoring case and hides exact match`() {
        val suggestions = listOf("Pro player", "Regular viewer", "Player two")

        assertEquals(suggestions, filterChatterCommentSuggestions(suggestions, "   "))
        assertEquals(listOf("Pro player", "Player two"), filterChatterCommentSuggestions(suggestions, "PLAY"))
        assertEquals(listOf("Player two"), filterChatterCommentSuggestions(suggestions, "two"))
        assertEquals(emptyList<String>(), filterChatterCommentSuggestions(suggestions, "pro player"))
    }

    @Test
    fun `popup opens below when there is room above the keyboard and above when the keyboard crowds it`() {
        val window = IntSize(1080, 2400)
        val popup = IntSize(900, 400)
        val anchor = IntRect(90, 1200, 990, 1350)

        assertEquals(
            CommentSuggestionsPlacement(IntOffset(90, 1358), above = false),
            commentSuggestionsPopupPlacement(anchor, window, popup, imeBottomPx = 0, marginPx = 8),
        )
        assertEquals(
            CommentSuggestionsPlacement(IntOffset(90, 792), above = true),
            commentSuggestionsPopupPlacement(anchor, window, popup, imeBottomPx = 950, marginPx = 8),
        )
    }

    @Test
    fun `removal reason suggestions stay separate from comments and sort by removal recency`() {
        val byUser = mapOf(
            "1" to listOf(
                ChatterLabelIcon(
                    "a",
                    "a",
                    byteArrayOf(),
                    ChatterLabelAssignmentInfo(
                        assignedAtMillis = 500L,
                        comment = "assignment reason",
                        removal = ChatterLabelRemovalInfo(removedAtMillis = 100L, comment = "older removal"),
                    ),
                ),
            ),
            "2" to listOf(
                ChatterLabelIcon(
                    "a",
                    "a",
                    byteArrayOf(),
                    ChatterLabelAssignmentInfo(
                        assignedAtMillis = 50L,
                        comment = "another comment",
                        removal = ChatterLabelRemovalInfo(removedAtMillis = 300L, comment = "newer removal"),
                    ),
                ),
            ),
        )

        assertEquals(
            listOf("assignment reason", "another comment"),
            chatterLabelCommentSuggestions(byUser, "a", removed = false),
        )
        assertEquals(
            listOf("newer removal", "older removal"),
            chatterLabelCommentSuggestions(byUser, "a", removed = true),
        )
    }
}
