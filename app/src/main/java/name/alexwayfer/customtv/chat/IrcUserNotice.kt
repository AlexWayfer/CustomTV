package name.alexwayfer.customtv.chat

import androidx.compose.ui.graphics.Color

internal object IrcUserNotice {
    fun eventKind(messageId: String): ChatEventKind = when (messageId) {
        "announcement" -> ChatEventKind.Announcement
        "sub",
        "resub",
        "subgift",
        "anonsubgift",
        "submysterygift",
        "anonsubmysterygift",
        "giftpaidupgrade",
        "rewardgift",
        "anongiftpaidupgrade",
        "primepaidupgrade",
        "extendsub",
        "standardpayforward",
        "communitypayforward",
        -> ChatEventKind.Subscription
        "raid", "unraid" -> ChatEventKind.Raid
        else -> ChatEventKind.System
    }

    /**
     * The kind of a notice shared from another channel, by its `msg-id` there. Only a subscription or an announcement
     * keeps its kind; a raid or anything else is a plain line, so it does not act as this channel's own.
     */
    fun sharedEventKind(sourceMessageId: String): ChatEventKind = when (val kind = eventKind(sourceMessageId)) {
        ChatEventKind.Subscription, ChatEventKind.Announcement -> kind
        else -> ChatEventKind.System
    }

    fun watchStreak(tags: Map<String, String>): ChatWatchStreak? {
        if (tags["msg-id"] != "viewermilestone") return null
        if (tags["msg-param-category"] != "watch-streak") return null
        val consecutiveStreams = tags["msg-param-value"]?.toIntOrNull()?.takeIf { it > 0 }
            ?: return null
        val points = (tags["msg-param-copoReward"] ?: tags["msg-param-coporeward"])
            ?.toIntOrNull()
            ?.takeIf { it > 0 }
        return ChatWatchStreak(consecutiveStreams = consecutiveStreams, points = points)
    }

    fun raid(tags: Map<String, String>): ChatRaid? = when (tags["msg-id"]) {
        "unraid" -> ChatRaid(
            viewerCount = 0,
            fromDisplayName = tags["display-name"].orEmpty(),
            canceled = true,
        )
        "raid" -> {
            val count = tags["msg-param-viewerCount"]?.toIntOrNull()
                ?: tags["msg-param-viewercount"]?.toIntOrNull()
                ?: 0
            val name = tags["msg-param-displayName"]?.takeIf { it.isNotBlank() }
                ?: tags["msg-param-displayname"]?.takeIf { it.isNotBlank() }
                ?: tags["display-name"]?.takeIf { it.isNotBlank() }
                ?: tags["msg-param-login"]?.takeIf { it.isNotBlank() }
                ?: return null
            ChatRaid(viewerCount = count, fromDisplayName = name)
        }
        else -> null
    }

    fun communityGift(tags: Map<String, String>): ChatCommunityGift? {
        val messageId = tags["msg-id"]
        if (messageId != "submysterygift" && messageId != "anonsubmysterygift") return null
        val count = tags["msg-param-mass-gift-count"]?.toIntOrNull()?.takeIf { it > 0 }
            ?: return null
        val anonymous = messageId == "anonsubmysterygift" || tags["login"] == "ananonymousgifter"
        val displayName = if (anonymous) {
            null
        } else {
            tags["display-name"]?.takeIf { it.isNotBlank() }
                ?: tags["login"]?.takeIf { it.isNotBlank() }
        }
        val tier = when (tags["msg-param-sub-plan"]) {
            "1000" -> 1
            "2000" -> 2
            "3000" -> 3
            else -> null
        }
        return ChatCommunityGift(
            count = count,
            tier = tier,
            gifterDisplayName = displayName,
            cumulativeCount = tags["msg-param-sender-count"]?.toIntOrNull()?.takeIf { it > 0 },
            anonymous = anonymous,
        )
    }

    fun watchStreakSystemText(displayName: String, consecutiveStreams: Int): String {
        val unit = if (consecutiveStreams == 1) "stream" else "streams"
        return "$displayName watched $consecutiveStreams consecutive $unit"
    }

    fun announcementColor(raw: String?): Color = when (raw?.uppercase()) {
        "BLUE" -> AnnouncementBlue
        "GREEN" -> AnnouncementGreen
        "ORANGE" -> AnnouncementOrange
        "PURPLE" -> AnnouncementPurple
        else -> AnnouncementGray
    }

    /**
     * The user whose subscription to this channel a `USERNOTICE` announces: the author of their own notice, or the
     * recipient of a gift. A notice shared from another channel's chat (`source-room-id`) announces a subscription
     * there, not here.
     */
    fun subscribedUserId(tags: Map<String, String>): String? {
        val sourceRoom = tags["source-room-id"]?.takeIf { it.isNotBlank() }
        if (sourceRoom != null && sourceRoom != tags["room-id"]) return null
        val rawMsgId = tags["msg-id"].orEmpty()
        val msgId = if (rawMsgId == "sharedchatnotice") tags["source-msg-id"].orEmpty() else rawMsgId
        val rawUserId = when (msgId) {
            in OWN_SUB_MSG_IDS -> tags["user-id"]
            in GIFT_SUB_MSG_IDS -> tags["msg-param-recipient-id"]
            else -> null
        }
        return rawUserId?.trim()?.takeIf { it.isNotEmpty() }
    }
}

private val OWN_SUB_MSG_IDS = setOf(
    "sub",
    "resub",
    "giftpaidupgrade",
    "anongiftpaidupgrade",
    "primepaidupgrade",
    "extendsub",
)
private val GIFT_SUB_MSG_IDS = setOf("subgift", "anonsubgift")

private val AnnouncementBlue = Color(0xFF00D6D6)
private val AnnouncementGreen = Color(0xFF00DB84)
private val AnnouncementOrange = Color(0xFFFFB31A)
private val AnnouncementPurple = Color(0xFFBF94FF)
private val AnnouncementGray = Color(0xFFADADB8)
