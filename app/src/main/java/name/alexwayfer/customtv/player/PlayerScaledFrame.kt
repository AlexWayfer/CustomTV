package name.alexwayfer.customtv.player

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import name.alexwayfer.customtv.ui.watch.playerPictureScale
import kotlin.math.roundToInt

/**
 * Keeps its player view at [fullWidthPx] (16:9) and scales it at the Android [View] level to fit this frame. Unlike
 * Compose's `placeWithLayer`, an Android View matrix is visible to `View.getGlobalVisibleRect` and
 * `View.transformMatrixToGlobal`, so Chromium's WebView neither resizes nor shifts the video when the PiP window is
 * smaller than the full player.
 */
internal open class PlayerScaledFrame(context: Context) : FrameLayout(context) {
    private val content = FrameLayout(context)

    var fullWidthPx: Int = 0
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }

    init {
        clipChildren = false
        clipToPadding = false
        content.pivotX = 0f
        content.pivotY = 0f
        super.addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun setPlayerView(view: View) {
        content.addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun clearPlayerView(view: View) {
        content.removeView(view)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val boxWidth = MeasureSpec.getSize(widthMeasureSpec)
        val boxHeight = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(boxWidth, boxHeight)
        val fullWidth = fullWidthPx
        if (fullWidth > 0 && boxWidth > 0) {
            val fullHeight = (fullWidth * VIDEO_HEIGHT_RATIO / VIDEO_WIDTH_RATIO).roundToInt()
            content.measure(
                MeasureSpec.makeMeasureSpec(fullWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(fullHeight, MeasureSpec.EXACTLY),
            )
            val scale = playerPictureScale(boxWidth, fullWidth)
            content.scaleX = scale
            content.scaleY = scale
        } else {
            content.measure(
                MeasureSpec.makeMeasureSpec(boxWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(boxHeight, MeasureSpec.EXACTLY),
            )
            content.scaleX = 1f
            content.scaleY = 1f
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        content.layout(0, 0, content.measuredWidth, content.measuredHeight)
    }

    private companion object {
        const val VIDEO_WIDTH_RATIO = 16f
        const val VIDEO_HEIGHT_RATIO = 9f
    }
}
