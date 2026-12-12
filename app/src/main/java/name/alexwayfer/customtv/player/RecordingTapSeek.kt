package name.alexwayfer.customtv.player

import android.os.Handler
import kotlin.math.roundToInt

internal enum class TapSide { Back, Middle, Forward }

/** A running series of seeking taps: how far it moved the recording in all, back below zero. */
internal data class TapSeekSeries(val seconds: Int)

/** Where a tap lands across the video: the outer [TAP_SEEK_SIDE_SHARE] on either side seeks, the middle does not. */
internal fun tapSide(x: Float, width: Float): TapSide = when {
    width <= 0f -> TapSide.Middle
    x < width * TAP_SEEK_SIDE_SHARE -> TapSide.Back
    x > width * (1f - TAP_SEEK_SIDE_SHARE) -> TapSide.Forward
    else -> TapSide.Middle
}

/**
 * Whether a tap on a side seeks: a quick second tap on the same side starts a series, and while one runs every tap on
 * either side goes on with it. A tap in the middle never seeks.
 */
internal fun tapSeeks(
    previous: TapSide?,
    side: TapSide,
    sinceLastTapMs: Long,
    doubleTapTimeoutMs: Long,
    seriesRunning: Boolean,
): Boolean = side != TapSide.Middle &&
    (seriesRunning || side == previous && sinceLastTapMs in 0..doubleTapTimeoutMs)

/**
 * Whether a single tap on the video can start a double tap that switches the full screen chat: in full screen, outside
 * a seek series, anywhere on a stream or in the middle of a recording.
 */
internal fun tapArmsFullscreenChatSwitch(
    fullscreen: Boolean,
    recording: Boolean,
    side: TapSide,
    endedSeekSeries: Boolean,
): Boolean = when {
    !fullscreen || endedSeekSeries -> false
    recording -> side == TapSide.Middle
    else -> true
}

/**
 * Whether a tap on the video finishes a double tap that switches the full screen chat: after an armed first tap within
 * the double-tap timeout, still in full screen, anywhere on a stream or in the middle of a recording.
 */
internal fun tapSwitchesFullscreenChat(
    armed: Boolean,
    fullscreen: Boolean,
    recording: Boolean,
    side: TapSide,
    withinDoubleTap: Boolean,
): Boolean = when {
    !armed || !fullscreen || !withinDoubleTap -> false
    recording -> side == TapSide.Middle
    else -> true
}

/**
 * The series' move after one more tap on [side]: [TAP_SEEK_STEP_SECONDS] back or forward from [offsetSeconds], counted
 * from [startSeconds], where the series began. The place it leads to stays within the recording; a [durationSeconds]
 * of 0 is unknown and bounds only the start.
 */
internal fun tapSeekOffset(offsetSeconds: Double, side: TapSide, startSeconds: Double, durationSeconds: Long): Double {
    val direction = when (side) {
        TapSide.Back -> -1
        TapSide.Middle -> 0
        TapSide.Forward -> 1
    }
    val offset = (offsetSeconds + direction * TAP_SEEK_STEP_SECONDS).coerceAtLeast(-startSeconds)
    return if (durationSeconds > 0) offset.coerceAtMost(durationSeconds - startSeconds) else offset
}

/** The recording the taps seek in, and the player's chrome they show or hide. */
internal data class TapSeekPlayer(
    val positionSeconds: () -> Double,
    val durationSeconds: () -> Long,
    val controlsVisible: () -> Boolean,
    val seek: (seconds: Double) -> Unit,
    /** A tap that toggles the chrome and the controls, given whether the controls show now. */
    val chromeTap: (controlsVisible: Boolean) -> Unit,
    /** The series after each seeking tap, and null once it ends. */
    val onSeries: (TapSeekSeries?) -> Unit,
    val isRecording: () -> Boolean = { true },
    val canSwitchFullscreenChat: () -> Boolean = { false },
    val onSwitchFullscreenChat: () -> Unit = {},
)

/**
 * Taps on a recording's video, or on a full screen stream's bare video: a single tap that could start a double tap
 * waits [doubleTapTimeoutMs] before toggling the controls through [TapSeekPlayer.chromeTap], so a quick second tap on a
 * recording's side seeks without blinking shown controls and a quick second tap anywhere on a full screen stream or in
 * the middle of a full screen recording switches the chat mode without bringing up the controls or center pause button.
 */
internal class RecordingTapSeek(
    private val scheduleEnd: (Runnable, Long) -> Unit,
    private val cancelEnd: (Runnable) -> Unit,
    private val doubleTapTimeoutMs: Long,
    private val now: () -> Long,
    private val player: TapSeekPlayer,
) {
    constructor(
        handler: Handler,
        doubleTapTimeoutMs: Long,
        now: () -> Long,
        player: TapSeekPlayer,
    ) : this(
        scheduleEnd = handler::postDelayed,
        cancelEnd = handler::removeCallbacks,
        doubleTapTimeoutMs = doubleTapTimeoutMs,
        now = now,
        player = player,
    )

    private var lastSide: TapSide? = null
    private var lastTapAt = -doubleTapTimeoutMs - 1
    private var seriesRunning = false
    private var seriesStartSeconds = 0.0
    private var seriesOffsetSeconds = 0.0
    private var chatSwitchArmed = false
    private var pendingChromeTap = false
    private var touchDownElapsedMs: Long? = null
    private val seriesEnd = Runnable { endSeries() }
    private val chromeTapDue = Runnable { runPendingChromeTap() }

    /**
     * Holds a waiting single tap while a second finger touch is down, so the controls do not toggle underneath it and
     * a tap put down in time still counts as a double tap when it lifts.
     */
    fun onTouchDown() {
        touchDownElapsedMs = null
        if (!pendingChromeTap) return
        val elapsedMs = now() - lastTapAt
        if (elapsedMs in 0..doubleTapTimeoutMs) {
            cancelEnd(chromeTapDue)
            touchDownElapsedMs = elapsedMs
        }
    }

    fun onTap(x: Float, width: Float) {
        val recording = player.isRecording()
        val side = tapSide(x, width)
        val at = now()
        val sinceLastTapMs = touchDownElapsedMs ?: (at - lastTapAt)
        touchDownElapsedMs = null
        val seeks = recording && tapSeeks(lastSide, side, sinceLastTapMs, doubleTapTimeoutMs, seriesRunning)
        lastTapAt = at
        if (seeks) {
            handleSeekTap(side)
            return
        }
        val wasSeriesRunning = seriesRunning
        // A tap outside a seeking series ends the series at once.
        endSeries()
        val fullscreen = player.canSwitchFullscreenChat()
        val withinDoubleTap = sinceLastTapMs in 0..doubleTapTimeoutMs
        if (tapSwitchesFullscreenChat(chatSwitchArmed, fullscreen, recording, side, withinDoubleTap)) {
            switchFullscreenChat()
        } else {
            handleSingleTap(fullscreen, recording, side, wasSeriesRunning)
        }
    }

    fun cancel() {
        cancelPendingChromeTap()
        endSeries()
        lastSide = null
        chatSwitchArmed = false
    }

    private fun handleSingleTap(
        fullscreen: Boolean,
        recording: Boolean,
        side: TapSide,
        endedSeekSeries: Boolean,
    ) {
        cancelPendingChromeTap()
        lastSide = if (recording) side else null
        chatSwitchArmed = tapArmsFullscreenChatSwitch(fullscreen, recording, side, endedSeekSeries)
        val waitsForDoubleTap = chatSwitchArmed || (recording && side != TapSide.Middle)
        if (waitsForDoubleTap) {
            pendingChromeTap = true
            scheduleEnd(chromeTapDue, doubleTapTimeoutMs)
        } else {
            player.chromeTap(player.controlsVisible())
        }
    }

    private fun runPendingChromeTap() {
        if (!pendingChromeTap) return
        pendingChromeTap = false
        touchDownElapsedMs = null
        lastSide = null
        chatSwitchArmed = false
        player.chromeTap(player.controlsVisible())
    }

    private fun cancelPendingChromeTap() {
        pendingChromeTap = false
        touchDownElapsedMs = null
        cancelEnd(chromeTapDue)
    }

    private fun handleSeekTap(side: TapSide) {
        cancelPendingChromeTap()
        chatSwitchArmed = false
        lastSide = side
        if (!seriesRunning) {
            seriesRunning = true
            seriesStartSeconds = player.positionSeconds()
            seriesOffsetSeconds = 0.0
        }
        seriesOffsetSeconds =
            tapSeekOffset(seriesOffsetSeconds, side, seriesStartSeconds, player.durationSeconds())
        player.seek(seriesStartSeconds + seriesOffsetSeconds)
        player.onSeries(TapSeekSeries(seriesOffsetSeconds.roundToInt()))
        cancelEnd(seriesEnd)
        scheduleEnd(seriesEnd, TAP_SEEK_HOLD_MS)
        if (!player.controlsVisible()) player.chromeTap(false)
    }

    private fun switchFullscreenChat() {
        cancelPendingChromeTap()
        chatSwitchArmed = false
        lastSide = null
        player.onSwitchFullscreenChat()
    }

    private fun endSeries() {
        cancelEnd(seriesEnd)
        if (!seriesRunning) return
        seriesRunning = false
        player.onSeries(null)
    }
}

/** The share of the video's width on either side where taps seek. */
internal const val TAP_SEEK_SIDE_SHARE = 0.35f

/** How far each seeking tap moves a recording. */
internal const val TAP_SEEK_STEP_SECONDS = 10

/** How long a series stays on screen after its last tap, taking more taps on either side. */
internal const val TAP_SEEK_HOLD_MS = 1_000L
