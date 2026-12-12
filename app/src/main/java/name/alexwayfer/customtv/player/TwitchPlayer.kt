package name.alexwayfer.customtv.player

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.SystemClock
import android.view.ViewConfiguration
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.createBitmap
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import java.util.UUID
import name.alexwayfer.customtv.data.AppSettingsStore
import name.alexwayfer.customtv.data.ChannelAvatarRepository
import name.alexwayfer.customtv.data.StreamStatusEvent
import name.alexwayfer.customtv.diagnostics.AppLog
import name.alexwayfer.customtv.ui.settings.beforeRestore
import kotlin.math.roundToInt

internal const val PLAYER_LOG_TAG = "Player"

/** What the player page reports back to the screen around it. */
internal data class PlayerEvents(
    val onPositionSeconds: (Double) -> Unit = {},
    val onSeekSeconds: (Double) -> Unit = {},
    val onTap: (playerControlsVisible: Boolean, reachedPage: Boolean) -> Unit = { _, _ -> },
    val onFullscreenChatDoubleTap: () -> Unit = {},
    val onControlsVisible: (Boolean) -> Unit = {},
    val onControlBarHeightPx: (Int) -> Unit = {},
    /** Where a recording's seek bar sits on the page. */
    val onSeekbar: (PlayerSeekbar) -> Unit = {},
    val onSettingsMenuOpen: (Boolean) -> Unit = {},
    val onWaitingForVideo: (Boolean) -> Unit = {},
    val onDismissDrag: (offsetY: Float) -> Unit = {},
    val onDismissDragEnd: (offsetY: Float, velocityY: Float) -> Unit = { _, _ -> },
    val onHorizontalDrag: (offsetX: Float) -> Unit = {},
    val onHorizontalDragEnd: (offsetX: Float, velocityX: Float) -> Unit = { _, _ -> },
    /** Reports whether a pinch has zoomed the picture: while zoomed, the chrome and the player's controls hide. */
    val onZoomChanged: (Boolean) -> Unit = {},
    /** Takes the page's control matcher, so the app's own buttons line up with the player's controls. */
    val chrome: PlayerChrome? = null,
)

/** Which swipes and taps on the player move it rather than reach the page. */
internal data class PlayerGestures(
    val enableMinimizeSwipe: Boolean = true,
    val enableExpandSwipe: Boolean = false,
    val enableHorizontalDismiss: Boolean = false,
    val tapExpands: Boolean = false,
    val fullscreenChatDoubleTap: Boolean = false,
)

@Composable
internal fun TwitchPlayer(
    target: TwitchPlaybackTarget,
    events: PlayerEvents,
    /** The screen shows its chrome with the player's controls, so Pause shows in the middle. */
    controlsUp: Boolean,
    /** The player rests at its full size, with nothing of the screen's over its middle. */
    centerFree: Boolean,
    fullscreenQuality: Boolean,
    modifier: Modifier = Modifier,
    gestures: PlayerGestures = PlayerGestures(),
    inPictureInPicture: Boolean = false,
    enteringPictureInPicture: Boolean = false,
    /**
     * The player is in the corner or on its way there: Twitch's controls stay out of sight, as in picture-in-picture,
     * without a tap that would play a paused stream.
     */
    shrunk: Boolean = false,
    /** Room between a recording's time labels and its seek bar, where the screen draws over the page. */
    seekbarGap: Dp = 0.dp,
    /** Room Twitch's audience plaque keeps clear of the video's left and right edges. */
    disclosureRoom: PlayerDisclosureRoom = PlayerDisclosureRoom(),
    /** Full-player width kept across picture-in-picture so the WebView scales without resizing. */
    pipFullWidthPx: Int = 0,
) {
    val context = LocalContext.current
    val serviceOwner = remember { Any() }
    var host by remember { mutableStateOf<TwitchWebViewHost?>(null) }
    var waitingForVideo by remember(target.key) { mutableStateOf(true) }
    var tapSeekSeries by remember(target.key) { mutableStateOf<TapSeekSeries?>(null) }
    var zoom by remember { mutableStateOf(PlayerZoomTransform()) }
    val showWebView = rememberPlayerWebViewStarts()
    PlayerHostEffects(
        host, inPictureInPicture, enteringPictureInPicture, shrunk,
        fullscreenQuality, seekbarGap, disclosureRoom, serviceOwner,
    )
    Box(modifier.playerPipSource().background(ComposeColor.Black)) {
        if (showWebView) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    TwitchWebViewHost(context).also { host = it }
                },
                update = { view ->
                    view.fullWidthPx = pipFullWidthPx
                    view.bind(events, gestures)
                    view.onTapSeekSeries = { tapSeekSeries = it }
                    view.onZoom = { zoom = it }
                    val waiting = { value: Boolean ->
                        waitingForVideo = value
                        events.onWaitingForVideo(value)
                    }
                    view.onChannelLoading = {
                        waiting(true)
                        // Picture-in-picture looks up the media session only when it opens: one that appears
                        // with the first frame never gets its play and pause button there.
                        PlayerPlaybackService.start(context, serviceOwner, target)
                    }
                    view.onPlaybackStarted = {
                        waiting(false)
                        // A channel that was offline has no session yet when it starts.
                        PlayerPlaybackService.start(context, serviceOwner, target)
                    }
                    view.onOffline = {
                        waiting(false)
                        PlayerPlaybackService.stop(context, serviceOwner)
                    }
                    view.onVideoHidden = { hidden -> waiting(hidden) }
                    view.load(target)
                    events.chrome?.matchControls = view.controls::match
                    events.chrome?.dismissSettings = view.controls::closeSettings
                },
                onRelease = {
                    it.release()
                    host = null
                },
            )
        }
        PlayerOverlays(
            waitingForVideo, tapSeekSeries, zoom, inPictureInPicture, controlsUp, centerFree,
            onResetZoom = { host?.zoom?.reset() },
        )
    }
}

/** What the player draws over the page: the loading spinner, the seeking taps' count, Play or Pause, and the zoom. */
@Composable
private fun BoxScope.PlayerOverlays(
    waitingForVideo: Boolean,
    tapSeekSeries: TapSeekSeries?,
    zoom: PlayerZoomTransform,
    inPictureInPicture: Boolean,
    controlsUp: Boolean,
    centerFree: Boolean,
    onResetZoom: () -> Unit,
) {
    if (waitingForVideo && !inPictureInPicture) {
        CircularProgressIndicator(
            modifier = Modifier
                .align(Alignment.Center)
                .size(36.dp),
            color = ComposeColor.White,
            strokeWidth = 3.dp,
        )
    }
    TapSeekIndicator(series = tapSeekSeries.takeUnless { inPictureInPicture })
    val playback by StreamPlayback.playback.collectAsStateWithLifecycle()
    PlayerPlayPauseButton(
        playerCenterButton(
            playback = playback,
            controlsUp = controlsUp,
            centerFree = centerFree && !inPictureInPicture && !waitingForVideo && tapSeekSeries == null,
        ),
    )
    PlayerZoomResetButton(zoom.scale.takeIf { zoom.zoomed && !inPictureInPicture }, onResetZoom)
}

/**
 * Keeps the page playing out of sight, plays sound only where nobody sees it, and passes on picture-in-picture, the
 * mini player, full screen, and the room over a recording's seek bar.
 */
@Composable
private fun PlayerHostEffects(
    host: TwitchWebViewHost?,
    inPictureInPicture: Boolean,
    enteringPictureInPicture: Boolean,
    shrunk: Boolean,
    fullscreenQuality: Boolean,
    seekbarGap: Dp,
    disclosureRoom: PlayerDisclosureRoom,
    serviceOwner: Any,
) {
    DisposableEffect(host, seekbarGap) {
        host?.seekbarGap?.set(seekbarGap.value.roundToInt())
        onDispose { }
    }
    DisposableEffect(host, disclosureRoom) {
        host?.disclosureRoom?.set(disclosureRoom)
        onDispose { }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val context = LocalContext.current
    DisposableEffect(context, serviceOwner) {
        onDispose { PlayerPlaybackService.stop(context, serviceOwner) }
    }
    DisposableEffect(host, lifecycleOwner, inPictureInPicture) {
        val lifecycle = lifecycleOwner.lifecycle
        val observer = LifecycleEventObserver { _, _ ->
            host?.keepAlive?.keepAwake(inPictureInPicture || lifecycle.currentState < Lifecycle.State.RESUMED)
        }
        lifecycle.addObserver(observer)
        host?.keepAlive?.keepAwake(inPictureInPicture || lifecycle.currentState < Lifecycle.State.RESUMED)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val appSettings by AppSettingsStore.restored.collectAsStateWithLifecycle()
    val screenUnlocked by rememberScreenUnlocked(lifecycleState)
    OfflinePlayerLifecycleEffects(host, inPictureInPicture, screenUnlocked)
    val soundOnly = playerAudioOnly(
        // Not RESUMED: entering or leaving picture-in-picture pauses first and reports the mode after, which would
        // switch to sound only and back on the way. A visible activity stays STARTED.
        background = lifecycleState < Lifecycle.State.STARTED,
        inPictureInPicture = inPictureInPicture,
        screenUnlocked = screenUnlocked,
    )
    DisposableEffect(host, soundOnly) {
        host?.setSoundOnly(soundOnly)
        onDispose { }
    }
    val smoothSound = appSettings.beforeRestore().smoothSound
    DisposableEffect(host, smoothSound) {
        host?.smoothSound?.set(smoothSound)
        onDispose { }
    }
    val hideDisclosure = inPictureInPicture || enteringPictureInPicture
    DisposableEffect(host, inPictureInPicture, shrunk, hideDisclosure) {
        host?.setPlacement(inPictureInPicture, shrunk, hideDisclosure)
        onDispose { }
    }
    DisposableEffect(host, fullscreenQuality) {
        host?.quality?.setFullscreen(fullscreenQuality)
        onDispose { }
    }
}

@Composable
private fun OfflinePlayerLifecycleEffects(
    host: TwitchWebViewHost?,
    inPictureInPicture: Boolean,
    screenUnlocked: Boolean,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(host, lifecycleOwner, inPictureInPicture, screenUnlocked) {
        val lifecycle = lifecycleOwner.lifecycle
        fun updateOfflineBackground() {
            host?.offlinePage?.updateBackground(
                offlinePlayerInBackground(
                    started = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
                    inPictureInPicture = inPictureInPicture,
                    screenUnlocked = screenUnlocked,
                ),
            )
        }
        val observer = LifecycleEventObserver { _, _ -> updateOfflineBackground() }
        lifecycle.addObserver(observer)
        updateOfflineBackground()
        onDispose { lifecycle.removeObserver(observer) }
    }
}

/** Hands the page's reports to [events] and sets which gestures move the player. */
private fun TwitchWebViewHost.bind(events: PlayerEvents, gestures: PlayerGestures) {
    onTap = events.onTap
    onFullscreenChatDoubleTap = events.onFullscreenChatDoubleTap
    onControlsVisible = events.onControlsVisible
    onControlBarHeightPx = events.onControlBarHeightPx
    onSeekbar = events.onSeekbar
    onSettingsMenuOpen = events.onSettingsMenuOpen
    onPositionSeconds = events.onPositionSeconds
    onSeekSeconds = events.onSeekSeconds
    onDismissDrag = events.onDismissDrag
    onDismissDragEnd = events.onDismissDragEnd
    onHorizontalDrag = events.onHorizontalDrag
    onHorizontalDragEnd = events.onHorizontalDragEnd
    onZoomChanged = events.onZoomChanged
    enableMinimizeSwipe = gestures.enableMinimizeSwipe
    enableExpandSwipe = gestures.enableExpandSwipe
    enableHorizontalDismiss = gestures.enableHorizontalDismiss
    tapExpands = gestures.tapExpands
    fullscreenChatDoubleTap = gestures.fullscreenChatDoubleTap
}

@SuppressLint("SetJavaScriptEnabled")
internal class TwitchWebViewHost(
    context: Context,
    val webView: PlayerWebView = PlayerWebView(context),
) : PlayerScaledFrame(context) {
    private val appContext = context.applicationContext
    @Volatile private var mediaNetworkPage = UUID.randomUUID().toString()
    private val scripts = TwitchPlayerScripts(appContext.assets) { mediaNetworkPage }
    var onTap: ((playerControlsVisible: Boolean, reachedPage: Boolean) -> Unit)? = null
    var onFullscreenChatDoubleTap: (() -> Unit)? = null
    var onControlsVisible: ((Boolean) -> Unit)? = null
    var onControlBarHeightPx: ((Int) -> Unit)? = null
    var onSeekbar: ((PlayerSeekbar) -> Unit)? = null
    var onSettingsMenuOpen: ((Boolean) -> Unit)? = null
    var onPositionSeconds: ((Double) -> Unit)? = null
    var onSeekSeconds: ((Double) -> Unit)? = null
    var onTapSeekSeries: ((TapSeekSeries?) -> Unit)? = null
    var onZoom: ((PlayerZoomTransform) -> Unit)? = null
    var onZoomChanged: ((Boolean) -> Unit)? = null
    private var zoomedIn = false
    val quality = PlayerQuality(webView, scripts, isReleased = { released })
    val zoom = PlayerZoomGesture(webView, onSettled = quality::settleZoom) { transform ->
        if (transform.zoomed) tapSeek.cancel()
        if (transform.zoomed != zoomedIn && !released) {
            onZoomChanged?.invoke(transform.zoomed)
            webView.evaluateJavascript(scripts.zoomOverlays(transform.zoomed), null)
        }
        zoomedIn = transform.zoomed
        onZoom?.invoke(transform)
    }
    @Volatile private var touchOnScrollableContent = false
    @Volatile private var touchOnControls = false
    @Volatile private var touchOnVideo = false
    @Volatile private var touchOnDisclosure = false
    private var controlBarPx = 0
    var onDismissDrag: ((Float) -> Unit)? = null
    var onDismissDragEnd: ((Float, Float) -> Unit)? = null
    var onHorizontalDrag: ((Float) -> Unit)? = null
    var onHorizontalDragEnd: ((Float, Float) -> Unit)? = null
    var onChannelLoading: (() -> Unit)? = null
    var onPlaybackStarted: (() -> Unit)? = null
    var onOffline: (() -> Unit)? = null
    var onVideoHidden: ((Boolean) -> Unit)? = null
    var enableMinimizeSwipe = true
    var enableExpandSwipe = false
    var enableHorizontalDismiss = false
    var tapExpands = false
        set(value) {
            field = value
            // The mini player shows the whole picture.
            if (value) zoom.reset()
        }
    var fullscreenChatDoubleTap = false
        set(value) {
            if (!value && field) tapSeek.cancel()
            field = value
        }
    private val mainHandler = Handler(Looper.getMainLooper())
    private var loadedTarget: TwitchPlaybackTarget? = null
    private var pageRequested = false
    private var surfaceRevealed = false
    private var released = false
    val offlinePage: OfflinePlayerPage = OfflinePlayerPage(
        isReleased = { released },
        unload = {
            AppLog.i(PLAYER_LOG_TAG, "Unloading offline player in the background")
            pageRequested = false
            reportedPlaying = false
            recovery.resetAutomaticReloads()
            webView.stopLoading()
            webView.loadUrl("about:blank")
        },
        reload = { restorePlayer() },
    )
    val controls = PlayerControlsMirror(
        handler = mainHandler,
        webView = webView,
        scripts = scripts,
        isReleased = { released },
        isRecording = { loadedTarget is TwitchPlaybackTarget.Video },
        onVisible = { visible -> onControlsVisible?.invoke(visible) },
    )
    private val recovery = PlayerPageRecovery(
        handler = mainHandler,
        isReleased = { released || offlinePage.suspended },
        isSurfaceRevealed = { surfaceRevealed },
        actions = PlayerPageActions(
            reloadPlayer = { webView.evaluateJavascript(scripts.reloadPlayer, null) },
            reloadPage = { restorePlayer(resetStartupReloads = false) },
            concealSurface = ::concealSurface,
            logPlayerState = PlayerStateLog(mainHandler, webView, scripts)::logThen,
        ),
    )
    private val liveStall = LiveStallRecovery(
        isLive = { loadedTarget is TwitchPlaybackTarget.Channel },
        isPlaybackConfirmed = { recovery.playbackConfirmed },
        restartPlayer = { webView.evaluateJavascript(scripts.restartLive, null) },
        reloadPage = { restorePlayer(resetStartupReloads = false) },
    )
    private val networkWatch = PlayerNetworkWatch(
        appContext = appContext,
        handler = mainHandler,
        isLive = { loadedTarget is TwitchPlaybackTarget.Channel },
        onNetworkChanged = liveStall::networkChanged,
        onNetworkAvailabilityChanged = recovery::networkAvailabilityChanged,
    )
    val keepAlive = PlayerKeepAlive(
        appContext = appContext,
        handler = mainHandler,
        webView = webView,
        scripts = scripts,
        isReleased = { released || offlinePage.suspended },
        isCurrentPage = { recovery.pageLoad.current },
    )
    private var soundOnly = false
    val smoothSound = PlayerSmoothSound(webView, scripts, isReleased = { released })
    val seekbarGap = PlayerSeekbarGap(webView, scripts, isReleased = { released })
    val disclosureRoom = PlayerDisclosureRoomHost(webView, scripts, isReleased = { released })
    private var pictureInPicture = false
    private var shrunk = false
    private var hideDisclosure = false
    private var reportedPlaying = false
    private val playbackCommands = StreamPlayback.Commands(
        play = { setStreamPlaying(true) {} },
        pause = { onRun -> setStreamPlaying(false, onRun) },
        seek = { seconds ->
            if (!released) webView.evaluateJavascript(scripts.seek(seconds), null)
        },
        close = { release() },
    )
    private var positionSeconds = 0.0
    private val tapSeek = RecordingTapSeek(
        handler = mainHandler,
        doubleTapTimeoutMs = ViewConfiguration.getDoubleTapTimeout().toLong(),
        now = SystemClock::uptimeMillis,
        player = TapSeekPlayer(
            positionSeconds = { positionSeconds },
            durationSeconds = { (loadedTarget as? TwitchPlaybackTarget.Video)?.durationSeconds ?: 0L },
            controlsVisible = { controls.visible },
            seek = playbackCommands.seek,
            chromeTap = { controlsVisible -> onTap?.invoke(controlsVisible, false) },
            onSeries = { series -> onTapSeekSeries?.invoke(series) },
            isRecording = { loadedTarget is TwitchPlaybackTarget.Video },
            canSwitchFullscreenChat = { fullscreenChatDoubleTap },
            onSwitchFullscreenChat = { onFullscreenChatDoubleTap?.invoke() },
        ),
    )
    private val gestureHandler: PlayerGestureHandler

    init {
        setBackgroundColor(Color.TRANSPARENT)
        webView.setBackgroundColor(Color.TRANSPARENT)
        webView.alpha = 0f
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
        webView.overScrollMode = OVER_SCROLL_NEVER
        setPlayerView(webView)
        webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
        webView.settings.offscreenPreRaster = true
        webView.addJavascriptInterface(
            PlayerPlaybackBridge(
                handler = mainHandler,
                events = PlayerPlaybackEvents(
                    onPlaybackState = ::handlePlaybackState,
                    onBuffering = { StreamPlayback.playerBuffering = it },
                    onInterrupted = StreamInterruption::report,
                    onPositionSeconds = { seconds ->
                        positionSeconds = seconds
                        StreamPlayback.reportPosition(seconds)
                        onPositionSeconds?.invoke(seconds)
                    },
                    onSeekSeconds = { seconds ->
                        positionSeconds = seconds
                        StreamPlayback.reportSeek(seconds)
                        onSeekSeconds?.invoke(seconds)
                    },
                    onPlayerReady = {
                        recovery.playerReady()
                        if (soundOnly) webView.evaluateJavascript(scripts.soundOnly, null)
                    },
                    onOffline = ::handleOffline,
                    // Twitch's audience gate waits for a tap, and the video may not start under it: the page shows.
                    onAudienceGate = {
                        if (!surfaceRevealed) AppLog.i(PLAYER_LOG_TAG, "Audience gate after ${recovery.sinceLoadMs} ms")
                        recovery.videoWithheld()
                        revealSurface()
                    },
                    onPlayerError = recovery::playerError,
                    onPlayerReload = recovery::errorScreenReload,
                    onLiveTick = liveStall::tick,
                ),
                isReleased = { released || offlinePage.suspended },
                isCurrentPage = { recovery.pageLoad.current },
                playlistRetryAllowed = liveStall::canRetryPlaylist,
            ),
            "CustomTvPlayback",
        )
        webView.addJavascriptInterface(
            PlayerDiagnosticsBridge(
                handler = mainHandler,
                isReleased = { released || offlinePage.suspended },
                isCurrentPage = { recovery.pageLoad.current },
            ),
            "CustomTvDiagnostics",
        )
        installWatchMinuteBridge(webView, mainHandler) { page ->
            page == mediaNetworkPage && !released && !offlinePage.suspended && recovery.pageLoad.current &&
                loadedTarget is TwitchPlaybackTarget.Channel
        }
        webView.addJavascriptInterface(
            PlayerControlsBridge(
                handler = mainHandler,
                events = PlayerControlsEvents(
                    onControlsVisible = controls::setVisible,
                    onPageTouch = { scrollable, onControls, onVideo, onDisclosure ->
                        touchOnScrollableContent = scrollable
                        touchOnControls = onControls
                        touchOnVideo = onVideo
                        touchOnDisclosure = onDisclosure
                    },
                    onControlBarFraction = { fraction ->
                        controlBarPx = controlBarHeightPx(fraction, webView.height)
                        onControlBarHeightPx?.invoke(controlBarPx)
                    },
                    onSeekbar = { seekbar -> onSeekbar?.invoke(seekbar) },
                    onSettingsMenu = { open -> onSettingsMenuOpen?.invoke(open) },
                    onHoverAreaMissing = {
                        AppLog.w(PLAYER_LOG_TAG, "Recording controls cannot hide: the player's hover area is missing")
                    },
                    onCopyText = { text -> if (!released) copyToClipboard(appContext, text) },
                ),
            ),
            "CustomTvControls",
        )
        StreamPlayback.bind(playbackCommands, appContext)
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        gestureHandler = PlayerGestureHandler(
            view = webView,
            touchSlop = touchSlop,
            state = PlayerTouchState(
                isReleased = { released },
                isAppTap = { controls.dispatchingTap },
                canMinimize = { enableMinimizeSwipe },
                canExpand = { enableExpandSwipe },
                canDismissHorizontally = { enableHorizontalDismiss },
                canZoom = { surfaceRevealed && !tapExpands && !pictureInPicture },
                controlsVisible = { controls.visible },
                touchOnControls = { touchOnControls },
                touchOnScrollableContent = { touchOnScrollableContent },
                touchOnDisclosure = { touchOnDisclosure },
                statusBarPx = {
                    ViewCompat.getRootWindowInsets(webView)
                        ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())
                        ?.top ?: 0
                },
                tapExpands = { tapExpands },
                tapStaysOffPage = {
                    playerTapStaysOffPage(
                        recording = loadedTarget is TwitchPlaybackTarget.Video,
                        touchOnVideo = touchOnVideo,
                        fullscreenChatDoubleTap = fullscreenChatDoubleTap,
                    )
                },
            ),
            callbacks = PlayerTouchCallbacks(
                onTap = { reachedPage, x ->
                    // A tap past the page on a full player lands on bare video: recordings seek on the sides, and full
                    // screen switches the chat mode on a double tap.
                    if (!reachedPage && !tapExpands && !pictureInPicture) {
                        tapSeek.onTap(x, webView.width.toFloat())
                    } else {
                        tapSeek.cancel()
                        onTap?.invoke(controls.visible, reachedPage)
                    }
                },
                onVerticalDrag = {
                    tapSeek.cancel()
                    onDismissDrag?.invoke(it)
                },
                onVerticalDragEnd = { offset, velocity -> onDismissDragEnd?.invoke(offset, velocity) },
                onHorizontalDrag = {
                    tapSeek.cancel()
                    onHorizontalDrag?.invoke(it)
                },
                onHorizontalDragEnd = { offset, velocity ->
                    onHorizontalDragEnd?.invoke(offset, velocity)
                },
                onTouchDown = tapSeek::onTouchDown,
                onTouchCancel = tapSeek::cancel,
            ),
            zoom = zoom,
        ).also { it.install() }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            javaScriptCanOpenWindowsAutomatically = false
            mediaPlaybackRequiresUserGesture = false
            loadsImagesAutomatically = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        keepAlive.register()
        networkWatch.register()
        webView.webViewClient = PlayerNavigationClient(
            handler = mainHandler,
            isReleased = { released || offlinePage.suspended },
            mediaNetworkPage = { mediaNetworkPage },
            events = PlayerPageEvents(
                hideTopOverlay = ::injectHideTopOverlay,
                onPlayerPageStarted = recovery::pageResponded,
                onPlayerPageLoaded = recovery::pageLoaded,
                onPlayerPageFailed = recovery::pageFailed,
                restorePlayer = ::restorePlayer,
                playlistArrival = recovery.playlistArrival,
            ),
        )
        webView.webChromeClient = object : WebChromeClient() {
            // Without frames, such as right after sound only, the WebView shows its gray poster with a stretched play
            // icon; a clear one leaves the player's black background.
            override fun getDefaultVideoPoster(): Bitmap = createBitmap(1, 1)

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?,
            ): Boolean = false
        }
    }

    fun load(target: TwitchPlaybackTarget, resetStartupReloads: Boolean = true) {
        if (released) return
        if (loadedTarget?.key == target.key) return
        val replacingPage = pageRequested
        pageRequested = true
        loadedTarget = target
        mediaNetworkPage = UUID.randomUUID().toString()
        reportedPlaying = false
        positionSeconds = 0.0
        tapSeek.cancel()
        zoom.reset()
        quality.pageLoading()
        AppLog.i(PLAYER_LOG_TAG, "Loading ${target.key}")
        recovery.start(resetStartupReloads)
        if (resetStartupReloads) liveStall.reset()
        controls.setVisible(false)
        surfaceRevealed = false
        onSettingsMenuOpen?.invoke(false)
        webView.alpha = 0f
        onChannelLoading?.invoke()
        StreamPlayback.prepareForChannel()
        if (replacingPage) {
            webView.stopLoading()
            webView.evaluateJavascript(scripts.stopPage, null)
        }
        webView.loadUrl(playerEmbedUrl(target))
    }

    private fun restorePlayer(resetStartupReloads: Boolean = true) {
        if (offlinePage.suspended) return
        val target = loadedTarget ?: return
        loadedTarget = null
        load(target, resetStartupReloads)
    }

    fun release() {
        if (released) return
        released = true
        StreamPlayback.unbind(playbackCommands)
        tapSeek.cancel()
        onTap = null
        onFullscreenChatDoubleTap = null
        onTapSeekSeries = null
        onZoom = null
        onZoomChanged?.invoke(false)
        onZoomChanged = null
        onControlsVisible?.invoke(false)
        onControlsVisible = null
        onSettingsMenuOpen?.invoke(false)
        onSettingsMenuOpen = null
        onControlBarHeightPx = null
        onSeekbar = null
        onDismissDrag = null
        onDismissDragEnd = null
        onHorizontalDrag = null
        onHorizontalDragEnd = null
        onChannelLoading = null
        onPlaybackStarted = null
        onOffline = null
        onVideoHidden = null
        gestureHandler.release()
        keepAlive.release()
        networkWatch.release()
        mainHandler.removeCallbacksAndMessages(null)
        val destroyPage = Runnable {
            webView.stopLoading()
            webView.loadUrl("about:blank")
            clearPlayerView(webView)
            webView.destroy()
        }
        val closeDelayMs = playerCloseDelayMs(smoothSound.enabled)
        if (closeDelayMs == 0L) {
            destroyPage.run()
            return
        }
        // The sound fades out before the page goes; the view has already left the screen.
        webView.evaluateJavascript(scripts.pause, null)
        mainHandler.postDelayed(destroyPage, closeDelayMs)
    }

    /** Plays or pauses the page; [onRun] once the page has run it, so its reports from then on are after it. */
    private fun setStreamPlaying(playing: Boolean, onRun: () -> Unit) {
        if (released) return
        webView.onResume()
        webView.resumeTimers()
        if (!recovery.pageLoad.current) {
            onRun()
            return
        }
        val loadPage = mediaNetworkPage
        val canRepeat = { !released && mediaNetworkPage == loadPage && recovery.pageLoad.current }
        val js = if (playing) scripts.play(PlayerPlaySource.Command) else scripts.pause
        webView.evaluateJavascript(js) { onRun() }
        mainHandler.postDelayed({
            val repeatStillWanted = if (playing) {
                StreamPlayback.canAutomaticallyPlay
            } else {
                StreamPlayback.isExplicitlyPaused
            }
            if (canRepeat() && repeatStillWanted) {
                val repeat = if (playing) scripts.play(PlayerPlaySource.Repeat) else scripts.pause
                webView.evaluateJavascript(repeat, null)
            }
        }, PLAY_STATE_REPEAT_MS)
        if (playing) {
            mainHandler.postDelayed({
                if (canRepeat() && StreamPlayback.canAutomaticallyPlay) {
                    webView.evaluateJavascript(scripts.play(PlayerPlaySource.LateRepeat), null)
                }
            }, PLAY_LATE_REPEAT_MS)
        }
    }

    private fun injectHideTopOverlay() {
        if (released) return
        smoothSound.pageLoaded()
        disclosureRoom.pageLoaded()
        webView.evaluateJavascript(scripts.hideTopOverlay, null)
        // A page that loaded again needs the same overlay visibility as the previous page.
        if (controlsCovered || hideDisclosure) {
            webView.evaluateJavascript(scripts.pictureInPicture(controlsCovered, hideDisclosure), null)
        }
        seekbarGap.pageLoaded()
    }

    /**
     * In picture-in-picture, and in the corner or on the way there ([shrunk]), the player's controls stay out of
     * sight without a tap.
     */
    fun setPlacement(pictureInPicture: Boolean, shrunk: Boolean, hideDisclosure: Boolean) {
        val unchanged = this.pictureInPicture == pictureInPicture &&
            this.shrunk == shrunk &&
            this.hideDisclosure == hideDisclosure
        if (released || unchanged) return
        val wasControlsCovered = controlsCovered
        val wasHideDisclosure = this.hideDisclosure
        if (pictureInPicture || shrunk) tapSeek.cancel()
        if (pictureInPicture && !this.pictureInPicture) zoom.reset()
        this.pictureInPicture = pictureInPicture
        this.shrunk = shrunk
        this.hideDisclosure = hideDisclosure
        if (controlsCovered != wasControlsCovered || hideDisclosure != wasHideDisclosure) {
            webView.evaluateJavascript(scripts.pictureInPicture(controlsCovered, hideDisclosure), null)
        }
    }

    private val controlsCovered: Boolean
        get() = pictureInPicture || shrunk

    private fun revealSurface() {
        if (released || surfaceRevealed) return
        surfaceRevealed = true
        webView.alpha = 1f
        onVideoHidden?.invoke(false)
    }

    /** Hides the player page while it recovers from an error, with the loading spinner over it. */
    private fun concealSurface() {
        surfaceRevealed = false
        webView.alpha = 0f
        onVideoHidden?.invoke(true)
    }

    /** Plays sound only while nobody sees the video, and brings the video back as it was. */
    fun setSoundOnly(value: Boolean) {
        if (released || soundOnly == value) return
        soundOnly = value
        AppLog.i(PLAYER_LOG_TAG, if (value) "Sound only in the background" else "Video back")
        webView.evaluateJavascript(
            if (value) scripts.soundOnly else scripts.videoQuality,
            null,
        )
    }

    private fun handlePlaybackState(playing: Boolean) {
        // The page reports the state every tick; only a start matters for sound only.
        val started = playing && !reportedPlaying
        reportedPlaying = playing
        if (playing) {
            recovery.resetAutomaticReloads()
            revealSurface()
        }
        if (started) webView.evaluateJavascript(scripts.fullVolume, null)
        if (started) quality.playing()
        // A page that loaded again in the background starts with video.
        if (started && soundOnly) webView.evaluateJavascript(scripts.soundOnly, null)
        if (playing && recovery.confirmPlayback()) onPlaybackStarted?.invoke()
        StreamPlayback.reportActualState(playing)
    }

    private fun handleOffline() {
        val channel = loadedTarget as? TwitchPlaybackTarget.Channel ?: return
        if (StreamPlayback.channelOffline) return
        AppLog.i(PLAYER_LOG_TAG, "Offline after ${recovery.sinceLoadMs} ms")
        recovery.videoWithheld()
        reportedPlaying = false
        revealSurface()
        StreamPlayback.channelOffline = true
        ChannelAvatarRepository.applyStreamStatus(StreamStatusEvent.Offline(channel.login))
        onOffline?.invoke()
        offlinePage.update(offline = true)
    }

    private companion object {
        // Play or pause is sent again a moment later, for a page that missed the first call.
        const val PLAY_STATE_REPEAT_MS = 200L
        const val PLAY_LATE_REPEAT_MS = 700L
    }
}

private fun copyToClipboard(context: Context, text: String) {
    if (text.isBlank()) return
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(null, text))
}
