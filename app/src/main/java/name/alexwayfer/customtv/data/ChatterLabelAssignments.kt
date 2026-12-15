package name.alexwayfer.customtv.data

import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/**
 * The extension's `assignments.json` after the [chatter]'s labels were set to [checkedLabelIds] on the card.
 * Only the chatter's assignments of [shownLabelIds] change: an unchecked one is removed, a newly checked one is
 * appended with `now` as its time and `channel` when known, and one that stays checked keeps its time and original
 * channel (while updating its login or filling in its ID on that same channel). Every other entry stays as it was.
 */
internal fun updateChatterAssignments(
    assignments: JSONArray,
    chatter: LabeledChatter,
    shownLabelIds: Set<String>,
    checkedLabelIds: Set<String>,
    context: ChatterAssignmentContext,
): JSONArray {
    val (now, channel) = context
    val result = JSONArray()
    val kept = mutableSetOf<String>()
    for (index in 0 until assignments.length()) {
        val entry = assignments.opt(index)
        val assignment = entry as? JSONObject
        var updatedEntry: Any? = entry
        if (assignment != null && assignment.optString("userId") == chatter.userId) {
            val labelId = assignment.optString("labelId")
            // A duplicate of a kept assignment goes too.
            if (labelId in shownLabelIds && (labelId !in checkedLabelIds || !kept.add(labelId))) continue
            if (labelId in shownLabelIds && channel != null) {
                val existingChannel = parseChatterAssignmentChannel(assignment.optJSONObject("channel"))
                val mergedChannel = mergeAssignmentChannel(existingChannel, channel)
                if (mergedChannel != null && mergedChannel != existingChannel) {
                    updatedEntry = JSONObject(assignment.toString()).put("channel", mergedChannel.toJson())
                }
            }
        }
        result.put(updatedEntry)
    }
    val assignedAt = now.truncatedTo(ChronoUnit.MILLIS).toString()
    for (labelId in checkedLabelIds.intersect(shownLabelIds) - kept) {
        val added = JSONObject()
            .put("userId", chatter.userId)
            .put("username", chatter.displayName)
            .put("login", chatter.login)
            .put("labelId", labelId)
            .put("assignedAt", assignedAt)
            .put("comment", "")
        channel?.let { added.put("channel", it.toJson()) }
        result.put(added)
    }
    return result
}

/** Every chatter the assignments name, by user ID, each once. */
internal fun chatterAssignmentUserIds(assignments: JSONArray): List<String> =
    assignments.objects().map { it.optString("userId") }.filter { it.isNotBlank() }.distinct()

/**
 * The extension's `assignments.json` with every entry of a chatter in [users] given the name and login the chatter
 * has now, as the extension brings a chatter's entries up to date when their card opens. Every other field and entry
 * stays as it was. Null when no entry needed a change, so nothing is written.
 */
internal fun syncChatterAssignmentUsers(assignments: JSONArray, users: Map<String, LabeledChatter>): JSONArray? {
    var changed = false
    val result = JSONArray()
    for (index in 0 until assignments.length()) {
        val entry = assignments.opt(index)
        val assignment = entry as? JSONObject
        val user = assignment?.let { users[it.optString("userId")] }
        if (assignment != null && user != null && !assignment.names(user)) {
            result.put(JSONObject(assignment.toString()).put("username", user.displayName).put("login", user.login))
            changed = true
        } else {
            result.put(entry)
        }
    }
    return result.takeIf { changed }
}

/** Whether the entry already has the [user]'s name and login. */
private fun JSONObject.names(user: LabeledChatter): Boolean =
    optString("username") == user.displayName && optString("login") == user.login

/** Indents the JSON with tabs, as the extension writes its Gist files. */
internal fun formatChatterLabelsJson(array: JSONArray): String =
    array.toString(1).replace(LEADING_SPACES) { "\t".repeat(it.value.length) }

private val LEADING_SPACES = Regex("(?m)^ +")

/** The chatter an assignment names: by ID, with the login and the name the extension shows. */
internal data class LabeledChatter(val userId: String, val login: String, val displayName: String)

/** Time and channel recorded when an assignment is created or updated. */
internal data class ChatterAssignmentContext(
    val now: Instant,
    val channel: ChatterAssignmentChannel? = null,
)

/** Editable details of an assigned label on a chatter card or in settings. */
internal data class ChatterAssignmentEdit(
    val comment: String = "",
    val faded: Boolean = false,
    val removed: Boolean = false,
    val removedComment: String = "",
)

/** The Twitch channel where a label was assigned, matching the extension's optional `channel` object. */
data class ChatterAssignmentChannel(val id: String? = null, val login: String? = null) {
    val shownName: String?
        get() = login?.takeIf { it.isNotBlank() } ?: id?.takeIf { it.isNotBlank() }
}

internal fun parseChatterLabelAssignmentInfo(assignment: JSONObject): ChatterLabelAssignmentInfo {
    val rawRemovedAt = assignment.text("removedAt")?.trim()?.takeIf { it.isNotEmpty() }
    return ChatterLabelAssignmentInfo(
        assignedAtMillis = instantMillisOrNull(assignment.optString("assignedAt")),
        comment = chatterAssignmentComment(assignment),
        channel = parseChatterAssignmentChannel(assignment.optJSONObject("channel")),
        faded = assignment.optBoolean("faded", false),
        removal = rawRemovedAt?.let { removedAt ->
            ChatterLabelRemovalInfo(
                removedAtMillis = instantMillisOrNull(removedAt),
                comment = singleLineChatterComment(assignment.text("removedComment").orEmpty()),
                channel = parseChatterAssignmentChannel(assignment.optJSONObject("removedChannel")),
            )
        },
    )
}

internal fun parseChatterAssignmentChannel(json: JSONObject?): ChatterAssignmentChannel? {
    if (json == null) return null
    val id = json.text("id")?.trim()?.takeIf { it.isNotEmpty() }
    val login = json.text("login")?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
    return if (id != null || login != null) ChatterAssignmentChannel(id, login) else null
}

internal fun ChatterCheckChannel.toAssignmentChannel(): ChatterAssignmentChannel? {
    val normalizedId = id?.trim()?.takeIf { it.isNotEmpty() }
    val normalizedLogin = login.trim().lowercase(Locale.ROOT).takeIf { it.isNotEmpty() }
    return if (normalizedId != null || normalizedLogin != null) {
        ChatterAssignmentChannel(normalizedId, normalizedLogin)
    } else {
        null
    }
}

internal fun mergeAssignmentChannel(
    existing: ChatterAssignmentChannel?,
    current: ChatterAssignmentChannel,
): ChatterAssignmentChannel? {
    if (existing == null) return null
    val sameChannel = when {
        existing.id != null && current.id != null -> existing.id == current.id
        existing.login != null && current.login != null -> existing.login == current.login
        else -> false
    }
    return if (sameChannel) {
        ChatterAssignmentChannel(existing.id ?: current.id, current.login ?: existing.login)
    } else {
        existing
    }
}

internal fun ChatterAssignmentChannel.toJson(): JSONObject = JSONObject().apply {
    id?.let { put("id", it) }
    login?.let { put("login", it) }
}
