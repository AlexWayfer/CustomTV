package name.alexwayfer.customtv.player

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.os.Looper
import android.webkit.ValueCallback
import android.webkit.WebViewClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TwitchWebViewHostTest {
    private val context = RuntimeEnvironment.getApplication()
    private val looper = shadowOf(Looper.getMainLooper())
    private val webView = RecordingPlayerWebView(context)
    private val host = TwitchWebViewHost(context, webView)

    @After
    fun tearDown() {
        host.release()
        looper.idleFor(Duration.ofSeconds(1))
    }

    @Test
    fun reloadingStopsTheReplacedPageAndReappliesStartupSettingsWhenTheNewPagePlays() {
        val channel = TwitchPlaybackTarget.Channel("melharucos")
        val url = playerEmbedUrl(channel)
        host.setSoundOnly(true)
        webView.actions.clear()

        host.load(channel)
        assertEquals(listOf("loadUrl:$url"), webView.actions)

        host.keepAlive.keepAwake(background = true)
        looper.idleFor(Duration.ofSeconds(2))
        assertTrue(webView.actions.none { it.startsWith("js:") && it.endsWith("})('background');") })

        webView.navigationClient!!.onPageStarted(webView, url, null)
        webView.actions.clear()
        webView.playbackBridge.onState(true)
        looper.idle()
        assertEquals(1f, webView.alpha)
        assertTrue(webView.actions.any { it.contains("sound-only") || it.contains("customTvAudioHandoff") })

        webView.actions.clear()
        val stalled = "[1774.0, 1804.0]"
        webView.playbackBridge.onLiveTick(1803.9, 8.8, "Buffering", stalled, "0")
        looper.idle()
        repeat(10) {
            looper.idleFor(Duration.ofSeconds(1))
            webView.playbackBridge.onLiveTick(1803.9, 8.8, "Buffering", stalled, "0")
            looper.idle()
        }
        webView.actions.clear()

        repeat(10) {
            looper.idleFor(Duration.ofSeconds(1))
            webView.playbackBridge.onLiveTick(3.9, 4.8, "Buffering", "[0.0, 6.0]", "0")
            looper.idle()
        }
        webView.actions.clear()
        looper.idleFor(Duration.ofSeconds(1))
        webView.playbackBridge.onLiveTick(3.9, 4.8, "Buffering", "[0.0, 6.0]", "0")
        looper.idle()

        assertEquals(0f, webView.alpha)
        assertEquals(3, webView.actions.size)
        assertEquals("stopLoading", webView.actions[0])
        assertTrue(webView.actions[1].startsWith("js:") && webView.actions[1].contains("__customTvStopped"))
        assertEquals("loadUrl:$url", webView.actions[2])

        webView.actions.clear()
        looper.idleFor(Duration.ofSeconds(2))
        assertFalse(webView.actions.any { it.startsWith("js:") && it.endsWith("})('background');") })

        webView.playbackBridge.onState(true)
        looper.idle()
        assertEquals(0f, webView.alpha)

        webView.navigationClient!!.onPageStarted(webView, url, null)
        webView.actions.clear()
        webView.playbackBridge.onState(true)
        looper.idle()

        assertEquals(1f, webView.alpha)
        assertTrue(webView.actions.any { it.contains("customTvAudioHandoff") })
    }

    private class RecordingPlayerWebView(context: Context) : PlayerWebView(context) {
        val actions = mutableListOf<String>()
        val interfaces = mutableMapOf<String, Any>()
        var navigationClient: WebViewClient? = null

        val playbackBridge: PlayerPlaybackBridge
            get() = interfaces.getValue("CustomTvPlayback") as PlayerPlaybackBridge

        @SuppressLint("JavascriptInterface")
        override fun addJavascriptInterface(obj: Any, name: String) {
            interfaces[name] = obj
            super.addJavascriptInterface(obj, name)
        }

        override fun setWebViewClient(client: WebViewClient) {
            navigationClient = client
            super.setWebViewClient(client)
        }

        override fun stopLoading() {
            actions += "stopLoading"
            super.stopLoading()
        }

        override fun evaluateJavascript(script: String, resultCallback: ValueCallback<String>?) {
            actions += "js:$script"
            resultCallback?.onReceiveValue("null")
        }

        override fun loadUrl(url: String) {
            actions += "loadUrl:$url"
            super.loadUrl(url)
        }
    }
}
