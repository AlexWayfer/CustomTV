package name.alexwayfer.customtv

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What confirming a stopped picture-in-picture session should do next. */
internal enum class PipCloseCheck {
    Ignore,
    Closed,
    Recheck,
}

/**
 * Tracks whether [MainActivity] is in picture-in-picture, including across an activity recreation
 * while the PiP window stays open, and distinguishes closing the PiP window from expanding it or
 * recreating the activity.
 */
internal class PipLifecycle {
    private val _inPictureInPicture = MutableStateFlow(false)
    val inPictureInPicture: StateFlow<Boolean> = _inPictureInPicture

    private val _enteringPictureInPicture = MutableStateFlow(false)
    val enteringPictureInPicture: StateFlow<Boolean> = _enteringPictureInPicture

    private var session = false
    private var closed = false
    private var leavingForExternalLink = false
    private var closeCheckAttempts = 0

    /** Syncs with Android's current mode in `onCreate` and `onStart` (recreating in PiP does not call mode-changed). */
    fun sync(isInPictureInPictureMode: Boolean): Boolean {
        val changed = _inPictureInPicture.value != isInPictureInPictureMode
        _inPictureInPicture.value = isInPictureInPictureMode
        _enteringPictureInPicture.value = false
        if (isInPictureInPictureMode) {
            session = true
        }
        return changed
    }

    /**
     * Updates from `PictureInPictureUiState.isTransitioningToPip` and [MainActivity.enterPip]. A `false` arrives as the
     * PiP animation ends, ahead of `onPictureInPictureModeChanged(true)` under config-at-end transitions, so
     * [enteringPictureInPicture] stays set until [onModeChanged], [onResume], [sync], or [onEnterPipRejected].
     */
    fun onTransitioningToPip(transitioning: Boolean) {
        if (transitioning && !_inPictureInPicture.value) {
            _enteringPictureInPicture.value = true
        }
    }

    fun onEnterPipRejected() {
        _enteringPictureInPicture.value = false
    }

    fun onModeChanged(isInPictureInPictureMode: Boolean) {
        _inPictureInPicture.value = isInPictureInPictureMode
        _enteringPictureInPicture.value = false
        if (isInPictureInPictureMode) {
            session = true
        }
    }

    /** Returns true when resuming after the user closed the PiP window earlier. */
    fun onResume(isInPictureInPictureMode: Boolean): Boolean {
        leavingForExternalLink = false
        _inPictureInPicture.value = isInPictureInPictureMode
        _enteringPictureInPicture.value = false
        session = isInPictureInPictureMode
        val resumedAfterClose = closed && !isInPictureInPictureMode
        if (resumedAfterClose) {
            closed = false
        }
        return resumedAfterClose
    }

    /** Leaves picture-in-picture for background audio without treating the subsequent stop as a user dismissal. */
    fun onBackgroundAudio() {
        session = false
        closed = false
    }

    fun onLeavingForExternalLink() {
        leavingForExternalLink = true
    }

    fun onExternalLinkFailed() {
        leavingForExternalLink = false
    }

    /** True when `onStop` should schedule the delayed check for a dismissed PiP window. */
    fun shouldScheduleCloseCheck(screenOn: Boolean, changingConfigurations: Boolean): Boolean {
        val schedule = !leavingForExternalLink && session && screenOn && !changingConfigurations
        if (schedule) closeCheckAttempts = 0
        return schedule
    }

    fun checkClose(
        stillStopped: Boolean,
        screenOn: Boolean,
        changingConfigurations: Boolean,
        isInPictureInPictureMode: Boolean,
    ): PipCloseCheck = when {
        leavingForExternalLink || !session || !stillStopped || !screenOn || changingConfigurations ->
            PipCloseCheck.Ignore
        !isInPictureInPictureMode -> {
            session = false
            closed = true
            PipCloseCheck.Closed
        }
        closeCheckAttempts < MAX_PIP_CLOSE_CHECK_ATTEMPTS -> {
            closeCheckAttempts += 1
            PipCloseCheck.Recheck
        }
        else -> PipCloseCheck.Ignore
    }
}

internal const val MAX_PIP_CLOSE_CHECK_ATTEMPTS = 10
