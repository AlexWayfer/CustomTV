package name.alexwayfer.customtv.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.ChatterAssignmentEdit
import name.alexwayfer.customtv.data.ChatterLabelAssignee
import name.alexwayfer.customtv.ui.components.ChatterAssignmentCommentField
import name.alexwayfer.customtv.ui.components.ChatterAssignmentFlagsRow
import name.alexwayfer.customtv.ui.watch.notices.NoticeExpandArrow

/** The extension's chevron disclosure beside a chatter, and inline fields saved via the page's Save button. */
@Composable
internal fun ChatterLabelAssigneeComment(
    assignee: ChatterLabelAssignee,
    edit: ChatterAssignmentEdit,
    enabled: Boolean,
    onEditChange: (ChatterAssignmentEdit) -> Unit,
    onSubmit: () -> Unit = {},
    commentSuggestions: List<String> = emptyList(),
    removedCommentSuggestions: List<String> = emptyList(),
    content: @Composable RowScope.(expanded: Boolean) -> Unit,
) {
    val hasSavedDetails = assignee.comment.isNotEmpty() ||
        assignee.removedComment.isNotEmpty() ||
        assignee.faded ||
        assignee.removed
    var expanded by rememberSaveable(assignee.userId, hasSavedDetails) { mutableStateOf(hasSavedDetails) }
    var removedCommentDraft by rememberSaveable(assignee.userId, assignee.removedComment) {
        mutableStateOf(assignee.removedComment)
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            content(expanded)
            IconButton(
                onClick = { expanded = !expanded },
                enabled = enabled,
            ) {
                NoticeExpandArrow(
                    expanded = expanded,
                    contentDescription = stringResource(R.string.chatter_labels_details_toggle, assignee.shownName),
                    tint = LocalContentColor.current,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        AnimatedVisibility(visible = expanded) {
            AssigneeDetailsEditor(
                assignee = assignee,
                edit = edit,
                removedCommentDraft = if (edit.removed) edit.removedComment else removedCommentDraft,
                enabled = enabled,
                commentSuggestions = commentSuggestions,
                removedCommentSuggestions = removedCommentSuggestions,
                onEditChange = { next ->
                    if (next.removed) removedCommentDraft = next.removedComment
                    onEditChange(next)
                },
                onRemovedToggle = { nextRemoved ->
                    onEditChange(
                        edit.copy(
                            removed = nextRemoved,
                            faded = false,
                            removedComment = if (nextRemoved) removedCommentDraft else "",
                        ),
                    )
                },
                onSubmit = onSubmit,
            )
        }
    }
}

@Composable
private fun AssigneeDetailsEditor(
    assignee: ChatterLabelAssignee,
    edit: ChatterAssignmentEdit,
    removedCommentDraft: String,
    enabled: Boolean,
    commentSuggestions: List<String>,
    removedCommentSuggestions: List<String>,
    onEditChange: (ChatterAssignmentEdit) -> Unit,
    onRemovedToggle: (Boolean) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(Modifier.padding(bottom = 8.dp)) {
        ChatterAssignmentCommentField(
            value = edit.comment,
            subject = assignee.shownName,
            enabled = enabled,
            onValueChange = { onEditChange(edit.copy(comment = it)) },
            modifier = Modifier.fillMaxWidth(),
            suggestions = commentSuggestions,
            onDone = onSubmit,
        )
        ChatterAssignmentFlagsRow(
            faded = edit.faded,
            removed = edit.removed,
            enabled = enabled,
            onFadedChange = { onEditChange(edit.copy(faded = it)) },
            onRemovedChange = onRemovedToggle,
            modifier = Modifier.padding(top = 4.dp),
        )
        AnimatedVisibility(visible = edit.removed) {
            ChatterAssignmentCommentField(
                value = removedCommentDraft,
                subject = assignee.shownName,
                enabled = enabled && edit.removed,
                onValueChange = { onEditChange(edit.copy(removedComment = it)) },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                suggestions = removedCommentSuggestions,
                labelRes = R.string.chatter_labels_removal_reason,
                descriptionRes = R.string.chatter_labels_removal_reason_for,
                onDone = onSubmit,
            )
        }
    }
}
