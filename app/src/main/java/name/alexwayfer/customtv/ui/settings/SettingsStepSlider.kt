package name.alexwayfer.customtv.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import name.alexwayfer.customtv.ui.theme.appColors
import name.alexwayfer.customtv.ui.theme.TwitchPurple

@Composable
internal fun SettingsStepSlider(
    title: String,
    valueText: @Composable (Int) -> String,
    value: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    resolve: (Int) -> Int,
    onChange: (Int) -> Unit,
    onPreview: (Int) -> Unit,
    /** An icon before the title, as a list row has; the slider then starts under the title. */
    icon: Painter? = null,
) {
    val haptics = LocalHapticFeedback.current
    var dragging by remember { mutableStateOf<Float?>(null) }
    var pending by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(value) { pending = null }
    val shown = stepSliderShownValue(dragging, pending, value, resolve)
    val sliderState = remember(steps, valueRange) { SliderState(shown.toFloat(), steps, trackRange = valueRange) }
    SideEffect { sliderState.value = shown.toFloat() }
    val interactionSource = remember { MutableInteractionSource() }
    StepSliderHeader(title = title, valueText = valueText(shown), icon = icon)
    Slider(
        state = sliderState,
        onValueChange = { next ->
            val currentShown = stepSliderShownValue(dragging, pending, value, resolve)
            if (stepSliderTicked(currentShown, next, resolve)) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
            dragging = next
        },
        onValueChangeFinished = {
            val chosen = dragging?.roundToInt()?.let(resolve) ?: return@Slider
            dragging = null
            if (chosen != value) {
                pending = chosen
                onChange(chosen)
            }
            onPreview(chosen)
        },
        interactionSource = interactionSource,
        thumb = {
            SliderDefaults.Thumb(
                interactionSource = interactionSource,
                thumbSize = DpSize(6.dp, 28.dp),
            )
        },
        track = { state ->
            val trackColor = appColors.divider
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(16.dp),
            ) {
                drawStepTrack(state.coercedValueAsFraction, state.steps, trackColor)
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            // The thumb reaches 8dp past each end; with an icon, the track starts under the title.
            .padding(start = if (icon != null) 48.dp else 8.dp, end = 8.dp)
            .semantics { contentDescription = title },
    )
}

@Composable
private fun StepSliderHeader(title: String, valueText: String, icon: Painter?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let {
            Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
        }
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(
            valueText,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** The track on both sides of the thumb, with a gap around it, and a dot for each step away from the thumb. */
private fun DrawScope.drawStepTrack(fraction: Float, steps: Int, trackColor: Color) {
    val y = center.y
    val thumbX = size.width * fraction
    val gap = 8.dp.toPx()
    val stroke = 6.dp.toPx()
    fun drawSegment(from: Float, to: Float, active: Boolean) {
        if (to - from < 1f) return
        drawLine(
            color = if (active) TwitchPurple else trackColor,
            start = Offset(from, y),
            end = Offset(to, y),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
    drawSegment(0f, thumbX - gap, active = true)
    drawSegment(thumbX + gap, size.width, active = false)
    if (steps > 0) {
        val tickCount = steps + 2
        val tickRadius = stroke / 2f
        for (index in 0 until tickCount) {
            val x = size.width * index / (steps + 1)
            if (abs(x - thumbX) < gap) continue
            drawCircle(
                color = if (x < thumbX) trackColor else TwitchPurple,
                radius = tickRadius,
                center = Offset(x, y),
            )
        }
    }
}

/** The drag position while dragging, then the released value until the saved [value] catches up. */
internal fun stepSliderShownValue(dragging: Float?, pending: Int?, value: Int, resolve: (Int) -> Int): Int =
    dragging?.roundToInt()?.let(resolve) ?: pending ?: value

/** Whether a slider move to [nextDragging] crosses onto a different resolved step than [previousShown]. */
internal fun stepSliderTicked(previousShown: Int, nextDragging: Float, resolve: (Int) -> Int): Boolean =
    resolve(nextDragging.roundToInt()) != previousShown
