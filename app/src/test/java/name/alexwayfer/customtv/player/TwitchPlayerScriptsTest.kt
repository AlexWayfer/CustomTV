package name.alexwayfer.customtv.player

import android.app.Application
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TwitchPlayerScriptsTest {
    @Test
    fun qualityAssetsReceiveTheirControllerBeforeUsingIt() {
        val scripts = TwitchPlayerScripts(RuntimeEnvironment.getApplication().assets) { "page" }
        val qualityScripts = listOf(
            scripts.quality("user"),
            scripts.soundOnly,
            scripts.videoQuality,
            scripts.hideTopOverlay,
            scripts.restartLive,
        )
        for (script in qualityScripts) {
            val controller = script.indexOf("var customTvQualityFlow =")
            assertTrue(controller >= 0)
            assertTrue(controller < script.lastIndexOf("customTvQuality"))
        }
    }

    @Test
    fun hideTopOverlayReceivesItsModulesBeforeUsingThem() {
        val scripts = TwitchPlayerScripts(RuntimeEnvironment.getApplication().assets) { "page" }
        val script = scripts.hideTopOverlay
        val pageState = script.indexOf("var customTvOverlayPageState =")
        val chrome = script.indexOf("var customTvOverlayChrome =")
        val playback = script.indexOf("var customTvOverlayPlayback =")
        assertTrue(pageState >= 0)
        assertTrue(chrome > pageState)
        assertTrue(playback > chrome)
        assertTrue(playback < script.lastIndexOf("customTvOverlayPlayback"))
        assertTrue(chrome < script.lastIndexOf("customTvOverlayChrome"))
        assertTrue(pageState < script.lastIndexOf("customTvOverlayPageState"))
    }

    @Test
    fun stopPagePassesTheCurrentMediaNetworkPageId() {
        var pageId = "page-a"
        val scripts = TwitchPlayerScripts(RuntimeEnvironment.getApplication().assets) { pageId }
        assertTrue(scripts.stopPage.endsWith("('page-a');"))
        pageId = "page-b"
        assertTrue(scripts.stopPage.endsWith("('page-b');"))
    }
}
