package name.alexwayfer.customtv.data

data class AppSettings(
    val sevenTvEmotes: Boolean = true,
    val ffzEmotes: Boolean = true,
    val bttvEmotes: Boolean = true,
    val sevenTvBadges: Boolean = true,
    /** 7TV's gradients and pictures over chatters' names. */
    val sevenTvPaints: Boolean = true,
    /** FFZ's chatter badges, and the channel's custom moderator and VIP badges from FFZ. */
    val ffzBadges: Boolean = true,
    val bttvBadges: Boolean = true,
    /** CustomTV's own badges of other users: gold for Premium buyers, white for the free edition's users. */
    val customTvBadges: Boolean = true,
    /** The user's own CustomTV badge, which the app registers for the logged-in Twitch account. */
    val ownCustomTvBadge: Boolean = true,
    val meMessageItalic: Boolean = true,
    val highlightFirstMessages: Boolean = false,
    val markRaiders: Boolean = true,
    /** Premium: Delete, Warn, Timeout, and Ban at the end of a message's long-press menu, for a moderator. */
    val messageMenuModeration: Boolean = true,
    /**
     * Premium: in a channel the user moderates, a swipe toward the end of a message picks Delete, Warn, Timeout, or
     * Ban by how far it goes, instead of copying the message.
     */
    val swipeModeration: Boolean = true,
    /** Premium: a badge with the place of each of the channel's top chatters, as StreamElements counts them. */
    val topChatterBadges: Boolean = true,
    /**
     * The places shown before a chatter's name, with the last place showing the hidden count when there are more;
     * [BADGE_LIMIT_ALL] shows them all.
     */
    val badgeLimit: Int = DEFAULT_BADGE_LIMIT,
    /** Which icons before a name stay when not all of them fit, the most important first. */
    val badgeOrder: List<BadgeCategory> = BadgeCategory.entries,
    val highlightMentions: Boolean = true,
    val mentionVibration: Boolean = true,
    val mentionVibrationMs: Int = 400,
    val mentionVibrationPercent: Int = 80,
    val mentionSound: Boolean = false,
    val mentionSoundUri: String = "",
    val keywordPhrases: List<KeywordPhrase> = emptyList(),
    val temporarilyPinHighlightedMessages: Boolean = false,
    val highlightPinSeconds: Int = 15,
    val loadRecentChatOnOpen: Boolean = true,
    val emoteCompletionWithoutColon: Boolean = false,
    val keepKeyboardAfterSend: Boolean = false,
    val scrollToLatestAfterSend: Boolean = true,
    /** A button in the message field that brings back the user's own messages in the chat, and Up and Down keys. */
    val sentMessageHistory: Boolean = true,
    val chatImageRetention: ChatImageRetention = ChatImageRetention.ThreeDays,
    /** Premium: chatters' messages with one of these phrases do not show in chat. */
    val hiddenPhrases: List<KeywordPhrase> = emptyList(),
    /** Whether [hiddenPhrases] also hide messages in the channels the user moderates. */
    val hidePhrasesWhenModerator: Boolean = false,
    /** Premium: marks messages a chatter repeats in chat with `×2`, `×3`, and so on at the end. */
    val markRepeatedMessages: Boolean = false,
    /** Whether [markRepeatedMessages] marks messages only in the channels the user moderates. */
    val repeatedMessagesOnlyWhenModerator: Boolean = true,
    /** Whether [markRepeatedMessages] skips messages from moderators and the broadcaster. */
    val repeatedMessagesIgnoreModerators: Boolean = true,
    val repeatedMessagesThreshold: Int = 3,
    val repeatedMessagesSimilarity: Int = 80,
    val repeatedMessagesWindowSeconds: Int = 30,
    /** The player's sound fades in as it starts or plays, and out as it pauses or closes. */
    val smoothSound: Boolean = true,
    val blankScreenOnProximity: Boolean = false,
    val blankScreenOnProximityInLandscape: Boolean = false,
    val streamStartNotifications: Boolean = true,
    val streamChangeNotifications: Boolean = false,
    val watchStreakNotifications: Boolean = true,
    /** A red glow along the bottom of an expanded player while a whisper is unread. */
    val whisperUnreadGlow: Boolean = true,
    /** The home screen widget lists the channels that went offline last under the live ones. */
    val liveWidgetEnded: Boolean = true,
    val linkPreviewMode: LinkPreviewMode = LinkPreviewMode.None,
    val autoClaimBonus: Boolean = false,
    val portraitLanguage: PortraitLanguage = PortraitLanguage.System,
    val portraitModel: PortraitModelKind = PortraitModelKind.GroqQwen,
    /** The sleep timer's time set last, in minutes, which its picker opens on; zero before the first one. */
    val sleepTimerMinutes: Int = 0,
    /** Pure black background for OLED screens instead of the default dark gray. */
    val amoledBlack: Boolean = false,
) {
    /** Title and category alerts go with the go-live ones: with those off, the saved switch waits and sends nothing. */
    val streamChangesActive: Boolean get() = streamStartNotifications && streamChangeNotifications
}
