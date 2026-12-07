package name.alexwayfer.customtv.player

import android.os.Handler
import android.os.SystemClock
import name.alexwayfer.customtv.diagnostics.AppLog

private val PLAYER_RELOAD_DELAYS_MS = longArrayOf(1_000, 4_000, 12_000)

/**
 * What [PlayerPageRecovery] does to the page: reloads Twitch's player in it or the whole page, hides the video, and
 * logs the page's state before it reloads a page that did not start.
 */
internal data class PlayerPageActions(
    val reloadPlayer: () -> Unit,
    val reloadPage: () -> Unit,
    val concealSurface: () -> Unit,
    val logPlayerState: (then: () -> Unit) -> Unit,
)

/**
 * Brings a stuck player page back: a page that does not answer or does not start, Twitch's player error, and the
 * error screen's own reload. Each kind of retry counts its attempts until the next load or playback.
 */
internal class PlayerPageRecovery(
    private val handler: Handler,
    private val isReleased: () -> Boolean,
    private val isSurfaceRevealed: () -> Boolean,
    private val actions: PlayerPageActions,
) {
    val pageLoad = PlayerPageLoad()
    // Counts the loads, so a reload that waited for the page's state skips a page that a newer load replaced.
    // The playlist's request reads it on a WebView thread.
    @Volatile private var loads = 0
    private var playlistLoaded = false
    private var waitedOnceMore = false
    /** The loaded channel or recording has played. */
    var playbackConfirmed = false
        private set
    private var ready = false
    private var withheld = false
    private var loadStartedAt = 0L
    private var automaticReloadAttempts = 0
    private var playerReloadPending = false
    private var startupReloadAttempts = 0
    private var networkAvailable = true
    private var errorReload: ErrorReload? = null
    private val playerReload = Runnable {
        playerReloadPending = false
        if (isReleased() || StreamPlayback.isExplicitlyPaused) return@Runnable
        actions.reloadPlayer()
    }
    private val pageResponseWatchdog = Runnable {
        if (pageLoad.awaitingResponse) pageFailed("no response")
    }
    private val failedReload = Runnable {
        if (isReleased() || StreamPlayback.userPaused) return@Runnable
        actions.reloadPage()
    }
    // Reloads a page that did not start once its state is in the log.
    private val reloadStuckPage = {
        val load = loads
        actions.logPlayerState {
            // A load that started meanwhile, such as on a network switch, has already replaced the page.
            if (!isReleased() && load == loads) actions.reloadPage()
        }
    }
    private val startupWatchdog: Runnable = Runnable {
        if (isReleased()) return@Runnable
        val state = if (ready) "Ready" else "Not ready"
        val skip = PlayerPageReloads.noPlaybackReloadSkip(
            played = playbackConfirmed,
            withheld = withheld,
            explicitlyPaused = StreamPlayback.isExplicitlyPaused,
        )
        if (skip != null) {
            AppLog.i(PLAYER_LOG_TAG, "$state, no playback after $sinceLoadMs ms, not reloading: $skip")
            return@Runnable
        }
        if (PlayerPageReloads.waitsOnceMore(playlistLoaded, waitedOnceMore)) {
            waitedOnceMore = true
            val delay = PlayerPageReloads.onceMoreDelayMs(startupReloadAttempts)
            AppLog.i(
                PLAYER_LOG_TAG,
                "$state, no playback after $sinceLoadMs ms, the playlist answered: waiting $delay ms more",
            )
            handler.postDelayed(startupWatchdog, delay)
            return@Runnable
        }
        startupReloadAttempts += 1
        // A pause the app read from the page does not keep it, but it explains a Play button shown meanwhile.
        val pauseRead = if (StreamPlayback.userPaused) ", though the page reported a pause" else ""
        AppLog.w(
            PLAYER_LOG_TAG,
            "$state, no playback after $sinceLoadMs ms$pauseRead, reloading the page (attempt $startupReloadAttempts)",
        )
        reloadStuckPage()
    }
    private inner class ErrorReload : Runnable {
        var waitingForNetwork = false
            private set

        override fun run() {
            if (!canReload()) return
            actions.logPlayerState {
                // Playback, a newer attempt, or another network loss can arrive while WebView answers.
                if (canReload()) {
                    errorReload = null
                    startupReloadAttempts += 1
                    AppLog.w(
                        PLAYER_LOG_TAG,
                        "No video after the error screen's reload, reloading the page (attempt $startupReloadAttempts)",
                    )
                    actions.reloadPage()
                }
            }
        }

        private fun canReload(): Boolean {
            if (errorReload !== this || isReleased()) return false
            if (!PlayerPageReloads.reloadsAfterErrorReload(isSurfaceRevealed(), StreamPlayback.isExplicitlyPaused)) {
                return false
            }
            waitingForNetwork = !networkAvailable
            return networkAvailable
        }
    }

    /** A page starts loading; a reload of the same target keeps counting its startup attempts. */
    fun start(resetStartupReloads: Boolean) {
        loads += 1
        playbackConfirmed = false
        ready = false
        withheld = false
        playlistLoaded = false
        waitedOnceMore = false
        if (resetStartupReloads) startupReloadAttempts = 0
        loadStartedAt = SystemClock.elapsedRealtime()
        resetAutomaticReloads()
        handler.removeCallbacks(startupWatchdog)
        handler.removeCallbacks(failedReload)
        pageLoad.start()
        handler.removeCallbacks(pageResponseWatchdog)
        handler.postDelayed(pageResponseWatchdog, PlayerPageReloads.delayMs(startupReloadAttempts))
    }

    val sinceLoadMs: Long
        get() = SystemClock.elapsedRealtime() - loadStartedAt

    fun resetAutomaticReloads() {
        automaticReloadAttempts = 0
        playerReloadPending = false
        handler.removeCallbacks(playerReload)
        errorReload?.let(handler::removeCallbacks)
        errorReload = null
    }

    /** A fallback whose wait ran out offline can run once the default network is usable again. */
    fun networkAvailabilityChanged(available: Boolean) {
        networkAvailable = available
        if (available) errorReload?.takeIf { it.waitingForNetwork }?.run()
    }

    /** Whether this playing report is the first since the load or the channel's last offline screen. */
    fun confirmPlayback(): Boolean {
        if (playbackConfirmed) return false
        playbackConfirmed = true
        handler.removeCallbacks(startupWatchdog)
        AppLog.i(PLAYER_LOG_TAG, "Playing after $sinceLoadMs ms")
        return true
    }

    /** The server answered the page; a resource that hangs from here on must not keep the player from starting. */
    fun pageResponded() {
        if (pageLoad.respond()) {
            handler.removeCallbacks(pageResponseWatchdog)
            pageLoaded(finished = false)
        }
    }

    /** The page loaded, or with [finished] false only answered: the wait for the first playback starts again. */
    fun pageLoaded(finished: Boolean = true) {
        if (finished) {
            if (!pageLoad.finish()) return
            handler.removeCallbacks(pageResponseWatchdog)
            AppLog.i(PLAYER_LOG_TAG, "Page loaded after $sinceLoadMs ms")
        }
        if (playbackConfirmed) return
        handler.removeCallbacks(startupWatchdog)
        handler.postDelayed(startupWatchdog, PlayerPageReloads.delayMs(startupReloadAttempts))
    }

    /**
     * Any thread, as the player asks for its playlist: what tells this load that the playlist came. Taken before the
     * request, so an answer that comes after a newer load started does not count for that one.
     */
    val playlistArrival: () -> () -> Unit = {
        val load = loads
        { handler.post { if (load == loads) playlistLoaded = true } }
    }

    /** The page explains the missing video: the channel is offline, or Twitch's audience gate waits for a tap. */
    fun videoWithheld() {
        playbackConfirmed = false
        withheld = true
        handler.removeCallbacks(startupWatchdog)
        resetAutomaticReloads()
    }

    fun pageFailed(reason: String) {
        if (isReleased() || !pageLoad.fail()) return
        handler.removeCallbacks(pageResponseWatchdog)
        AppLog.w(PLAYER_LOG_TAG, "Page failed after $sinceLoadMs ms: $reason")
        if (StreamPlayback.userPaused) return
        startupReloadAttempts += 1
        val delay = PlayerPageReloads.failedReloadDelayMs(sinceLoadMs)
        AppLog.i(PLAYER_LOG_TAG, "Reloading the page in $delay ms (attempt $startupReloadAttempts)")
        handler.postDelayed(failedReload, delay)
    }

    fun playerReady() {
        if (!ready) AppLog.i(PLAYER_LOG_TAG, "Ready after $sinceLoadMs ms")
        ready = true
    }

    fun playerError() {
        if (isReleased() || StreamPlayback.isExplicitlyPaused || playerReloadPending) return
        val delay = PLAYER_RELOAD_DELAYS_MS.getOrNull(automaticReloadAttempts)
        if (delay == null) {
            AppLog.w(PLAYER_LOG_TAG, "Player error, no automatic reloads left")
            return
        }
        actions.concealSurface()
        automaticReloadAttempts += 1
        playerReloadPending = true
        AppLog.w(PLAYER_LOG_TAG, "Player error, reload $automaticReloadAttempts in $delay ms")
        handler.postDelayed(playerReload, delay)
    }

    fun errorScreenReload() {
        if (isReleased()) return
        AppLog.i(PLAYER_LOG_TAG, "Error screen reload pressed")
        actions.concealSurface()
        // A player that keeps loading without a network shows no error again: reload the page as at start.
        startupReloadAttempts = 0
        // The wait after this reload takes over from the wait for the first playback.
        handler.removeCallbacks(startupWatchdog)
        errorReload?.let(handler::removeCallbacks)
        val reload = ErrorReload()
        errorReload = reload
        handler.postDelayed(reload, PlayerPageReloads.delayMs(startupReloadAttempts))
    }
}
