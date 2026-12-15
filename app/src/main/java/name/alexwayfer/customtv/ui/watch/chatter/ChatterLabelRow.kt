package name.alexwayfer.customtv.ui.watch.chatter

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.ChatterAssignmentChannel
import name.alexwayfer.customtv.data.ChatterLabelIcon
import name.alexwayfer.customtv.data.FADED_CHATTER_LABEL_ALPHA
import name.alexwayfer.customtv.ui.components.rememberLastNonNull

/** A label's icon and name, its comment and removal history on the profile, and its assignment time when known. */
@Composable
internal fun ChatterLabelRow(
    label: ChatterLabelIcon,
    modifier: Modifier = Modifier,
    showComment: Boolean = true,
    showMeta: Boolean = true,
    fadedOverride: Boolean? = null,
    removedOverride: Boolean? = null,
) {
    val locale = LocalConfiguration.current.locales[0]
    val faded = fadedOverride ?: label.faded
    val removed = removedOverride ?: label.removed
    val iconAlpha by animateFloatAsState(
        if (faded) FADED_CHATTER_LABEL_ALPHA else 1f,
        label = "chatterLabelIconAlpha",
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = label.image,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            contentScale = ContentScale.Fit,
            alpha = iconAlpha,
        )
        Column {
            Text(
                text = label.name,
                style = MaterialTheme.typography.bodyLarge,
                color = if (removed) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                textDecoration = if (removed) TextDecoration.LineThrough else TextDecoration.None,
            )
            val comment = if (showComment) chatterLabelSummaryComment(label.comment) else null
            comment?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium) }
            // A save gives a newly checked label its time and takes it from an unchecked one.
            val metaText = formatChatterLabelAssignedMeta(label.assignedAtMillis, label.channel, locale)
            val shownMetaText = rememberLastNonNull(metaText)
            AnimatedVisibility(
                visible = showMeta && metaText != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                shownMetaText?.let { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (showComment && label.removed) {
                chatterLabelSummaryComment(label.removedComment)?.let { reason ->
                    Text(text = reason, style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    text = formatChatterLabelRemovedMeta(label.removedAtMillis, label.removedChannel, locale),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

internal fun formatChatterLabelAssignedAt(millis: Long, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
        .withLocale(locale)
        .format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

@Composable
internal fun formatChatterLabelAssignedMeta(
    assignedAtMillis: Long?,
    channel: ChatterAssignmentChannel?,
    locale: Locale,
): AnnotatedString? {
    val channelName = channel?.shownName
    val rawText = when {
        assignedAtMillis != null && channelName != null -> stringResource(
            R.string.chatter_label_assigned_at_on_channel,
            formatChatterLabelAssignedAt(assignedAtMillis, locale),
            channelName,
        )
        assignedAtMillis != null -> formatChatterLabelAssignedAt(assignedAtMillis, locale)
        channelName != null -> stringResource(R.string.chatter_label_assigned_on_channel, channelName)
        else -> null
    } ?: return null
    return boldChannelHandle(rawText, channelName)
}

@Composable
internal fun formatChatterLabelRemovedMeta(
    removedAtMillis: Long?,
    channel: ChatterAssignmentChannel?,
    locale: Locale,
): AnnotatedString {
    val channelName = channel?.shownName
    val rawText = when {
        removedAtMillis != null && channelName != null -> stringResource(
            R.string.chatter_label_removed_at_on_channel,
            formatChatterLabelAssignedAt(removedAtMillis, locale),
            channelName,
        )
        removedAtMillis != null -> stringResource(
            R.string.chatter_label_removed_at,
            formatChatterLabelAssignedAt(removedAtMillis, locale),
        )
        channelName != null -> stringResource(R.string.chatter_label_removed_on_channel, channelName)
        else -> stringResource(R.string.chatter_label_removed)
    }
    return boldChannelHandle(rawText, channelName)
}

@Composable
internal fun formatChatterLabelAssigneeRemovedMeta(
    removedAtMillis: Long?,
    channel: ChatterAssignmentChannel?,
    locale: Locale,
): AnnotatedString {
    val channelName = channel?.shownName
    val rawText = when {
        removedAtMillis != null && channelName != null -> stringResource(
            R.string.chatter_label_assignee_removed_at_on_channel,
            formatChatterLabelAssignedAt(removedAtMillis, locale),
            channelName,
        )
        removedAtMillis != null -> stringResource(
            R.string.chatter_label_assignee_removed_at,
            formatChatterLabelAssignedAt(removedAtMillis, locale),
        )
        channelName != null -> stringResource(R.string.chatter_label_assignee_removed_on_channel, channelName)
        else -> stringResource(R.string.chatter_label_assignee_removed)
    }
    return boldChannelHandle(rawText, channelName)
}

private fun boldChannelHandle(rawText: String, channelName: String?): AnnotatedString {
    val channelHandle = channelName?.let { "@$it" }
    val channelStart = channelHandle?.let { rawText.lastIndexOf(it) } ?: -1
    return buildAnnotatedString {
        append(rawText)
        if (channelHandle != null && channelStart >= 0) {
            addStyle(
                SpanStyle(fontWeight = FontWeight.SemiBold),
                start = channelStart,
                end = channelStart + channelHandle.length,
            )
        }
    }
}
