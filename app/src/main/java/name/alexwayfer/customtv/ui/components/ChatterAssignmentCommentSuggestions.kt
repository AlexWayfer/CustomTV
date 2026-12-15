package name.alexwayfer.customtv.ui.components

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import java.util.Locale
import name.alexwayfer.customtv.data.ChatterLabelAssignee
import name.alexwayfer.customtv.data.ChatterLabelIcon

private class CommentBucket(
    val variants: MutableMap<String, Int> = mutableMapOf(),
    var count: Int = 0,
    var latestAt: Long = Long.MIN_VALUE,
    var latestText: String = "",
)

/**
 * Unique non-blank comments on [labelId] across [labelsByUserId], sorted from most frequent to least, then most
 * recently assigned, then alphabetically. Case variants are grouped under the most frequent spelling.
 */
internal fun chatterLabelCommentSuggestions(
    labelsByUserId: Map<String, List<ChatterLabelIcon>>,
    labelId: String,
    removed: Boolean = false,
): List<String> = collectCommentSuggestions(
    labelsByUserId.values.asSequence().flatten()
        .filter { it.id == labelId }
        .map { label ->
            if (removed) {
                label.removedComment to (label.removedAtMillis ?: label.assignedAtMillis)
            } else {
                label.comment to label.assignedAtMillis
            }
        },
)

internal fun chatterLabelAssigneeCommentSuggestions(
    assignees: List<ChatterLabelAssignee>,
    removed: Boolean = false,
): List<String> = collectCommentSuggestions(
    assignees.asSequence().map { assignee ->
        if (removed) {
            assignee.removedComment to (assignee.removedAtMillis ?: assignee.assignedAtMillis)
        } else {
            assignee.comment to assignee.assignedAtMillis
        }
    },
)

private fun collectCommentSuggestions(entries: Sequence<Pair<String, Long?>>): List<String> {
    val buckets = mutableMapOf<String, CommentBucket>()
    for ([rawText, timestampMillis] in entries) {
        val text = rawText.trim()
        if (text.isEmpty()) continue
        val bucket = buckets.getOrPut(text.lowercase(Locale.ROOT)) { CommentBucket() }
        bucket.count++
        bucket.variants[text] = (bucket.variants[text] ?: 0) + 1
        val at = timestampMillis ?: Long.MIN_VALUE
        if (at >= bucket.latestAt) {
            bucket.latestAt = at
            bucket.latestText = text
        }
    }
    return buckets.values
        .map { bucket ->
            val bestSpelling = bucket.variants.entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, Int>> { it.value }
                        .thenByDescending { it.key == bucket.latestText }
                        .thenBy { it.key },
                )
                .first()
                .key
            Triple(bestSpelling, bucket.count, bucket.latestAt)
        }
        .sortedWith(
            compareByDescending<Triple<String, Int, Long>> { it.second }
                .thenByDescending { it.third }
                .thenBy { it.first.lowercase(Locale.ROOT) },
        )
        .map { it.first }
}

/** Suggestions matching [query] anywhere case-insensitively, hiding an exact match once typed or picked. */
internal fun filterChatterCommentSuggestions(suggestions: List<String>, query: String): List<String> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return suggestions
    return suggestions.filter { it.contains(trimmed, ignoreCase = true) && !it.equals(trimmed, ignoreCase = true) }
}

internal data class CommentSuggestionsPlacement(val offset: IntOffset, val above: Boolean)

/**
 * Places the suggestions popup below [anchorBounds] when it fits above the keyboard ([imeBottomPx]), otherwise above
 * [anchorBounds] when there is at least as much room above as below.
 */
internal fun commentSuggestionsPopupPlacement(
    anchorBounds: IntRect,
    windowSize: IntSize,
    popupSize: IntSize,
    imeBottomPx: Int,
    marginPx: Int,
): CommentSuggestionsPlacement {
    val x = anchorBounds.left.coerceIn(0, (windowSize.width - popupSize.width).coerceAtLeast(0))
    val visibleBottom = (windowSize.height - imeBottomPx).coerceAtLeast(0)
    val spaceBelow = (visibleBottom - anchorBounds.bottom - marginPx).coerceAtLeast(0)
    val spaceAbove = (anchorBounds.top - marginPx).coerceAtLeast(0)
    val below = spaceBelow >= popupSize.height || spaceBelow > spaceAbove
    val y = if (below) {
        anchorBounds.bottom + marginPx
    } else {
        (anchorBounds.top - popupSize.height - marginPx).coerceAtLeast(marginPx)
    }
    return CommentSuggestionsPlacement(IntOffset(x, y), above = !below)
}
