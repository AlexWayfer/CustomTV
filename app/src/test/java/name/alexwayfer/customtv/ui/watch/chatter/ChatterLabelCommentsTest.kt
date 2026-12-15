package name.alexwayfer.customtv.ui.watch.chatter

import name.alexwayfer.customtv.data.ChatterAssignmentEdit
import name.alexwayfer.customtv.data.ChatterLabelAssignmentInfo
import name.alexwayfer.customtv.data.ChatterLabelIcon
import name.alexwayfer.customtv.data.ChatterLabelRemovalInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatterLabelCommentsTest {
    private val assigned = listOf(ChatterLabelIcon("a", "A", byteArrayOf(1), comment = "saved"))

    @Test
    fun `a comment-only edit changes no assignments`() {
        assertEquals(emptySet<String>(), changedChatterAssignmentIds(setOf("a"), setOf("a")))
    }

    @Test
    fun `only checked and unchecked assignments are replaced`() {
        assertEquals(setOf("a", "new"), changedChatterAssignmentIds(setOf("a", "kept"), setOf("new", "kept")))
    }

    @Test
    fun `only edited comments of checked labels are saved`() {
        assertEquals(
            mapOf("a" to "edited", "new" to "new comment"),
            changedChatterComments(
                assigned,
                setOf("a", "new"),
                mapOf("a" to "edited", "new" to "new comment", "unchecked" to "ignored"),
            ),
        )
    }

    @Test
    fun `unchanged comments and an empty new comment need no update`() {
        assertEquals(
            emptyMap<String, String>(),
            changedChatterComments(assigned, setOf("a", "new"), mapOf("a" to "saved", "new" to "")),
        )
    }

    @Test
    fun `clearing a saved comment is an edit and line breaks are normalized`() {
        assertEquals(mapOf("a" to ""), changedChatterComments(assigned, setOf("a"), mapOf("a" to "")))
        assertEquals(
            mapOf("a" to "one two"),
            changedChatterComments(assigned, setOf("a"), mapOf("a" to "one\r\ntwo")),
        )
    }

    @Test
    fun `changedChatterEdits tracks faded and removal edits on checked labels only`() {
        val saved = listOf(
            ChatterLabelIcon(
                "a",
                "A",
                byteArrayOf(1),
                ChatterLabelAssignmentInfo(
                    comment = "saved",
                    faded = false,
                    removal = ChatterLabelRemovalInfo(removedAtMillis = 10L, comment = "old reason"),
                ),
            ),
        )
        val edits = changedChatterEdits(
            assigned = saved,
            checked = setOf("a", "new"),
            edited = mapOf(
                "a" to ChatterAssignmentEdit(
                    comment = "saved",
                    faded = true,
                    removed = false,
                    removedComment = "dropped when not removed",
                ),
                "new" to ChatterAssignmentEdit(comment = "", faded = false, removed = false, removedComment = ""),
                "unchecked" to ChatterAssignmentEdit(comment = "ignored", faded = true),
            ),
        )

        assertEquals(
            mapOf("a" to ChatterAssignmentEdit(comment = "saved", faded = true, removed = false, removedComment = "")),
            edits,
        )
    }
}
