package name.alexwayfer.customtv.player

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import name.alexwayfer.customtv.data.HTTP_SERVER_ERROR
import name.alexwayfer.customtv.diagnostics.AppLog

/** What the player does as its page loads, fails, or navigates away. */
internal data class PlayerPageEvents(
    val hideTopOverlay: () -> Unit,
    val onPlayerPageStarted: () -> Unit,
    val onPlayerPageLoaded: () -> Unit,
    val onPlayerPageFailed: (reason: String) -> Unit,
    val restorePlayer: () -> Unit,
    val playlistArrival: () -> () -> Unit,
)

internal class PlayerNavigationClient(
    private val handler: Handler,
    private val isReleased: () -> Boolean,
    private val events: PlayerPageEvents,
    private val mediaNetworkPage: () -> String,
) : WebViewClient() {
    private val workerScripts = TwitchWorkerInterceptor()

    override fun shouldOverrideUrlLoading(
        view: WebView,
        request: WebResourceRequest,
    ): Boolean {
        val blocked = shouldBlockPlayerNavigation(request.url, request.isForMainFrame)
        if (blocked && request.isForMainFrame && request.hasGesture()) {
            openExternalPlayerLink(view.context, request.url)
        }
        return blocked
    }

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
        if (isReleased()) null else workerScripts.intercept(request, view.context.assets, mediaNetworkPage())
            ?: UsherAudioOnly.intercept(request, events.playlistArrival)

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        if (isReleased() || !isPlayerDocumentUrl(url)) return
        events.onPlayerPageStarted()
        events.hideTopOverlay()
    }

    override fun onPageCommitVisible(view: WebView, url: String) {
        if (isReleased() || !isPlayerDocumentUrl(url)) return
        events.hideTopOverlay()
    }

    override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: WebResourceError,
    ) {
        if (isReleased()) return
        if (isPlayerStylesheetUrl(request.url)) {
            AppLog.w(PLAYER_LOG_TAG, "Player stylesheet failed, error ${error.errorCode}")
        }
        if (!request.isForMainFrame) return
        events.onPlayerPageFailed("error ${error.errorCode}")
    }

    override fun onReceivedHttpError(
        view: WebView,
        request: WebResourceRequest,
        errorResponse: WebResourceResponse,
    ) {
        if (isReleased()) return
        val code = errorResponse.statusCode
        if (isPlayerStylesheetUrl(request.url)) {
            AppLog.w(PLAYER_LOG_TAG, "Player stylesheet failed, HTTP $code")
        }
        if (!request.isForMainFrame) return
        if (code >= HTTP_SERVER_ERROR.first) {
            events.onPlayerPageFailed("HTTP $code")
        } else {
            AppLog.w(PLAYER_LOG_TAG, "Page answered HTTP $code")
        }
    }

    override fun onPageFinished(view: WebView, url: String) {
        if (isReleased() || url == "about:blank") return
        if (!isPlayerDocumentUrl(url)) {
            AppLog.w(PLAYER_LOG_TAG, "Left the player page, restoring it")
            events.restorePlayer()
            return
        }
        events.onPlayerPageLoaded()
        events.hideTopOverlay()
        OVERLAY_RETRY_DELAYS_MS.forEach { delay ->
            handler.postDelayed({ events.hideTopOverlay() }, delay)
        }
    }

    private companion object {
        val OVERLAY_RETRY_DELAYS_MS = longArrayOf(400, 1_200, 2_500)
    }
}

private fun openExternalPlayerLink(context: Context, uri: Uri) {
    val scheme = uri.scheme?.lowercase() ?: return
    if (scheme != "http" && scheme != "https") return
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (_: ActivityNotFoundException) {
    }
}
