package name.alexwayfer.customtv.ui.watch.composer

import name.alexwayfer.customtv.chat.NickCompletionEdit

/** The chat commands the message field handles itself, without sending them. */
internal enum class ChatCommand(val word: String, val announcementColor: String? = null) {
    User("/user"),
    Moderators("/mods"),

    /** Opens the prediction in the channel points sheet, for the streamer and the channel's moderators. */
    Prediction("/prediction"),

    /** Opens a setup sheet to create a poll, for the streamer and the channel's moderators. */
    Poll("/poll"),

    /** Gives a shoutout to a channel, for the streamer and the channel's moderators. */
    Shoutout("/shoutout"),

    Announce("/announce", "primary"),
    AnnounceBlue("/announceblue", "blue"),
    AnnounceGreen("/announcegreen", "green"),
    AnnounceOrange("/announceorange", "orange"),
    AnnouncePurple("/announcepurple", "purple"),

    // The chat modes, for the streamer and the channel's moderators.
    Slow("/slow"),
    SlowOff("/slowoff"),
    Followers("/followers"),
    FollowersOff("/followersoff"),
    Subscribers("/subscribers"),
    SubscribersOff("/subscribersoff"),
    EmoteOnly("/emoteonly"),
    EmoteOnlyOff("/emoteonlyoff"),
    UniqueChat("/uniquechat"),
    UniqueChatOff("/uniquechatoff"),
}

/** The commands that change the chat's modes. */
internal val CHAT_MODE_COMMANDS = ChatCommand.entries.filter { it.announcementColor == null } -
    setOf(ChatCommand.User, ChatCommand.Moderators, ChatCommand.Prediction, ChatCommand.Poll, ChatCommand.Shoutout)

/**
 * The commands this user has: `/prediction` and `/poll` when they can open, and moderation commands when [chatModes]
 * is available.
 */
internal fun availableChatCommands(
    predictionOpenable: Boolean,
    pollOpenable: Boolean = false,
    chatModes: Boolean,
): List<ChatCommand> =
    ChatCommand.entries.filter {
        when (it) {
            ChatCommand.User, ChatCommand.Moderators -> true
            ChatCommand.Prediction -> predictionOpenable
            ChatCommand.Poll -> pollOpenable
            else -> chatModes
        }
    }

/** `/prediction` alone in [text], in any case and with any spaces around it. */
internal fun isPredictionCommand(text: String): Boolean =
    text.trim().equals(ChatCommand.Prediction.word, ignoreCase = true)

/** `/poll` alone in [text], in any case and with any spaces around it. */
internal fun isPollCommand(text: String): Boolean =
    text.trim().equals(ChatCommand.Poll.word, ignoreCase = true)

/** The command word typed at the start of the field, up to [end], while the cursor is in it. */
internal data class ChatCommandQuery(val end: Int, val text: String)

internal fun chatCommandQueryAtCursor(text: String, cursor: Int): ChatCommandQuery? {
    if (cursor !in 1..text.length || text[0] != '/') return null
    if ((0 until cursor).any { text[it].isWhitespace() }) return null
    var end = cursor
    while (end < text.length && !text[end].isWhitespace()) end++
    return ChatCommandQuery(end = end, text = text.substring(0, end))
}

internal fun matchingChatCommands(query: String, commands: List<ChatCommand>): List<ChatCommand> =
    commands.filter { it.word.startsWith(query, ignoreCase = true) }

/** [text] with its command word replaced by [command] and a space, with the cursor after that space. */
internal fun textWithCompletedCommand(
    text: String,
    cursor: Int,
    command: ChatCommand,
    maxLength: Int,
): NickCompletionEdit? {
    val query = chatCommandQueryAtCursor(text, cursor) ?: return null
    val rest = text.substring(query.end)
    val next = command.word + (if (rest.startsWith(' ')) rest else " $rest")
    if (next.length > maxLength) return null
    return NickCompletionEdit(text = next, cursor = command.word.length + 1)
}
