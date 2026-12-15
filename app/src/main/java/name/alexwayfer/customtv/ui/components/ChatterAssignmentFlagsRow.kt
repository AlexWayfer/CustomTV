package name.alexwayfer.customtv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import name.alexwayfer.customtv.R

/** Toggles for `Faded badge` and `Removed` on an assigned label. */
@Composable
internal fun ChatterAssignmentFlagsRow(
    faded: Boolean,
    removed: Boolean,
    enabled: Boolean,
    onFadedChange: (Boolean) -> Unit,
    onRemovedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AssignmentFlagCheckbox(
            text = stringResource(R.string.chatter_label_faded_badge),
            checked = faded,
            enabled = enabled,
            onCheckedChange = onFadedChange,
        )
        AssignmentFlagCheckbox(
            text = stringResource(R.string.chatter_label_removed),
            checked = removed,
            enabled = enabled,
            onCheckedChange = onRemovedChange,
        )
    }
}

@Composable
private fun AssignmentFlagCheckbox(
    text: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            modifier = Modifier.padding(8.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
