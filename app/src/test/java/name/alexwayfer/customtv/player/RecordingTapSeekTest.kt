package name.alexwayfer.customtv.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingTapSeekTest {
    @Test
    fun theOuterSharesOfTheWidthSeekAndTheMiddleDoesNot() {
        assertEquals(TapSide.Back, tapSide(x = 0f, width = 1000f))
        assertEquals(TapSide.Back, tapSide(x = 349f, width = 1000f))
        assertEquals(TapSide.Middle, tapSide(x = 350f, width = 1000f))
        assertEquals(TapSide.Middle, tapSide(x = 500f, width = 1000f))
        assertEquals(TapSide.Middle, tapSide(x = 650f, width = 1000f))
        assertEquals(TapSide.Forward, tapSide(x = 651f, width = 1000f))
        assertEquals(TapSide.Forward, tapSide(x = 1000f, width = 1000f))
    }

    @Test
    fun aVideoWithoutWidthHasOnlyTheMiddle() {
        assertEquals(TapSide.Middle, tapSide(x = 0f, width = 0f))
    }

    @Test
    fun aQuickSecondTapOnTheSameSideStartsSeeking() {
        assertTrue(seeks(TapSide.Forward, TapSide.Forward, sinceLastTapMs = 300))
        assertTrue(seeks(TapSide.Back, TapSide.Back, sinceLastTapMs = 0))
    }

    @Test
    fun aSlowSecondTapOrOneOnTheOtherSideDoesNotStartSeeking() {
        assertFalse(seeks(TapSide.Forward, TapSide.Forward, sinceLastTapMs = 301))
        assertFalse(seeks(TapSide.Back, TapSide.Forward, sinceLastTapMs = 100))
        assertFalse(seeks(null, TapSide.Forward, sinceLastTapMs = 100))
    }

    @Test
    fun whileASeriesRunsATapOnEitherSideSeeksEvenASlowOne() {
        assertTrue(seeks(TapSide.Forward, TapSide.Forward, sinceLastTapMs = 900, seriesRunning = true))
        assertTrue(seeks(TapSide.Forward, TapSide.Back, sinceLastTapMs = 900, seriesRunning = true))
    }

    @Test
    fun aTapInTheMiddleNeverSeeks() {
        assertFalse(seeks(TapSide.Middle, TapSide.Middle, sinceLastTapMs = 100))
        assertFalse(seeks(TapSide.Forward, TapSide.Middle, sinceLastTapMs = 100, seriesRunning = true))
    }

    /** [tapSeeks] with a double-tap timeout of 300 ms. */
    private fun seeks(previous: TapSide?, side: TapSide, sinceLastTapMs: Long, seriesRunning: Boolean = false) =
        tapSeeks(previous, side, sinceLastTapMs, doubleTapTimeoutMs = 300, seriesRunning = seriesRunning)

    @Test
    fun eachTapMovesTheSeriesTenSecondsItsWay() {
        assertEquals(10.0, tapSeekOffset(0.0, TapSide.Forward, startSeconds = 100.0, durationSeconds = 600), 0.0)
        assertEquals(30.0, tapSeekOffset(20.0, TapSide.Forward, startSeconds = 100.0, durationSeconds = 600), 0.0)
        assertEquals(-10.0, tapSeekOffset(0.0, TapSide.Back, startSeconds = 100.0, durationSeconds = 600), 0.0)
    }

    @Test
    fun aTapTheOtherWayTakesTenSecondsOffTheSeries() {
        assertEquals(20.0, tapSeekOffset(30.0, TapSide.Back, startSeconds = 100.0, durationSeconds = 600), 0.0)
        assertEquals(0.0, tapSeekOffset(-10.0, TapSide.Forward, startSeconds = 100.0, durationSeconds = 600), 0.0)
    }

    @Test
    fun theSeriesStaysWithinTheRecording() {
        assertEquals(-7.0, tapSeekOffset(0.0, TapSide.Back, startSeconds = 7.0, durationSeconds = 600), 0.0)
        assertEquals(5.0, tapSeekOffset(0.0, TapSide.Forward, startSeconds = 595.0, durationSeconds = 600), 0.0)
    }

    @Test
    fun anUnknownDurationBoundsOnlyTheStart() {
        assertEquals(10.0, tapSeekOffset(0.0, TapSide.Forward, startSeconds = 1_000.0, durationSeconds = 0), 0.0)
        assertEquals(-3.0, tapSeekOffset(0.0, TapSide.Back, startSeconds = 3.0, durationSeconds = 0), 0.0)
    }

    @Test
    fun aFullscreenStreamTapAnywhereArmsAndSwitchesTheChatMode() {
        assertTrue(
            tapArmsFullscreenChatSwitch(
                fullscreen = true,
                recording = false,
                side = TapSide.Back,
                endedSeekSeries = false,
            ),
        )
        assertTrue(
            tapSwitchesFullscreenChat(
                armed = true,
                fullscreen = true,
                recording = false,
                side = TapSide.Forward,
                withinDoubleTap = true,
            ),
        )
    }

    @Test
    fun aFullscreenRecordingSwitchesTheChatOnlyInTheMiddleOutsideASeekSeries() {
        assertFalse(
            tapArmsFullscreenChatSwitch(
                fullscreen = true,
                recording = true,
                side = TapSide.Forward,
                endedSeekSeries = false,
            ),
        )
        assertFalse(
            tapArmsFullscreenChatSwitch(
                fullscreen = true,
                recording = true,
                side = TapSide.Middle,
                endedSeekSeries = true,
            ),
        )
        assertTrue(
            tapArmsFullscreenChatSwitch(
                fullscreen = true,
                recording = true,
                side = TapSide.Middle,
                endedSeekSeries = false,
            ),
        )
        assertFalse(
            tapSwitchesFullscreenChat(
                armed = true,
                fullscreen = true,
                recording = true,
                side = TapSide.Forward,
                withinDoubleTap = true,
            ),
        )
        assertTrue(
            tapSwitchesFullscreenChat(
                armed = true,
                fullscreen = true,
                recording = true,
                side = TapSide.Middle,
                withinDoubleTap = true,
            ),
        )
    }

    @Test
    fun chatDoesNotSwitchOutsideFullscreenUnarmedOrPastTheDoubleTapTimeout() {
        assertFalse(
            tapArmsFullscreenChatSwitch(
                fullscreen = false,
                recording = false,
                side = TapSide.Middle,
                endedSeekSeries = false,
            ),
        )
        assertFalse(
            tapSwitchesFullscreenChat(
                armed = false,
                fullscreen = true,
                recording = false,
                side = TapSide.Middle,
                withinDoubleTap = true,
            ),
        )
        assertFalse(
            tapSwitchesFullscreenChat(
                armed = true,
                fullscreen = false,
                recording = false,
                side = TapSide.Middle,
                withinDoubleTap = true,
            ),
        )
        assertFalse(
            tapSwitchesFullscreenChat(
                armed = true,
                fullscreen = true,
                recording = false,
                side = TapSide.Middle,
                withinDoubleTap = false,
            ),
        )
    }

    @Test
    fun singleTappingAFullscreenStreamWaitsForTheDoubleTapTimeoutBeforeTogglingControls() {
        val harness = TapHarness(recording = false, fullscreen = true, controlsShown = false)

        harness.tap(x = 150f, at = 1_000L)
        harness.advanceTo(1_299L)
        assertEquals(false, harness.controlsShown)
        assertEquals(0, harness.chromeTaps)

        harness.advanceTo(1_300L)
        assertEquals(true, harness.controlsShown)
        assertEquals(1, harness.chromeTaps)
        assertEquals(0, harness.chatSwitches)
    }

    @Test
    fun doubleTappingAFullscreenStreamSwitchesChatWithoutFlashingControlsAndResetsForAThirdTap() {
        val harness = TapHarness(recording = false, fullscreen = true, controlsShown = false)

        harness.tap(x = 150f, at = 1_000L)
        harness.tap(x = 150f, at = 1_120L)
        assertEquals(false, harness.controlsShown)
        assertEquals(0, harness.chromeTaps)
        assertEquals(1, harness.chatSwitches)

        // A third quick tap starts a new pending tap instead of switching the chat a second time.
        harness.tap(x = 150f, at = 1_220L)
        assertEquals(false, harness.controlsShown)
        assertEquals(0, harness.chromeTaps)
        assertEquals(1, harness.chatSwitches)

        // A fourth quick tap finishes the second double tap without ever showing the controls.
        harness.tap(x = 150f, at = 1_320L)
        harness.advanceTo(1_700L)
        assertEquals(false, harness.controlsShown)
        assertEquals(0, harness.chromeTaps)
        assertEquals(2, harness.chatSwitches)
    }

    @Test
    fun doubleTappingWithShownControlsKeepsThemShownWithoutToggling() {
        val harness = TapHarness(recording = false, fullscreen = true, controlsShown = true)

        harness.tap(x = 850f, at = 1_000L)
        harness.tap(x = 850f, at = 1_100L)
        harness.advanceTo(1_500L)
        assertEquals(true, harness.controlsShown)
        assertEquals(0, harness.chromeTaps)
        assertEquals(1, harness.chatSwitches)
    }

    @Test
    fun aFullscreenRecordingSeeksOnTheSidesAndSwitchesChatInTheMiddleWithoutFlashingControls() {
        val harness = TapHarness(recording = true, fullscreen = true, controlsShown = false)

        harness.tap(x = 850f, at = 1_000L)
        assertEquals(false, harness.controlsShown)
        harness.tap(x = 850f, at = 1_100L)
        assertEquals(listOf(110.0), harness.seeks)
        assertEquals(true, harness.controlsShown)
        assertEquals(1, harness.chromeTaps)
        assertEquals(0, harness.chatSwitches)

        // The first middle tap ends the running seek series and hides the controls at once, without arming chat.
        harness.tap(x = 500f, at = 1_200L)
        assertEquals(false, harness.controlsShown)
        assertEquals(2, harness.chromeTaps)

        // The next double tap in the middle switches the chat without bringing up the center pause button.
        harness.tap(x = 500f, at = 1_300L)
        assertEquals(false, harness.controlsShown)
        harness.tap(x = 500f, at = 1_400L)
        harness.advanceTo(1_800L)
        assertEquals(false, harness.controlsShown)
        assertEquals(2, harness.chromeTaps)
        assertEquals(1, harness.chatSwitches)
    }

    @Test
    fun seekingARecordingWithShownControlsLeavesThemUpWithoutBlinking() {
        val harness = TapHarness(recording = true, fullscreen = false, controlsShown = true)

        harness.tap(x = 850f, at = 1_000L)
        harness.tap(x = 850f, at = 1_100L)
        harness.advanceTo(1_500L)
        assertEquals(listOf(110.0), harness.seeks)
        assertEquals(true, harness.controlsShown)
        assertEquals(0, harness.chromeTaps)
    }

    @Test
    fun aPortraitRecordingTogglesAtOnceInTheMiddleAndWaitsOnTheSides() {
        val harness = TapHarness(recording = true, fullscreen = false, controlsShown = false)

        harness.tap(x = 500f, at = 1_000L)
        assertEquals(true, harness.controlsShown)
        assertEquals(1, harness.chromeTaps)

        harness.tap(x = 850f, at = 2_000L)
        harness.advanceTo(2_299L)
        assertEquals(true, harness.controlsShown)
        harness.advanceTo(2_300L)
        assertEquals(false, harness.controlsShown)
        assertEquals(2, harness.chromeTaps)
    }

    @Test
    fun cancellingOrLeavingFullscreenDropsAPendingSingleTapAndDisarmsDoubleTap() {
        val portrait = TapHarness(recording = false, fullscreen = false, controlsShown = false)
        portrait.tap(x = 500f, at = 1_000L)
        portrait.tap(x = 500f, at = 1_100L)
        assertEquals(0, portrait.chatSwitches)

        val cancelled = TapHarness(recording = false, fullscreen = true, controlsShown = false)
        cancelled.tap(x = 500f, at = 1_000L)
        cancelled.cancel()
        cancelled.advanceTo(1_400L)
        assertEquals(false, cancelled.controlsShown)
        assertEquals(0, cancelled.chromeTaps)

        cancelled.tap(x = 500f, at = 1_450L)
        assertEquals(0, cancelled.chatSwitches)
    }
}

private data class ScheduledTapCallback(val dueAt: Long, val runnable: Runnable)

private class TapHarness(
    recording: Boolean,
    fullscreen: Boolean,
    var controlsShown: Boolean,
) {
    var chatSwitches = 0
    var chromeTaps = 0
    val seeks = mutableListOf<Double>()
    private var clock = 0L
    private val scheduled = mutableListOf<ScheduledTapCallback>()
    private val tapSeek = RecordingTapSeek(
        scheduleEnd = { runnable, delayMs -> scheduled += ScheduledTapCallback(clock + delayMs, runnable) },
        cancelEnd = { runnable -> scheduled.removeAll { it.runnable === runnable } },
        doubleTapTimeoutMs = 300L,
        now = { clock },
        player = TapSeekPlayer(
            positionSeconds = { 100.0 },
            durationSeconds = { 600L },
            controlsVisible = { controlsShown },
            seek = { seeks += it },
            chromeTap = { visible ->
                chromeTaps++
                controlsShown = !visible
            },
            onSeries = {},
            isRecording = { recording },
            canSwitchFullscreenChat = { fullscreen },
            onSwitchFullscreenChat = { chatSwitches++ },
        ),
    )

    fun tap(x: Float, at: Long) {
        advanceTo(at)
        tapSeek.onTap(x, width = 1_000f)
    }

    fun advanceTo(at: Long) {
        while (true) {
            val next = scheduled.filter { it.dueAt <= at }.minByOrNull { it.dueAt } ?: break
            scheduled.remove(next)
            clock = next.dueAt
            next.runnable.run()
        }
        clock = at
    }

    fun cancel() {
        tapSeek.cancel()
    }
}
