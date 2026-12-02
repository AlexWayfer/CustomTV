package name.alexwayfer.customtv.ui.watch.chatter

import name.alexwayfer.customtv.ui.watch.ChatterCheckLogInButton
import name.alexwayfer.customtv.ui.watch.ExperimentalLoginOffer
import name.alexwayfer.customtv.ui.watch.experimentalLoginOffer

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.TimeSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.ChatterCheckChannel
import name.alexwayfer.customtv.data.ChatterCheckMessage
import name.alexwayfer.customtv.data.ChatterCheckProgress
import name.alexwayfer.customtv.data.ChatterCheckRequest
import name.alexwayfer.customtv.data.ChatterCheckResult
import name.alexwayfer.customtv.data.ChatterCheckRunner
import name.alexwayfer.customtv.data.ChatterCheckTwitchRequirement
import name.alexwayfer.customtv.data.ChatterLabelChecks
import name.alexwayfer.customtv.data.LabeledChatter
import name.alexwayfer.customtv.data.chatterCheckTwitchRequirement
import name.alexwayfer.customtv.data.offsetTimeMillisOrNull
import name.alexwayfer.customtv.ui.asString
import name.alexwayfer.customtv.ui.components.TextButton
import name.alexwayfer.customtv.ui.progressHideDelay

internal val LocalChatterCheckChannel = compositionLocalOf<ChatterCheckChannel?> { null }
private val numericChannelId = Regex("[0-9]+")

private sealed interface ChatterCheckState {
    data object Idle : ChatterCheckState

    class Running : ChatterCheckState {
        var job: Job? = null
        var progress by mutableStateOf<ChatterCheckProgress?>(null)
    }

    data class Stopped(val progress: ChatterCheckProgress?) : ChatterCheckState
    data class Finished(val result: ChatterCheckResult) : ChatterCheckState
}

private val ChatterCheckState.messages: List<ChatterCheckMessage>
    get() = when (this) {
        ChatterCheckState.Idle -> emptyList()
        is ChatterCheckState.Running -> progress?.messages.orEmpty()
        is ChatterCheckState.Stopped -> progress?.messages.orEmpty()
        is ChatterCheckState.Finished -> (result as? ChatterCheckResult.Done)?.messages.orEmpty()
    }

@Composable
internal fun ChatterLabelCheck(script: String, user: LabeledChatter, channel: ChatterCheckChannel?, enabled: Boolean) {
    val context = LocalContext.current
    val runner = remember(context) {
        ChatterCheckRunner { request, onProgress ->
            ChatterLabelChecks.run(context, request, onProgress)
        }
    }
    ChatterLabelCheck(script, user, channel, enabled, runner)
}

@Composable
internal fun ChatterLabelCheck(
    script: String,
    user: LabeledChatter,
    channel: ChatterCheckChannel?,
    enabled: Boolean,
    runner: ChatterCheckRunner,
) {
    val experimentalLogin = experimentalLoginOffer()
    val loggedIn = experimentalLogin == ExperimentalLoginOffer.LoggedIn
    key(script, user, channel, loggedIn) {
        val requirement = remember { chatterCheckTwitchRequirement(script) }
        var state by remember { mutableStateOf<ChatterCheckState>(ChatterCheckState.Idle) }
        val scope = rememberCoroutineScope()
        val startCheck = start@{
            if (state is ChatterCheckState.Running) return@start
            val runState = ChatterCheckState.Running()
            val startedAt = TimeSource.Monotonic.markNow()
            state = runState
            runState.job = scope.launch {
                try {
                    val outcome = runner.run(
                        ChatterCheckRequest(script, user, channel, twitchAvailable = loggedIn),
                    ) { next ->
                        Snapshot.withMutableSnapshot { runState.progress = next }
                    }
                    delay(progressHideDelay(startedAt.elapsedNow()))
                    if (state === runState) state = ChatterCheckState.Finished(outcome)
                } finally {
                    if (state === runState) state = ChatterCheckState.Idle
                }
            }
        }
        val currentState = state
        val finishedResult = (currentState as? ChatterCheckState.Finished)?.result
        val needsLogin = !loggedIn && (
            requirement == ChatterCheckTwitchRequirement.Session ||
                finishedResult == ChatterCheckResult.TwitchLoginRequired
            )
        Column(modifier = Modifier.padding(start = 48.dp, end = 16.dp, bottom = 8.dp)) {
            when {
                requirement == ChatterCheckTwitchRequirement.Browser ->
                    DisabledChatterCheck(R.string.chatter_check_twitch_login)
                needsLogin -> {
                    DisabledChatterCheck(R.string.chatter_check_twitch_session_required)
                    if (enabled && experimentalLogin == ExperimentalLoginOffer.CanLogIn) ChatterCheckLogInButton()
                }
                currentState is ChatterCheckState.Running -> RunningChatterCheck(
                    progress = currentState.progress,
                    stopEnabled = enabled,
                    onStop = {
                        val snapshot = currentState.progress
                        state = ChatterCheckState.Stopped(snapshot)
                        currentState.job?.cancel()
                    },
                )
                currentState is ChatterCheckState.Stopped ->
                    StoppedChatterCheck(currentState.progress, enabled, onRun = startCheck)
                else -> ChatterCheckOutcome(finishedResult, enabled, onRun = startCheck)
            }
            val messages = currentState.messages
            if (messages.isNotEmpty()) ChatterCheckMessages(messages)
        }
    }
}

@Composable
private fun RunningChatterCheck(
    progress: ChatterCheckProgress?,
    stopEnabled: Boolean,
    onStop: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        val description = progress?.let {
            stringResource(R.string.chatter_check_request_description, it.request, it.total)
        }
        TextButton(
            onClick = {},
            modifier = if (description != null) {
                Modifier.semantics { contentDescription = description }
            } else {
                Modifier
            },
            enabled = false,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.padding(end = 8.dp).size(16.dp),
                strokeWidth = 2.dp,
            )
            Text(
                if (progress != null) {
                    stringResource(R.string.chatter_check_request_progress, progress.request, progress.total)
                } else {
                    stringResource(R.string.chatter_check_running)
                },
            )
        }
        TextButton(onClick = onStop, enabled = stopEnabled) {
            Text(stringResource(R.string.chatter_check_stop))
        }
    }
    if (progress != null) ChatterCheckCandidates(progress)
}

@Composable
private fun StoppedChatterCheck(
    progress: ChatterCheckProgress?,
    enabled: Boolean,
    onRun: () -> Unit,
) {
    TextButton(onClick = onRun, enabled = enabled) { Text(stringResource(R.string.chatter_check_run)) }
    if (progress != null) {
        ChatterCheckCandidates(progress)
    } else {
        Text(stringResource(R.string.chatter_check_stopped), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ChatterCheckCandidates(progress: ChatterCheckProgress) {
    Text(
        text = pluralStringResource(
            R.plurals.chatter_check_candidates,
            progress.checked,
            progress.count,
            progress.checked,
        ),
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun DisabledChatterCheck(@StringRes message: Int) {
    TextButton(onClick = {}, enabled = false) { Text(stringResource(R.string.chatter_check_run)) }
    Text(
        text = stringResource(message),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun ChatterCheckOutcome(result: ChatterCheckResult?, enabled: Boolean, onRun: () -> Unit) {
    when (result) {
        is ChatterCheckResult.Done -> Text(result.text.asString(), style = MaterialTheme.typography.bodyMedium)
        is ChatterCheckResult.Failed -> {
            Text(
                text = result.text.asString(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onRun, enabled = enabled) { Text(stringResource(R.string.retry)) }
        }
        else -> TextButton(onClick = onRun, enabled = enabled) { Text(stringResource(R.string.chatter_check_run)) }
    }
}

@Composable
private fun ChatterCheckMessages(messages: List<ChatterCheckMessage>) {
    var open by remember { mutableStateOf(false) }
    val title = stringResource(R.string.chatter_check_messages, messages.size)
    TextButton(onClick = { open = true }) { Text(title) }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(messages) { message -> ChatterCheckMessageRow(message) }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.close)) } },
        )
    }
}

@Composable
private fun ChatterCheckMessageRow(message: ChatterCheckMessage) {
    val locale = LocalConfiguration.current.locales[0]
    val instant = remember(message.timestamp) {
        try {
            offsetTimeMillisOrNull(message.timestamp)?.let(Instant::ofEpochMilli)
        } catch (_: ArithmeticException) {
            null
        }
    }
    Column {
        if (instant != null) {
            val time = remember(instant, locale) {
                DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(locale)
                    .withZone(ZoneId.systemDefault()).format(instant)
            }
            val link = remember(message, instant) { chatterCheckMessageLink(message, instant) }
            val uriHandler = LocalUriHandler.current
            if (link != null) {
                TextButton(onClick = { uriHandler.openUri(link) }) { Text(time) }
            } else {
                Text(time, style = MaterialTheme.typography.labelMedium)
            }
        }
        Text(message.text, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun chatterCheckMessageLink(message: ChatterCheckMessage, instant: Instant): String? {
    if (message.id.isBlank() || !numericChannelId.matches(message.channelId)) return null
    return Uri.Builder().scheme("https").authority("lurkology.com").path("logs")
        .appendQueryParameter("c", "id:${message.channelId}")
        .appendQueryParameter("d", instant.atOffset(ZoneOffset.UTC).toLocalDate().toString())
        .fragment(message.id)
        .build().toString()
}
