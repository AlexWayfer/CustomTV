package name.alexwayfer.customtv

import android.app.PictureInPictureUiState
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import name.alexwayfer.customtv.data.AppSettingsStore
import name.alexwayfer.customtv.diagnostics.AppLog
import name.alexwayfer.customtv.data.TwitchTrainCatalog
import name.alexwayfer.customtv.links.OutsideLinkRoute
import name.alexwayfer.customtv.links.TwitchLinkRequest
import name.alexwayfer.customtv.links.linkHandlerPackage
import name.alexwayfer.customtv.links.openInBrowser
import name.alexwayfer.customtv.links.outsideLinkRoute
import name.alexwayfer.customtv.links.twitchLinkTarget
import name.alexwayfer.customtv.ui.ActivityStatistics
import name.alexwayfer.customtv.ui.CustomTvApp
import name.alexwayfer.customtv.ui.PLAYER_NAV_LOG_TAG
import name.alexwayfer.customtv.ui.PremiumAccessGate
import name.alexwayfer.customtv.ui.theme.CustomTvTheme
import name.alexwayfer.customtv.ui.watch.sleep.SleepTimer

class MainActivity : ComponentActivity() {
    private val pip = PipLifecycle()
    val inPictureInPicture: StateFlow<Boolean> get() = pip.inPictureInPicture
    val enteringPictureInPicture: StateFlow<Boolean> get() = pip.enteringPictureInPicture

    var onPipClosed: (() -> Unit)? = null
    var onResumeAfterPipClosed: (() -> Unit)? = null

    internal var pipEnabled = false
    internal var pipTarget = PipPlaybackTarget()
    internal val pipVideoSources = PipVideoSources { applyPipParams(autoEnter = pipEnabled) }
    private val pipCloseHandler = Handler(Looper.getMainLooper())
    private val confirmPipClose: Runnable = object : Runnable {
        override fun run() {
            val check = pip.checkClose(
                stillStopped = !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
                screenOn = getSystemService(PowerManager::class.java)?.isInteractive != false,
                changingConfigurations = isChangingConfigurations,
                isInPictureInPictureMode = isInPictureInPictureMode,
            )
            when (check) {
                PipCloseCheck.Closed -> {
                    // Closing picture-in-picture stops watching, as closing the app does; the timer goes with it.
                    SleepTimer.cancel()
                    onPipClosed?.invoke()
                }
                PipCloseCheck.Recheck -> pipCloseHandler.postDelayed(this, PIP_CLOSE_RECHECK_DELAY_MS)
                PipCloseCheck.Ignore -> Unit
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        syncPip(pip, isInPictureInPictureMode, "create")
        observePipPlayback()
        enableEdgeToEdge()
        // Keeps SurfaceFlinger from delegating PiP Task corner clipping to ViewRootImpl, whose mCornerRadii
        // latches the pre-resize scaled radius during config-at-end PiP transitions on Android 17.
        window.setFormat(PixelFormat.TRANSLUCENT)
        offerLaunchRequests(this, intent)
        setContent {
            val settings by AppSettingsStore.restored.collectAsStateWithLifecycle()
            CustomTvTheme(amoledBlack = settings?.amoledBlack == true) {
                PremiumAccessGate {
                    ActivityStatistics()
                    CustomTvApp()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        offerLaunchRequests(this, intent)
    }

    fun enterPip(): Boolean {
        if (!pipEnabled || isInPictureInPictureMode) return pipEnabled && isInPictureInPictureMode
        pip.onTransitioningToPip(true)
        val entered = try {
            enterPictureInPictureMode(pipParams(autoEnter = pipEnabled))
        } catch (_: IllegalStateException) {
            false
        }
        if (!entered) pip.onEnterPipRejected()
        return entered
    }

    fun openExternalLink(url: String) {
        val route = outsideLinkRoute(linkHandlerPackage(packageManager, url), packageName, twitchLinkTarget(url))
        if (route == OutsideLinkRoute.App) {
            TwitchLinkRequest.offer(url)
            return
        }
        pip.onLeavingForExternalLink()
        enterPip()
        if (route == OutsideLinkRoute.Browser) {
            if (!openInBrowser(this, url)) pip.onExternalLinkFailed()
            return
        }
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        } catch (_: ActivityNotFoundException) {
            pip.onExternalLinkFailed()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && pipEnabled) {
            enterPip()
        }
    }

    override fun onPictureInPictureUiStateChanged(pipState: PictureInPictureUiState) {
        super.onPictureInPictureUiStateChanged(pipState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            pip.onTransitioningToPip(pipState.isTransitioningToPip)
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        AppLog.i(PLAYER_NAV_LOG_TAG, "picture-in-picture ${if (isInPictureInPictureMode) "on" else "off"}")
        pip.onModeChanged(isInPictureInPictureMode)
    }

    override fun onResume() {
        super.onResume()
        if (pip.onResume(isInPictureInPictureMode)) {
            onResumeAfterPipClosed?.invoke()
        }
    }

    override fun onStart() {
        pipCloseHandler.removeCallbacks(confirmPipClose)
        super.onStart()
        syncPip(pip, isInPictureInPictureMode, "start")
        TwitchTrainCatalog.onAppOpen(this)
    }

    override fun onStop() {
        super.onStop()
        val screenOn = getSystemService(PowerManager::class.java)?.isInteractive != false
        if (pip.shouldScheduleCloseCheck(screenOn = screenOn, changingConfigurations = isChangingConfigurations)) {
            pipCloseHandler.removeCallbacks(confirmPipClose)
            pipCloseHandler.postDelayed(confirmPipClose, PIP_CLOSE_CONFIRM_DELAY_MS)
        }
    }

    override fun onDestroy() {
        pipCloseHandler.removeCallbacks(confirmPipClose)
        super.onDestroy()
    }

    private companion object {
        const val PIP_CLOSE_CONFIRM_DELAY_MS = 500L
        const val PIP_CLOSE_RECHECK_DELAY_MS = 250L
    }
}

private fun syncPip(pip: PipLifecycle, inPip: Boolean, at: String) {
    if (pip.sync(inPip)) {
        AppLog.i(PLAYER_NAV_LOG_TAG, "picture-in-picture ${if (inPip) "on" else "off"} at $at")
    }
}
