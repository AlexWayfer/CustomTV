package name.alexwayfer.customtv.ui

import android.app.Application
import android.graphics.Insets
import android.view.View
import android.view.WindowInsets as AndroidWindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// The plain application: the app's own starts its stores and workers, which a layout does not need.
@Config(application = Application::class)
class AppSectionNavigationPaddingRenderTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Test
    fun `showing the bottom bar while the keyboard closes does not jump content using imePadding`() {
        var bottomBarShown by mutableStateOf(false)
        lateinit var rootView: View
        compose.setContent {
            rootView = LocalView.current.rootView
            Box(
                Modifier
                    .fillMaxSize()
                    .appSectionNavigationPadding(
                        railWidth = 0.dp,
                        bottomBarHeight = if (bottomBarShown) BOTTOM_BAR_HEIGHT else 0.dp,
                    ),
            ) {
                Box(Modifier.fillMaxSize().imePadding()) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(COMPOSER_HEIGHT)
                            .testTag(COMPOSER),
                    )
                }
            }
        }

        val rootHeight = compose.onNodeWithTag(COMPOSER).getUnclippedBoundsInRoot().bottom + 0.dp
        dispatchInsets(rootView, ime = KEYBOARD_HEIGHT, navBar = NAV_BAR_INSET)
        val openBottom = compose.onNodeWithTag(COMPOSER).getUnclippedBoundsInRoot().bottom
        assertEquals(rootHeight - KEYBOARD_HEIGHT, openBottom)

        // When the keyboard starts closing, imeTargetBottomPx reaches 0 and the bottom bar reappears immediately
        // while the keyboard inset is still animating down from KEYBOARD_HEIGHT.
        bottomBarShown = true
        val closingBottom = compose.onNodeWithTag(COMPOSER).getUnclippedBoundsInRoot().bottom
        assertEquals(openBottom, closingBottom)

        dispatchInsets(rootView, ime = 0.dp, navBar = NAV_BAR_INSET)
        val closedBottom = compose.onNodeWithTag(COMPOSER).getUnclippedBoundsInRoot().bottom
        assertEquals(rootHeight - BOTTOM_BAR_HEIGHT, closedBottom)
    }

    private fun dispatchInsets(rootView: View, ime: Dp, navBar: Dp) {
        compose.runOnIdle {
            val density = rootView.resources.displayMetrics.density
            val imePx = (ime.value * density).roundToInt()
            val navPx = (navBar.value * density).roundToInt()
            val imeType = AndroidWindowInsets.Type.ime()
            val navType = AndroidWindowInsets.Type.navigationBars()
            rootView.dispatchApplyWindowInsets(
                AndroidWindowInsets.Builder()
                    .setInsets(imeType, Insets.of(0, 0, 0, imePx))
                    .setVisible(imeType, imePx > 0)
                    .setInsets(navType, Insets.of(0, 0, 0, navPx))
                    .setVisible(navType, navPx > 0)
                    .build(),
            )
        }
    }

    private companion object {
        const val COMPOSER = "composer"
        val COMPOSER_HEIGHT = 48.dp
        val BOTTOM_BAR_HEIGHT = 104.dp
        val NAV_BAR_INSET = 24.dp
        val KEYBOARD_HEIGHT = 300.dp
    }
}
