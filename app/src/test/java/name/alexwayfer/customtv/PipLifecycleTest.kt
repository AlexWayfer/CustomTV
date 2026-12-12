package name.alexwayfer.customtv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PipLifecycleTest {
    @Test
    fun normalLaunchStaysOutOfPictureInPicture() {
        val pip = PipLifecycle()

        assertFalse(pip.sync(isInPictureInPictureMode = false))
        assertFalse(pip.inPictureInPicture.value)
        assertFalse(pip.onResume(isInPictureInPictureMode = false))
        assertFalse(pip.shouldScheduleCloseCheck(screenOn = true, changingConfigurations = false))
    }

    @Test
    fun recreatingTheActivityInPictureInPictureKeepsTheModeAndTheSession() {
        val oldInstance = PipLifecycle()
        oldInstance.onModeChanged(true)
        assertFalse(oldInstance.shouldScheduleCloseCheck(screenOn = true, changingConfigurations = true))

        // Android recreates MainActivity directly in PiP (onCreate -> onStart -> onResume -> onPause) without
        // calling onPictureInPictureModeChanged(true) on the new instance.
        val recreated = PipLifecycle()
        assertTrue(recreated.sync(isInPictureInPictureMode = true))
        assertTrue(recreated.inPictureInPicture.value)
        assertFalse(recreated.sync(isInPictureInPictureMode = true))
        assertFalse(recreated.onResume(isInPictureInPictureMode = true))
        assertTrue(recreated.inPictureInPicture.value)

        // Closing the PiP window afterwards still stops watching.
        assertTrue(recreated.shouldScheduleCloseCheck(screenOn = true, changingConfigurations = false))
        recreated.onModeChanged(false)
        assertEquals(
            PipCloseCheck.Closed,
            recreated.checkClose(
                stillStopped = true,
                screenOn = true,
                changingConfigurations = false,
                isInPictureInPictureMode = false,
            ),
        )
    }

    @Test
    fun expandingPictureInPictureClearsTheModeAndTheSessionWithoutClosing() {
        val pip = PipLifecycle()
        pip.onModeChanged(true)

        pip.onModeChanged(false)
        assertFalse(pip.inPictureInPicture.value)
        assertFalse(pip.onResume(isInPictureInPictureMode = false))
        assertFalse(pip.shouldScheduleCloseCheck(screenOn = true, changingConfigurations = false))
    }

    @Test
    fun closingPictureInPictureStopsWatchingAndReportsResumeOnce() {
        val pip = PipLifecycle()
        pip.onModeChanged(true)

        assertTrue(pip.shouldScheduleCloseCheck(screenOn = true, changingConfigurations = false))
        pip.onModeChanged(false)
        assertEquals(
            PipCloseCheck.Closed,
            pip.checkClose(
                stillStopped = true,
                screenOn = true,
                changingConfigurations = false,
                isInPictureInPictureMode = false,
            ),
        )
        assertTrue(pip.onResume(isInPictureInPictureMode = false))
        assertFalse(pip.onResume(isInPictureInPictureMode = false))
    }

    @Test
    fun delayedModeUpdateRechecksUpToTheLimit() {
        val pip = PipLifecycle()
        pip.onModeChanged(true)
        assertTrue(pip.shouldScheduleCloseCheck(screenOn = true, changingConfigurations = false))

        repeat(MAX_PIP_CLOSE_CHECK_ATTEMPTS) {
            assertEquals(
                PipCloseCheck.Recheck,
                pip.checkClose(
                    stillStopped = true,
                    screenOn = true,
                    changingConfigurations = false,
                    isInPictureInPictureMode = true,
                ),
            )
        }
        assertEquals(
            PipCloseCheck.Ignore,
            pip.checkClose(
                stillStopped = true,
                screenOn = true,
                changingConfigurations = false,
                isInPictureInPictureMode = true,
            ),
        )
    }

    @Test
    fun turningOffTheScreenOrOpeningAnExternalLinkDoesNotClosePictureInPicture() {
        val pip = PipLifecycle()
        pip.onModeChanged(true)
        assertFalse(pip.shouldScheduleCloseCheck(screenOn = false, changingConfigurations = false))

        pip.onLeavingForExternalLink()
        assertFalse(pip.shouldScheduleCloseCheck(screenOn = true, changingConfigurations = false))
        assertEquals(
            PipCloseCheck.Ignore,
            pip.checkClose(
                stillStopped = true,
                screenOn = true,
                changingConfigurations = false,
                isInPictureInPictureMode = false,
            ),
        )

        pip.onExternalLinkFailed()
        assertTrue(pip.shouldScheduleCloseCheck(screenOn = true, changingConfigurations = false))
    }

    @Test
    fun transitioningToPipStaysUntilModeChangesResumesOrEnterIsRejected() {
        val pip = PipLifecycle()
        assertFalse(pip.enteringPictureInPicture.value)

        pip.onTransitioningToPip(true)
        assertTrue(pip.enteringPictureInPicture.value)
        assertFalse(pip.inPictureInPicture.value)

        // Android's config-at-end PiP transition clears isTransitioningToPip as the animation ends,
        // ~300 ms before onPictureInPictureModeChanged(true) arrives.
        pip.onTransitioningToPip(false)
        assertTrue(pip.enteringPictureInPicture.value)

        pip.onModeChanged(true)
        assertFalse(pip.enteringPictureInPicture.value)
        assertTrue(pip.inPictureInPicture.value)

        // A late UI-state callback while already in PiP does not re-enter the transitional state.
        pip.onTransitioningToPip(true)
        assertFalse(pip.enteringPictureInPicture.value)

        pip.onModeChanged(false)
        pip.onTransitioningToPip(true)
        pip.onEnterPipRejected()
        assertFalse(pip.enteringPictureInPicture.value)

        pip.onTransitioningToPip(true)
        pip.onResume(isInPictureInPictureMode = false)
        assertFalse(pip.enteringPictureInPicture.value)
    }

    @Test
    fun leavingPipForBackgroundAudioSkipsCloseCheckAndResumeAfterClose() {
        val pip = PipLifecycle()
        pip.onModeChanged(true)

        pip.onBackgroundAudio()
        pip.onModeChanged(false)
        assertFalse(pip.inPictureInPicture.value)
        assertFalse(pip.shouldScheduleCloseCheck(screenOn = true, changingConfigurations = false))
        assertEquals(
            PipCloseCheck.Ignore,
            pip.checkClose(
                stillStopped = true,
                screenOn = true,
                changingConfigurations = false,
                isInPictureInPictureMode = false,
            ),
        )
        assertFalse(pip.onResume(isInPictureInPictureMode = false))
    }
}
