package name.alexwayfer.customtv

import android.app.PendingIntent
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import name.alexwayfer.customtv.diagnostics.AppLog
import name.alexwayfer.customtv.player.PlayerPlayback
import name.alexwayfer.customtv.player.StreamPlayback
import name.alexwayfer.customtv.player.TAP_SEEK_STEP_SECONDS
import name.alexwayfer.customtv.ui.PLAYER_NAV_LOG_TAG
import java.lang.ref.WeakReference

internal enum class PipActionKind(val action: String) {
    SeekBack("name.alexwayfer.customtv.pip.SEEK_BACK"),
    Play("name.alexwayfer.customtv.pip.PLAY"),
    Pause("name.alexwayfer.customtv.pip.PAUSE"),
    SeekForward("name.alexwayfer.customtv.pip.SEEK_FORWARD"),
    AudioOnly("name.alexwayfer.customtv.pip.AUDIO_ONLY"),
}

internal data class PipAction(
    val kind: PipActionKind,
    val enabled: Boolean = true,
)

internal data class PipPlaybackTarget(
    val seekable: Boolean = false,
    val durationSeconds: Long = 0L,
)

/**
 * Custom picture-in-picture buttons replace Android's MediaSession trio, which otherwise shows disabled Previous and
 * Next icons on a live stream. A live stream gets Play or Pause and an audio-only button; a recording or clip gets
 * 10-second seek buttons around it once its video has confirmed playback.
 */
internal fun pipActions(
    playback: PlayerPlayback,
    playbackConfirmed: Boolean,
    seekable: Boolean,
): List<PipAction> {
    val toggle = when (playback) {
        PlayerPlayback.Paused -> PipAction(PipActionKind.Play)
        PlayerPlayback.Offline -> PipAction(PipActionKind.Play, enabled = false)
        PlayerPlayback.Playing, PlayerPlayback.Starting -> PipAction(PipActionKind.Pause)
    }
    if (!seekable) {
        return listOf(
            toggle,
            PipAction(PipActionKind.AudioOnly, enabled = playback != PlayerPlayback.Offline),
        )
    }
    val canSeek = playbackConfirmed && playback != PlayerPlayback.Offline
    return listOf(
        PipAction(PipActionKind.SeekBack, enabled = canSeek),
        toggle,
        PipAction(PipActionKind.SeekForward, enabled = canSeek),
    )
}

internal fun pipSeekPositionMs(
    positionMs: Long,
    deltaSeconds: Int,
    durationSeconds: Long,
): Long {
    val moved = (positionMs + deltaSeconds * MILLIS_PER_SECOND).coerceAtLeast(0L)
    val durationMs = durationSeconds * MILLIS_PER_SECOND
    return if (durationMs > 0L && positionMs <= durationMs) moved.coerceAtMost(durationMs) else moved
}

internal fun pipRemoteActions(
    context: Context,
    actions: List<PipAction>,
    durationSeconds: Long,
): List<RemoteAction> = actions.map { item -> pipRemoteAction(context, item, durationSeconds) }

private fun pipRemoteAction(
    context: Context,
    item: PipAction,
    durationSeconds: Long,
): RemoteAction {
    val iconRes = when (item.kind) {
        PipActionKind.SeekBack -> R.drawable.ic_seek_back_10
        PipActionKind.Play -> R.drawable.ic_play
        PipActionKind.Pause -> R.drawable.ic_pause
        PipActionKind.SeekForward -> R.drawable.ic_seek_forward_10
        PipActionKind.AudioOnly -> R.drawable.ic_headphones
    }
    val titleRes = when (item.kind) {
        PipActionKind.SeekBack -> R.string.player_seek_back_10
        PipActionKind.Play -> R.string.player_play
        PipActionKind.Pause -> R.string.player_pause
        PipActionKind.SeekForward -> R.string.player_seek_forward_10
        PipActionKind.AudioOnly -> R.string.player_audio_only
    }
    val title = context.getString(titleRes)
    val intent = Intent(context, PipActionReceiver::class.java)
        .setAction(item.kind.action)
        .putExtra(EXTRA_DURATION_SECONDS, durationSeconds)
    val pendingIntent = PendingIntent.getBroadcast(
        context,
        item.kind.ordinal,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    return RemoteAction(Icon.createWithResource(context, iconRes), title, title, pendingIntent).apply {
        isEnabled = item.enabled
    }
}

internal fun MainActivity.updatePip(enabled: Boolean, target: PipPlaybackTarget) {
    pipEnabled = enabled && hasPipFeature()
    pipTarget = target
    applyPipParams(autoEnter = pipEnabled)
}

internal fun MainActivity.observePipPlayback() {
    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.STARTED) {
            combine(StreamPlayback.playback, StreamPlayback.playbackConfirmed) { playback, confirmed ->
                playback to confirmed
            }.collect {
                applyPipParams(autoEnter = pipEnabled)
            }
        }
    }
}

internal fun MainActivity.moveToBackgroundAudio() {
    if (!isInPictureInPictureMode || StreamPlayback.channelOffline) return
    AppLog.i(PLAYER_NAV_LOG_TAG, "picture-in-picture to background audio")
    pip.onBackgroundAudio()
    moveTaskToBack(true)
}

internal var activePipActivity: WeakReference<MainActivity>? = null

class PipActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val durationSeconds = intent?.getLongExtra(EXTRA_DURATION_SECONDS, 0L) ?: 0L
        when (intent?.action) {
            PipActionKind.Play.action -> if (!StreamPlayback.channelOffline) StreamPlayback.play()
            PipActionKind.Pause.action -> StreamPlayback.pause()
            PipActionKind.SeekBack.action -> seekFromPip(-TAP_SEEK_STEP_SECONDS, durationSeconds)
            PipActionKind.SeekForward.action -> seekFromPip(TAP_SEEK_STEP_SECONDS, durationSeconds)
            PipActionKind.AudioOnly.action -> activePipActivity?.get()?.moveToBackgroundAudio()
        }
    }
}

private fun seekFromPip(deltaSeconds: Int, durationSeconds: Long) {
    if (!StreamPlayback.isPlaybackConfirmed || StreamPlayback.channelOffline) return
    val targetMs = pipSeekPositionMs(
        positionMs = StreamPlayback.positionMs,
        deltaSeconds = deltaSeconds,
        durationSeconds = durationSeconds,
    )
    StreamPlayback.seekTo(targetMs)
}

private const val EXTRA_DURATION_SECONDS = "duration_seconds"
private const val MILLIS_PER_SECOND = 1_000L
