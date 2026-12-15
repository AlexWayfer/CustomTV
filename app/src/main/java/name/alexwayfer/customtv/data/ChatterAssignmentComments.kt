package name.alexwayfer.customtv.data

import java.time.temporal.ChronoUnit
import org.json.JSONArray
import org.json.JSONObject

/** A missing or null comment is empty; the extension replaces each line break with one space. */
internal fun chatterAssignmentComment(assignment: JSONObject): String =
    singleLineChatterComment(assignment.text("comment").orEmpty())

internal fun singleLineChatterComment(comment: String): String = comment.replace(COMMENT_LINE_BREAK, " ")

/**
 * Changes only the supplied comments of this user's existing assignments, keeping their times and unknown fields.
 * An assignment deleted since the editor opened stays deleted. The input is never mutated.
 */
internal fun updateChatterAssignmentComments(
    assignments: JSONArray,
    userId: String,
    comments: Map<String, String>,
): JSONArray = JSONArray().apply {
    for (index in 0 until assignments.length()) {
        val entry = assignments.opt(index)
        val assignment = entry as? JSONObject
        val comment = assignment?.let { comments[it.optString("labelId")] }
        put(
            if (assignment != null && assignment.optString("userId") == userId && comment != null) {
                JSONObject(assignment.toString()).put("comment", singleLineChatterComment(comment))
            } else {
                entry
            },
        )
    }
}

/**
 * Applies [edits] (`comment`, `faded`, `removed`, `removedComment`) to this user's existing assignments, preserving
 * original assignment metadata and unknown fields while recording or clearing removal metadata.
 */
internal fun updateChatterAssignmentEdits(
    assignments: JSONArray,
    userId: String,
    edits: Map<String, ChatterAssignmentEdit>,
    context: ChatterAssignmentContext,
): JSONArray = JSONArray().apply {
    for (index in 0 until assignments.length()) {
        val entry = assignments.opt(index)
        val assignment = entry as? JSONObject
        val edit = assignment?.let { edits[it.optString("labelId")] }
        put(
            if (assignment != null && assignment.optString("userId") == userId && edit != null) {
                applyChatterAssignmentEdit(assignment, edit, context)
            } else {
                entry
            },
        )
    }
}

internal fun applyChatterAssignmentEdit(
    assignment: JSONObject,
    edit: ChatterAssignmentEdit,
    context: ChatterAssignmentContext,
): JSONObject {
    val updated = JSONObject(assignment.toString())
        .put("comment", singleLineChatterComment(edit.comment))
    if (context.channel != null) {
        val existingChannel = parseChatterAssignmentChannel(assignment.optJSONObject("channel"))
        val mergedChannel = mergeAssignmentChannel(existingChannel, context.channel)
        if (mergedChannel != null && mergedChannel != existingChannel) {
            updated.put("channel", mergedChannel.toJson())
        }
    }
    if (edit.faded) updated.put("faded", true) else updated.remove("faded")
    if (edit.removed) {
        applyRemovalMetadata(updated, assignment, edit.removedComment, context)
    } else {
        clearRemovalMetadata(updated)
    }
    return updated
}

private fun applyRemovalMetadata(
    target: JSONObject,
    original: JSONObject,
    removedComment: String,
    context: ChatterAssignmentContext,
) {
    val existingRemovedAt = original.text("removedAt")?.trim()?.takeIf { it.isNotEmpty() }
    val nowIso = context.now.truncatedTo(ChronoUnit.MILLIS).toString()
    target.put("removedAt", existingRemovedAt ?: nowIso)
    val reason = singleLineChatterComment(removedComment)
    if (reason.isNotEmpty()) target.put("removedComment", reason) else target.remove("removedComment")
    val existingChannel = parseChatterAssignmentChannel(original.optJSONObject("removedChannel"))
    val nextChannel = if (existingRemovedAt != null) {
        context.channel?.let { mergeAssignmentChannel(existingChannel, it) } ?: existingChannel
    } else {
        context.channel
    }
    if (nextChannel != null) target.put("removedChannel", nextChannel.toJson()) else target.remove("removedChannel")
}

private fun clearRemovalMetadata(target: JSONObject) {
    target.remove("removedAt")
    target.remove("removedComment")
    target.remove("removedChannel")
}

private val COMMENT_LINE_BREAK = Regex("""\r\n|[\r\n]""")
