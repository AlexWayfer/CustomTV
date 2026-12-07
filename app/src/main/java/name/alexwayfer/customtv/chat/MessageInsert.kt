package name.alexwayfer.customtv.chat

/**
 * [text] with [messageText] in place of the selection, kept apart from words around it by spaces, shortened to fit
 * [maxLength] without splitting a UTF-16 surrogate pair, and the cursor right after the inserted text. Null when
 * [messageText] is blank or no character of it fits.
 */
internal fun textWithInsertedMessage(
    text: String,
    selectionStart: Int,
    selectionEnd: Int,
    messageText: String,
    maxLength: Int,
): EmoteInsertion? {
    val pasted = messageText.trim()
    if (pasted.isEmpty()) return null
    val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
    val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
    val before = text.substring(0, start)
    val after = text.substring(end)
    val lead = if (before.isNotEmpty() && !before.endsWith(" ")) " " else ""
    val trail = if (after.isNotEmpty() && !after.startsWith(" ")) " " else ""
    val room = maxLength - before.length - lead.length - trail.length - after.length
    val clipped = clipCodePoints(pasted, room)
    if (clipped.isEmpty()) return null
    val next = before + lead + clipped + trail + after
    val cursor = before.length + lead.length + clipped.length
    return EmoteInsertion(next, cursor)
}

private fun clipCodePoints(text: String, maxChars: Int): String {
    if (maxChars <= 0) return ""
    if (text.length <= maxChars) return text
    val cut = if (text[maxChars - 1].isHighSurrogate() && text[maxChars].isLowSurrogate()) {
        maxChars - 1
    } else {
        maxChars
    }
    return text.substring(0, cut)
}
