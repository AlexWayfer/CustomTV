package name.alexwayfer.customtv.ui.watch.composer

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.IntSize
import name.alexwayfer.customtv.ui.ComposeHost
import name.alexwayfer.customtv.ui.watch.OneShotRequest
import name.alexwayfer.customtv.ui.watch.askForFieldAfterWindowFocus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// The plain application: the app's own starts its stores and workers, which a focus check does not need.
@Config(application = Application::class)
class ChatFieldWindowFocusTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Test
    fun `field focus waits until the window regains focus after a sheet closes`() {
        val windowInfo = FakeWindowInfo(focused = false)
        var request by mutableStateOf<OneShotRequest<Unit>?>(null)
        var asked = 0

        compose.setContent {
            CompositionLocalProvider(LocalWindowInfo provides windowInfo) {
                val activeWindowInfo = LocalWindowInfo.current
                LaunchedEffect(request) {
                    request?.take() ?: return@LaunchedEffect
                    askForFieldAfterWindowFocus(activeWindowInfo) { asked++ }
                }
            }
        }

        request = OneShotRequest(Unit)
        compose.waitForIdle()
        assertEquals(0, asked)

        windowInfo.isWindowFocused = true
        compose.waitForIdle()
        assertEquals(1, asked)
    }

    @Test
    fun `field focus runs immediately when the window already has focus`() {
        val windowInfo = FakeWindowInfo(focused = true)
        var request by mutableStateOf<OneShotRequest<Unit>?>(null)
        var asked = 0

        compose.setContent {
            CompositionLocalProvider(LocalWindowInfo provides windowInfo) {
                val activeWindowInfo = LocalWindowInfo.current
                LaunchedEffect(request) {
                    request?.take() ?: return@LaunchedEffect
                    askForFieldAfterWindowFocus(activeWindowInfo) { asked++ }
                }
            }
        }

        request = OneShotRequest(Unit)
        compose.waitForIdle()
        assertEquals(1, asked)
    }
}

private class FakeWindowInfo(focused: Boolean) : WindowInfo {
    override var isWindowFocused by mutableStateOf(focused)
    override val containerSize: IntSize = IntSize(1080, 1920)
}
