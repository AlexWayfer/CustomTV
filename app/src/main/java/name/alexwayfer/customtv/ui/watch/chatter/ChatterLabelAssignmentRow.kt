package name.alexwayfer.customtv.ui.watch.chatter

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.ChatterAssignmentEdit
import name.alexwayfer.customtv.data.ChatterLabelIcon
import name.alexwayfer.customtv.ui.components.ChatterAssignmentCommentField
import name.alexwayfer.customtv.ui.components.ChatterAssignmentFlagsRow

/** The enabled labels in extension order, with each saved date and any edit draft. */
@Composable
internal fun ChatterLabelAssignments(
    labels: List<ChatterLabelIcon>,
    assigned: List<ChatterLabelIcon>,
    checked: Set<String>,
    edited: Map<String, ChatterAssignmentEdit>,
    enabled: Boolean,
    onCheckedChange: (String, Boolean) -> Unit,
    onEditChange: (String, ChatterAssignmentEdit) -> Unit,
    commentSuggestions: Map<String, List<String>> = emptyMap(),
    removedCommentSuggestions: Map<String, List<String>> = emptyMap(),
    check: @Composable (ChatterLabelIcon) -> Unit,
) {
    labels.forEach { label ->
        key(label.id) {
            val saved = assigned.find { it.id == label.id } ?: label
            ChatterLabelAssignmentRow(
                label = saved,
                checked = label.id in checked,
                enabled = enabled,
                edit = edited[label.id] ?: saved.toAssignmentEdit(),
                onCheckedChange = { onCheckedChange(label.id, it) },
                onEditChange = { onEditChange(label.id, it) },
                commentSuggestions = commentSuggestions[label.id].orEmpty(),
                removedCommentSuggestions = removedCommentSuggestions[label.id].orEmpty(),
            )
            check(label)
        }
    }
}

private fun ChatterLabelIcon.toAssignmentEdit(): ChatterAssignmentEdit = ChatterAssignmentEdit(
    comment = comment,
    faded = faded,
    removed = removed,
    removedComment = removedComment,
)

/** The checkbox toggles the assignment; its fields remain editable only while checked, as in the extension. */
@Composable
internal fun ChatterLabelAssignmentRow(
    label: ChatterLabelIcon,
    checked: Boolean,
    enabled: Boolean,
    edit: ChatterAssignmentEdit,
    onCheckedChange: (Boolean) -> Unit,
    onEditChange: (ChatterAssignmentEdit) -> Unit,
    commentSuggestions: List<String> = emptyList(),
    removedCommentSuggestions: List<String> = emptyList(),
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
                .padding(start = 4.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                modifier = Modifier.padding(12.dp),
            )
            ChatterLabelRow(
                label = label,
                modifier = Modifier.padding(vertical = 6.dp),
                showComment = false,
                showMeta = checked,
                fadedOverride = checked && edit.faded,
                removedOverride = checked && edit.removed,
            )
        }
        AnimatedVisibility(visible = checked) {
            ChatterLabelAssignmentDetails(
                label = label,
                edit = edit,
                enabled = enabled && checked,
                onEditChange = onEditChange,
                commentSuggestions = commentSuggestions,
                removedCommentSuggestions = removedCommentSuggestions,
            )
        }
    }
}

@Composable
private fun ChatterLabelAssignmentDetails(
    label: ChatterLabelIcon,
    edit: ChatterAssignmentEdit,
    enabled: Boolean,
    onEditChange: (ChatterAssignmentEdit) -> Unit,
    commentSuggestions: List<String>,
    removedCommentSuggestions: List<String>,
) {
    val locale = LocalConfiguration.current.locales[0]
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp)) {
        ChatterAssignmentCommentField(
            value = edit.comment,
            subject = label.name,
            enabled = enabled,
            onValueChange = { onEditChange(edit.copy(comment = it)) },
            modifier = Modifier.fillMaxWidth(),
            suggestions = commentSuggestions,
        )
        ChatterAssignmentFlagsRow(
            faded = edit.faded,
            removed = edit.removed,
            enabled = enabled,
            onFadedChange = { onEditChange(edit.copy(faded = it)) },
            onRemovedChange = { onEditChange(edit.copy(removed = it, faded = false)) },
            modifier = Modifier.padding(top = 4.dp),
        )
        AnimatedVisibility(visible = edit.removed) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                if (label.removed) {
                    Text(
                        text = formatChatterLabelRemovedMeta(label.removedAtMillis, label.removedChannel, locale),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                ChatterAssignmentCommentField(
                    value = edit.removedComment,
                    subject = label.name,
                    enabled = enabled && edit.removed,
                    onValueChange = { onEditChange(edit.copy(removedComment = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    suggestions = removedCommentSuggestions,
                    labelRes = R.string.chatter_labels_removal_reason,
                    descriptionRes = R.string.chatter_labels_removal_reason_for,
                )
            }
        }
    }
}
