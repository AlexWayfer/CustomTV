package name.alexwayfer.customtv.ui.watch

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect

/**
 * Expand vertically into the outer margins only; keep the boundary with an adjacent text line so one line's target
 * never overlaps another's. Leave the neighbouring badges and message text outside the target.
 */
internal fun authorTouchBounds(bounds: Rect, extra: Float, line: Int, lineCount: Int): Rect = Rect(
    left = bounds.left,
    top = if (line == 0) bounds.top - extra else bounds.top,
    right = bounds.right,
    bottom = if (line >= lineCount - 1) bounds.bottom + extra else bounds.bottom,
)

/**
 * The bounds of [from] until [to] on [line] of [layout]. When [line] wraps without a space, [to] is the start of the
 * next line, where [TextLayoutResult.getPathForRange] adds a zero-width segment at x = 0 and stretches the bounds
 * across the whole first line.
 */
internal fun lineRangeBounds(layout: TextLayoutResult, line: Int, from: Int, to: Int): Rect = when {
    layout.getLineForOffset(to) == line -> layout.getPathForRange(from, to).getBounds()
    from == to - 1 -> layout.getBoundingBox(from)
    else -> {
        val head = layout.getPathForRange(from, to - 1).getBounds()
        val tail = layout.getBoundingBox(to - 1)
        if (head.isEmpty) {
            tail
        } else {
            Rect(
                left = minOf(head.left, tail.left),
                top = minOf(head.top, tail.top),
                right = maxOf(head.right, tail.right),
                bottom = maxOf(head.bottom, tail.bottom),
            )
        }
    }
}

/**
 * Whether the text a layout was made for ([laidOut]) is [text], so its offsets match the link ranges. Text with
 * links is laid out with the link styles added as span styles, so the whole annotated strings never compare equal.
 */
internal fun layoutTextMatches(laidOut: AnnotatedString, text: AnnotatedString): Boolean =
    laidOut.text == text.text

@Composable
internal fun ChatAuthorTouchTarget(
    layout: TextLayoutResult,
    start: Int,
    end: Int,
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
) {
    if (start >= end || (onClick == null && onLongClick == null)) return
    val density = LocalDensity.current
    val extra = with(density) { 4.dp.toPx() }
    val firstLine = layout.getLineForOffset(start)
    val lastLine = layout.getLineForOffset(end - 1)
    val clickModifier = if (onClick != null) {
        Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.combinedClickable(
            interactionSource = null,
            indication = null,
            onClick = {},
            onLongClick = onLongClick,
        )
    }
    for (line in firstLine..lastLine) {
        val bounds = lineTouchRect(layout, line, start, end, extra) ?: continue
        Box(
            Modifier
                .offset { bounds.topLeft }
                .size(with(density) { bounds.width.toDp() }, with(density) { bounds.height.toDp() })
                .then(clickModifier)
                // The original text link remains the single accessible action.
                .clearAndSetSemantics {},
        )
    }
}

private fun lineTouchRect(layout: TextLayoutResult, line: Int, start: Int, end: Int, extra: Float): IntRect? {
    val from = maxOf(start, layout.getLineStart(line))
    val to = minOf(end, layout.getLineEnd(line, visibleEnd = true))
    if (from >= to) return null
    val lineBounds = lineRangeBounds(layout, line, from, to).takeUnless { it.isEmpty } ?: return null
    return authorTouchBounds(lineBounds, extra, line, layout.lineCount)
        .roundToIntRect()
        .takeIf { it.width > 0 && it.height > 0 }
}
