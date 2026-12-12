package name.alexwayfer.customtv.ui.watch.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import name.alexwayfer.customtv.ui.watch.LocalStreamInfoActionsCenterY
import name.alexwayfer.customtv.ui.watch.LocalStreamInfoActionsEndRoom
import kotlin.math.roundToInt

/**
 * The stream info shows over the top of a full screen video with the player's [controls], and hides for the keyboard
 * or emote picker ([composerOpen]) and while the picture is [zoomed].
 */
internal fun fullscreenInfoShown(
    controls: Boolean,
    fullscreen: Boolean,
    composerOpen: Boolean,
    zoomed: Boolean,
): Boolean {
    val suppressed = composerOpen || zoomed
    return controls && fullscreen && !suppressed
}

/**
 * Vertical offset of a top-right player button of [buttonHeight] so its middle lines up with [actionsCenterY] in
 * full screen ([fullscreenShare] = 1) and sits at the top edge in portrait ([fullscreenShare] = 0).
 */
internal fun fullscreenTopButtonY(
    actionsCenterY: Int,
    buttonHeight: Int,
    fullscreenShare: Float = 1f,
): Int =
    if (buttonHeight <= 0) 0 else ((actionsCenterY - buttonHeight / 2) * fullscreenShare).roundToInt()

/** Horizontal position and width of the full screen top bar across its video column. */
internal data class FullscreenTopBarSpan(val x: Int, val width: Int)

/**
 * Horizontal span of the full screen top bar across [placement]'s video column, inset by [startInsetPx] and
 * [endInsetPx] for an overlaid chat without reaching past where [bounds]'s chat overlaps the shown video.
 */
internal fun fullscreenTopBarSpan(
    placement: FullscreenPlacement,
    maxWidthPx: Int,
    bounds: FullscreenChatBounds? = null,
    startInsetPx: Int = 0,
    endInsetPx: Int = 0,
): FullscreenTopBarSpan {
    val maxWidth = maxWidthPx.coerceAtLeast(0)
    val videoLeft = placement.videoX.coerceIn(0, maxWidth)
    val videoWidth = (placement.videoWidth * placement.videoScale).roundToInt().coerceIn(0, maxWidth - videoLeft)
    val videoRight = videoLeft + videoWidth
    val startCap = if (bounds != null && bounds.chatOnLeft) {
        (placement.chatX + placement.chatWidth - videoLeft).coerceAtLeast(0)
    } else {
        videoWidth
    }
    val endCap = if (bounds != null && !bounds.chatOnLeft) {
        (videoRight - placement.chatX).coerceAtLeast(0)
    } else {
        videoWidth
    }
    val start = startInsetPx.coerceIn(0, minOf(startCap, videoWidth))
    val end = endInsetPx.coerceIn(0, minOf(endCap, videoWidth - start))
    return FullscreenTopBarSpan(x = videoLeft + start, width = videoWidth - start - end)
}

/**
 * Lays the full screen top bar across the video's uncovered horizontal span at the top edge of the full screen
 * area, so it uses any letterbox room above the 16:9 frame instead of crowding the video's middle.
 */
internal fun Modifier.fullscreenTopBar(
    bounds: FullscreenChatBounds?,
    startInset: MeasureScope.() -> Int = { 0 },
    endInset: MeasureScope.() -> Int = { 0 },
    placement: MeasureScope.(Constraints) -> FullscreenPlacement,
): Modifier =
    layout { measurable, constraints ->
        val shown = placement(constraints)
        val maxWidth = constraints.maxWidth.coerceAtLeast(0)
        val maxHeight = constraints.maxHeight.coerceAtLeast(0)
        val span = fullscreenTopBarSpan(
            placement = shown,
            maxWidthPx = maxWidth,
            bounds = bounds,
            startInsetPx = startInset(),
            endInsetPx = endInset(),
        )
        val placeable = measurable.measure(
            Constraints(minWidth = span.width, maxWidth = span.width, minHeight = 0, maxHeight = maxHeight),
        )
        layout(maxWidth, maxHeight) {
            placeable.place(span.x, 0)
        }
    }

/**
 * Lays the full screen [info] overlay across the top and lines the top-right [chatButton] and [sleepButton] up
 * vertically with the stream info's action row, while letting [sleepButton] glide back to the top corner as
 * [fullscreenActive] turns off.
 */
@Composable
internal fun PlayerFullscreenTopBar(
    infoVisible: Boolean,
    fullscreenActive: Boolean,
    info: @Composable () -> Unit,
    chatButton: @Composable () -> Unit,
    sleepButton: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    onInfoHeightPx: (Int) -> Unit = {},
) {
    val defaultCenterPx = with(LocalDensity.current) { DefaultActionsCenterY.roundToPx() }
    val centerMemory = remember { ActionsCenterMemory(defaultCenterPx) }
    val reportCenterY = remember(centerMemory) {
        { px: Int -> if (centerMemory.px != px) centerMemory.px = px }
    }
    val sleepFullscreenShare by animateFloatAsState(
        targetValue = if (fullscreenActive) 1f else 0f,
        label = "sleep timer button fullscreen share",
    )
    Layout(
        content = {
            Box {
                CompositionLocalProvider(
                    LocalStreamInfoActionsCenterY provides reportCenterY,
                    LocalStreamInfoActionsEndRoom provides FullscreenTopButtonsRoom,
                ) {
                    PlayerFullscreenInfo(
                        visible = infoVisible,
                        onContentHeightPx = onInfoHeightPx,
                        content = info,
                    )
                }
            }
            Box { chatButton() }
            Box { sleepButton() }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val infoPlaceable = measurables[0].measure(loose)
        val chatPlaceable = measurables[1].measure(loose)
        val sleepPlaceable = measurables[2].measure(loose)
        val width = constraints.constrainWidth(
            maxOf(infoPlaceable.width, chatPlaceable.width, sleepPlaceable.width),
        )
        val height = constraints.constrainHeight(
            maxOf(infoPlaceable.height, chatPlaceable.height, sleepPlaceable.height),
        )
        layout(width, height) {
            val centerY = centerMemory.px
            val chatY = fullscreenTopButtonY(centerY, chatPlaceable.height)
            val sleepY = fullscreenTopButtonY(centerY, sleepPlaceable.height, sleepFullscreenShare)
            infoPlaceable.placeRelative(0, 0)
            chatPlaceable.placeRelative(width - chatPlaceable.width, chatY)
            sleepPlaceable.placeRelative(width - sleepPlaceable.width, sleepY)
        }
    }
}

private class ActionsCenterMemory(initialPx: Int) {
    var px by mutableIntStateOf(initialPx)
}

/**
 * The stream info over the top of a full screen player, with its controls. A dark gradient keeps the text readable
 * on any frame and fades into the video below it.
 */
@Composable
private fun PlayerFullscreenInfo(
    visible: Boolean,
    onContentHeightPx: (Int) -> Unit,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.fillMaxWidth(),
        enter = HeaderFadeIn,
        exit = HeaderFadeOut,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(FullscreenInfoScrim)
                .padding(bottom = FullscreenInfoScrimFade),
        ) {
            Box(
                modifier = Modifier.onSizeChanged { size ->
                    if (size.height > 0) onContentHeightPx(size.height)
                },
            ) {
                content()
            }
        }
    }
}

private val DefaultActionsCenterY = 21.dp
private val FullscreenTopButtonsRoom = 88.dp
private val FullscreenInfoScrimFade = 24.dp
private const val SCRIM_TOP_ALPHA = 0.8f
private const val SCRIM_MID_STOP = 0.7f
private const val SCRIM_MID_ALPHA = 0.65f

// Dark behind the whole text, down to its grey last line, and fading out only in the room under it.
private val FullscreenInfoScrim = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = SCRIM_TOP_ALPHA),
    SCRIM_MID_STOP to Color.Black.copy(alpha = SCRIM_MID_ALPHA),
    1f to Color.Transparent,
)
