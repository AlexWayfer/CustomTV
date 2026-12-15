package name.alexwayfer.customtv.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.ChatterAssignmentEdit
import name.alexwayfer.customtv.data.ChatterLabelAssignee
import name.alexwayfer.customtv.data.ChatterLabelsRepository
import name.alexwayfer.customtv.data.LabeledChatter
import name.alexwayfer.customtv.data.chatterLabelAssignees
import name.alexwayfer.customtv.data.chatterLabelsErrorText
import name.alexwayfer.customtv.data.singleLineChatterComment
import name.alexwayfer.customtv.ui.UiText
import org.json.JSONArray
import org.json.JSONException

/** Assignee deletions save immediately; row edits save together with the labels via the page's Save button. */
internal class ChatterLabelAssignmentsEditorState {
    var entries: JSONArray = JSONArray()
        private set
    var assignees by mutableStateOf<Map<String, List<ChatterLabelAssignee>>>(emptyMap())
        private set
    var pendingEdits by mutableStateOf<Map<Pair<String, String>, ChatterAssignmentEdit>>(emptyMap())
        private set
    var busy by mutableStateOf(false)
        private set

    val hasChanges: Boolean get() = pendingEdits.isNotEmpty()

    fun show(assignments: JSONArray, clearEdits: Boolean = false) {
        entries = assignments
        val parsed = chatterLabelAssignees(assignments)
        assignees = parsed
        pendingEdits = if (clearEdits) {
            emptyMap()
        } else {
            pendingEdits.filter { [key, edit] ->
                val [labelId, userId] = key
                val saved = parsed[labelId]?.find { it.userId == userId }
                saved != null && edit.differsFrom(saved)
            }
        }
    }

    fun editsFor(labelId: String): Map<String, ChatterAssignmentEdit> = buildMap {
        for ([key, edit] in pendingEdits) {
            if (key.first == labelId) put(key.second, edit)
        }
    }

    fun updateEdit(labelId: String, assignee: ChatterLabelAssignee, edit: ChatterAssignmentEdit) {
        val key = labelId to assignee.userId
        pendingEdits = if (edit.differsFrom(assignee)) {
            pendingEdits + (key to edit)
        } else {
            pendingEdits - key
        }
    }

    fun dropLabel(labelId: String) {
        pendingEdits = pendingEdits.filterKeys { [id, _] -> id != labelId }
    }

    suspend fun unassign(assignee: ChatterLabelAssignee, labelId: String): UiText? = edit {
        pendingEdits = pendingEdits - (labelId to assignee.userId)
        ChatterLabelsRepository.saveAssignments(
            chatter = LabeledChatter(assignee.userId, assignee.login, assignee.displayName),
            shownLabelIds = setOf(labelId),
            checkedLabelIds = emptySet(),
        )
    }

    private suspend fun edit(write: suspend () -> JSONArray): UiText? {
        busy = true
        return try {
            show(write())
            null
        } catch (failure: IOException) {
            failure.chatterLabelsErrorText(UiText.Resource(R.string.chatter_labels_error_save_failed))
        } catch (failure: JSONException) {
            failure.chatterLabelsErrorText(UiText.Resource(R.string.chatter_labels_error_save_failed))
        } finally {
            busy = false
        }
    }
}

private fun ChatterAssignmentEdit.differsFrom(assignee: ChatterLabelAssignee): Boolean =
    normalized() != ChatterAssignmentEdit(
        comment = assignee.comment,
        faded = assignee.faded,
        removed = assignee.removed,
        removedComment = if (assignee.removed) assignee.removedComment else "",
    )

private fun ChatterAssignmentEdit.normalized(): ChatterAssignmentEdit = ChatterAssignmentEdit(
    comment = singleLineChatterComment(comment),
    faded = faded,
    removed = removed,
    removedComment = if (removed) singleLineChatterComment(removedComment) else "",
)
