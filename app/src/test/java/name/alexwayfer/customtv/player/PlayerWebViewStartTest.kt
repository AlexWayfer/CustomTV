package name.alexwayfer.customtv.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerWebViewStartTest {
    @Test
    fun framesDrawOnlyWhileTheScreenIsStartedAndOn() {
        assertTrue(playerDrawsFrames(started = true, displayOff = false))
        assertFalse(playerDrawsFrames(started = false, displayOff = false))
        assertFalse(playerDrawsFrames(started = true, displayOff = true))
    }

    @Test
    fun theFirstDrawnFrameKeepsTheBlackPlaceholder() {
        assertFalse(playerWebViewStarts(framesDrawn = 0, drawingFrames = true))
        assertFalse(playerWebViewStarts(framesDrawn = 1, drawingFrames = true))
    }

    @Test
    fun theWebViewStartsAfterTheScreenHasBeenDrawn() {
        assertTrue(playerWebViewStarts(framesDrawn = 2, drawingFrames = true))
    }

    @Test
    fun theWebViewStartsAtOnceWhenNoFramesAreDrawn() {
        assertTrue(playerWebViewStarts(framesDrawn = 0, drawingFrames = false))
    }
}
