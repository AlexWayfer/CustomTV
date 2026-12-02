package name.alexwayfer.customtv.player

import android.app.Application
import android.content.Context
import android.graphics.Rect
import android.view.View
import android.widget.FrameLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PlayerScaledFrameTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun `keeps player view at full 16 to 9 size inside a smaller PiP window while mapping global visible rect`() {
        val pipWindow = FrameLayout(context)
        val scaledFrame = PlayerScaledFrame(context).apply { fullWidthPx = 1080 }
        val playerView = View(context)
        var sizeChanges = 0
        playerView.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob ->
            if (r - l != or - ol || b - t != ob - ot) sizeChanges++
        }
        scaledFrame.setPlayerView(playerView)
        pipWindow.addView(
            scaledFrame,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        // Portrait full player before PiP: 1080x608.
        scaledFrame.fullWidthPx = 0
        pipWindow.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(608, View.MeasureSpec.EXACTLY),
        )
        pipWindow.layout(0, 0, 1080, 608)
        assertEquals(1080, playerView.width)
        assertEquals(608, playerView.height)
        assertEquals(1, sizeChanges)

        // Enter PiP (593x334 window): playerView stays 1080x608 without resizing, scaled to fit 593x334.
        scaledFrame.fullWidthPx = 1080
        pipWindow.measure(
            View.MeasureSpec.makeMeasureSpec(593, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(334, View.MeasureSpec.EXACTLY),
        )
        pipWindow.layout(0, 0, 593, 334)
        assertEquals(593, scaledFrame.width)
        assertEquals(334, scaledFrame.height)
        assertEquals(1080, playerView.width)
        assertEquals(608, playerView.height)
        assertEquals(1, sizeChanges)

        val visible = Rect()
        assertTrue(playerView.getGlobalVisibleRect(visible))
        assertEquals(Rect(0, 0, 593, 334), visible)

        // Expand back to portrait full player (1080x608): still zero extra size changes.
        scaledFrame.fullWidthPx = 0
        pipWindow.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(608, View.MeasureSpec.EXACTLY),
        )
        pipWindow.layout(0, 0, 1080, 608)
        assertEquals(1080, playerView.width)
        assertEquals(608, playerView.height)
        assertEquals(1, sizeChanges)
    }
}
