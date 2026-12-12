package name.alexwayfer.customtv.ui.watch.chatter

import name.alexwayfer.customtv.ui.watch.rememberStopAtScrollTop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.ChatterAssignmentChannel
import name.alexwayfer.customtv.data.ChatterCheckChannel
import name.alexwayfer.customtv.data.ChatterLabelIcon
import name.alexwayfer.customtv.data.ChatterLabelsRepository
import name.alexwayfer.customtv.data.LabeledChatter
import name.alexwayfer.customtv.data.chatterLabelsErrorText
import name.alexwayfer.customtv.data.toAssignmentChannel
import name.alexwayfer.customtv.ui.UiText
import name.alexwayfer.customtv.ui.asString
import name.alexwayfer.customtv.ui.components.chatterLabelCommentSuggestions
import name.alexwayfer.customtv.ui.components.rememberLastNonNull
import name.alexwayfer.customtv.ui.progressHideDelay
import org.json.JSONException

/** The chatter's labels on the card, with the way to change them, while Chatter Labels is connected. */
@Composable
internal fun ChatterCardLabels(userId: String?, onManage: () -> Unit) {
    val credentials by ChatterLabelsRepository.credentials.collectAsStateWithLifecycle()
    if (credentials == null) return
    val labelsByUserId by ChatterLabelsRepository.labelsByUserId.collectAsStateWithLifecycle()
    val assigned = userId?.let(labelsByUserId::get).orEmpty()
    val enabled = userId != null
    val itemAlpha by animateFloatAsState(
        if (enabled) 1f else 0.38f,
        label = "chatter card labels",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onManage)
            .graphicsLayer { alpha = itemAlpha }
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.chatter_card_labels),
                modifier = Modifier
                    .padding(bottom = 4.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
            )
            if (assigned.isEmpty()) {
                Text(
                    text = stringResource(R.string.chatter_card_no_labels),
                    modifier = Modifier.padding(vertical = 6.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            assigned.forEach { label ->
                ChatterLabelRow(
                    label = label,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal fun interface ChatterLabelsSaver {
    suspend fun save(
        chatter: LabeledChatter,
        shownIds: Set<String>,
        assigned: Set<String>,
        comments: Map<String, String>,
        channel: ChatterAssignmentChannel?,
    ): UiText?
}

/**
 * Every label, checked where the chatter has it; Save writes the change to the Gist. Without [onBack], as in a sheet
 * of its own, the title stands alone.
 */
@Composable
internal fun ChatterCardLabelsPage(
    chatter: LabeledChatter,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    channel: ChatterCheckChannel? = null,
) {
    val labels by ChatterLabelsRepository.labels.collectAsStateWithLifecycle()
    val labelsByUserId by ChatterLabelsRepository.labelsByUserId.collectAsStateWithLifecycle()
    val commentSuggestions = remember(labelsByUserId, labels) {
        labels.associate { it.id to chatterLabelCommentSuggestions(labelsByUserId, it.id) }
    }
    ChatterCardLabelsContent(
        chatter = chatter,
        labels = labels,
        assigned = labelsByUserId[chatter.userId].orEmpty(),
        onBack = onBack,
        modifier = modifier,
        commentSuggestions = commentSuggestions,
        channel = channel,
    )
}

@Composable
internal fun ChatterCardLabelsContent(
    chatter: LabeledChatter,
    labels: List<ChatterLabelIcon>,
    assigned: List<ChatterLabelIcon>,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    commentSuggestions: Map<String, List<String>> = emptyMap(),
    channel: ChatterCheckChannel? = null,
    saver: ChatterLabelsSaver = ChatterLabelsSaver(::saveLabelAssignments),
) {
    val assignedIds = remember(assigned) { assigned.mapTo(mutableSetOf()) { it.id } }
    // A save that succeeded changes what the chatter has, and the checks start from it again.
    var checked by remember(assignedIds) { mutableStateOf<Set<String>>(assignedIds) }
    var editedComments by remember(chatter.userId) { mutableStateOf<Map<String, String>>(emptyMap()) }
    val changedComments = changedChatterComments(assigned, checked, editedComments)
    val saveState = remember { LabelsSaveState() }
    LaunchedEffect(saveState.saved) {
        if (saveState.saved) {
            delay(1500.milliseconds)
            saveState.saved = false
        }
    }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val overscroll = rememberOverscrollEffect()
    val stopAtTop = rememberStopAtScrollTop(scrollState, overscroll)
    Column(modifier = modifier.fillMaxWidth()) {
        LabelsPageHeader(onBack)
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .nestedScroll(stopAtTop)
                .verticalScroll(scrollState, overscrollEffect = overscroll),
        ) {
            ChatterLabelAssignments(
                labels = labels,
                assigned = assigned,
                checked = checked,
                editedComments = editedComments,
                enabled = !saveState.saving,
                onCheckedChange = { id, on ->
                    saveState.saved = false
                    checked = if (on) checked + id else checked - id
                },
                onCommentChange = { id, comment ->
                    saveState.saved = false
                    editedComments = editedComments + (id to comment)
                },
                commentSuggestions = commentSuggestions,
            ) { label ->
                label.script?.let { ChatterLabelCheck(it, chatter, channel, enabled = !saveState.saving) }
            }
        }
        LabelsSaveError(saveState.error)
        LabelsSaveButton(
            saving = saveState.saving,
            saved = saveState.saved,
            enabled = !saveState.saving && !saveState.saved && (checked != assignedIds || changedComments.isNotEmpty()),
            onClick = {
                val shownIds = changedChatterAssignmentIds(assignedIds, checked)
                val toSave = checked
                saveState.save(scope, onSuccess = { editedComments = emptyMap() }) {
                    saver.save(chatter, shownIds, toSave, changedComments, channel?.toAssignmentChannel())
                }
            },
        )
    }
}

private class LabelsSaveState {
    var saving by mutableStateOf(false)
    var saved by mutableStateOf(false)
    var error by mutableStateOf<UiText?>(null)

    fun save(scope: CoroutineScope, onSuccess: () -> Unit, block: suspend () -> UiText?) {
        if (saving) return
        saving = true
        saved = false
        error = null
        val started = TimeSource.Monotonic.markNow()
        scope.launch {
            try {
                val failure = block()
                delay(progressHideDelay(started.elapsedNow()))
                error = failure
                if (failure == null) {
                    onSuccess()
                    saved = true
                }
            } finally {
                saving = false
            }
        }
    }
}

@Composable
private fun LabelsSaveButton(saving: Boolean, saved: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp).animateContentSize(),
    ) {
        // Animate inside the button's Row so its rounded Surface grows and shrinks smoothly on both sides.
        AnimatedVisibility(
            visible = saving || saved,
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally(),
        ) {
            if (saving) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(end = 8.dp).size(16.dp),
                    color = LocalContentColor.current,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp).size(18.dp),
                )
            }
        }
        Text(stringResource(if (saved) R.string.chatter_card_labels_saved else R.string.chatter_card_labels_save))
    }
}

/** Saves which of the [shownIds] the chatter has; the reason when that failed, or null once saved. */
private suspend fun saveLabelAssignments(
    chatter: LabeledChatter,
    shownIds: Set<String>,
    assigned: Set<String>,
    comments: Map<String, String>,
    channel: ChatterAssignmentChannel?,
): UiText? = try {
    ChatterLabelsRepository.saveAssignments(chatter, shownIds, assigned, comments, channel)
    null
} catch (e: IOException) {
    e.chatterLabelsErrorText(UiText.Raw(e.javaClass.simpleName))
} catch (e: JSONException) {
    e.chatterLabelsErrorText(UiText.Raw(e.javaClass.simpleName))
}

/** Why the last save failed, keeping its text while it fades out. */
@Composable
private fun ColumnScope.LabelsSaveError(error: UiText?) {
    val shownError = rememberLastNonNull(error)
    AnimatedVisibility(
        visible = error != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Text(
            text = shownError?.asString().orEmpty(),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

/** Back to the profile when there is one, and the page's title. */
@Composable
private fun LabelsPageHeader(onBack: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (onBack == null) 16.dp else 0.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.chatter_card_back_to_profile),
                )
            }
        }
        Text(
            text = stringResource(R.string.chatter_card_labels),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** A label's icon and name, its comment on the profile, and its assignment time when known. */
@Composable
internal fun ChatterLabelRow(label: ChatterLabelIcon, modifier: Modifier = Modifier, showComment: Boolean = true) {
    val locale = LocalConfiguration.current.locales[0]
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
        )
        Column {
            Text(text = label.name, style = MaterialTheme.typography.bodyLarge)
            val comment = if (showComment) chatterLabelSummaryComment(label.comment) else null
            comment?.let {
                Text(text = it, style = MaterialTheme.typography.bodyMedium)
            }
            // A save gives a newly checked label its time and takes it from an unchecked one.
            val metaText = formatChatterLabelAssignedMeta(label.assignedAtMillis, label.channel, locale)
            val shownMetaText = rememberLastNonNull(metaText)
            AnimatedVisibility(
                visible = metaText != null,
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
