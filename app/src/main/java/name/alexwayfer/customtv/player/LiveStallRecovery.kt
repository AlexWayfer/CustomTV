package name.alexwayfer.customtv.player

import android.os.SystemClock
import name.alexwayfer.customtv.diagnostics.AppLog

/** Runs what [LiveStallWatchdog] decides on the live page's reports, and logs each step with what the video showed. */
internal class LiveStallRecovery(
    private val isLive: () -> Boolean,
    private val isPlaybackConfirmed: () -> Boolean,
    private val restartPlayer: () -> Unit,
    private val reloadPage: () -> Unit,
) {
    private val watchdog = LiveStallWatchdog()
    // The state of Twitch's player last logged during a recovery, so each change shows once.
    private var recoveryState: String? = null

    fun canRetryPlaylist(): Boolean = watchdog.networkGraceElapsed(SystemClock.elapsedRealtime())

    fun networkChanged() {
        watchdog.networkChanged(SystemClock.elapsedRealtime())
        recoveryState = null
    }

    fun tick(tick: LiveTick) {
        // A network stall or an active restart can leave the stream's own track active. Android's playback list cannot
        // identify its owner.
        val canRecover = if (watchdog.recovering || watchdog.networkRecoveryPending) {
            StreamPlayback.canAutomaticallyPlayIgnoringUnattributedAudio
        } else {
            StreamPlayback.canAutomaticallyPlay
        }
        val watch = LiveStallWatchdog.watch(
            live = isLive(),
            playbackConfirmed = isPlaybackConfirmed(),
            // An assistant holding playback is not a stall, even if Twitch still reports Playing or Buffering.
            userPaused = !canRecover,
            tick = tick,
        )
        val action = watchdog.tick(SystemClock.elapsedRealtime(), watch, tick)
        logRecoveryState(tick)
        if (action == LiveStallAction.None) return
        val step = when (action) {
            LiveStallAction.RestartPlayer -> "restarting the player"
            LiveStallAction.ReloadPage -> "reloading the page"
            else -> "no steps left"
        }
        AppLog.w(
            PLAYER_LOG_TAG,
            "Live stuck at ${tick.positionSeconds} s, ${tick.latencySeconds} s behind, ${tick.state}, " +
                "buffered ${tick.buffered}, waiting for playlist with low buffer " +
                "${tick.waitingForPlaylistWithLowBuffer}, slow media network ${tick.slowMediaNetwork}: $step",
        )
        when (action) {
            LiveStallAction.RestartPlayer -> restartPlayer()
            LiveStallAction.ReloadPage -> reloadPage()
            else -> Unit
        }
    }

    fun reset() {
        watchdog.reset()
        recoveryState = null
    }

    private fun logRecoveryState(tick: LiveTick) {
        if (!watchdog.recovering) {
            if (recoveryState != null) {
                AppLog.i(PLAYER_LOG_TAG, "Live recovery over at ${tick.positionSeconds} s, ${tick.state}")
            }
            recoveryState = null
            return
        }
        if (tick.state == recoveryState) return
        recoveryState = tick.state
        AppLog.i(
            PLAYER_LOG_TAG,
            "Live recovering at ${tick.positionSeconds} s, ${tick.state}, buffered ${tick.buffered}",
        )
    }
}
