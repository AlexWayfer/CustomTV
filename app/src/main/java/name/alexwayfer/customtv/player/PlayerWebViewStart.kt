package name.alexwayfer.customtv.player

import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

private const val PLAYER_WEB_VIEW_START_FRAMES = 2

/**
 * Whether Compose draws frames for this window: a stopped activity pauses the recomposer's frame clock, and a blanked
 * display stops VSYNC, so waiting on `withFrameNanos` would hang until the screen returns.
 */
internal fun playerDrawsFrames(started: Boolean, displayOff: Boolean): Boolean = started && !displayOff

internal fun playerWebViewStarts(framesDrawn: Int, drawingFrames: Boolean): Boolean =
    !drawingFrames || framesDrawn >= PLAYER_WEB_VIEW_START_FRAMES

@Composable
internal fun rememberPlayerDrawsFrames(
    lifecycle: Lifecycle = LocalLifecycleOwner.current.lifecycle,
): Boolean {
    val lifecycleState by lifecycle.currentStateAsState()
    val context = LocalContext.current.applicationContext
    val displayManager = remember(context) { context.getSystemService(DisplayManager::class.java) }
    var displayOff by remember(displayManager) { mutableStateOf(defaultDisplayOff(displayManager)) }
    DisposableEffect(displayManager) {
        if (displayManager == null) return@DisposableEffect onDispose { }
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    displayOff = defaultDisplayOff(displayManager)
                }
            }
        }
        displayManager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        displayOff = defaultDisplayOff(displayManager)
        onDispose { displayManager.unregisterDisplayListener(listener) }
    }
    return playerDrawsFrames(
        started = lifecycleState.isAtLeast(Lifecycle.State.STARTED),
        displayOff = displayOff,
    )
}

/**
 * The WebView starts a few frames after the player opens, so the screen around it draws first; when no frames are
 * drawn, such as on the lock screen, it starts at once and stays started once the screen returns.
 */
@Composable
internal fun rememberPlayerWebViewStarts(): Boolean {
    val drawingFrames = rememberPlayerDrawsFrames()
    var framesDrawn by remember {
        mutableIntStateOf(if (drawingFrames) 0 else PLAYER_WEB_VIEW_START_FRAMES)
    }
    LaunchedEffect(drawingFrames) {
        if (!drawingFrames) {
            framesDrawn = PLAYER_WEB_VIEW_START_FRAMES
            return@LaunchedEffect
        }
        while (!playerWebViewStarts(framesDrawn, drawingFrames = true)) {
            withFrameNanos { }
            framesDrawn += 1
        }
    }
    return playerWebViewStarts(framesDrawn, drawingFrames)
}

private fun defaultDisplayOff(displayManager: DisplayManager?): Boolean =
    displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.state == Display.STATE_OFF
