package name.alexwayfer.customtv.ui.settings

/** A settings section another screen opens Settings at, such as a channel's alerts or the AI portraits. */
enum class SettingsScrollTarget {
    Updates,
    Notifications,
    ChatterPortraits,
    Whispers,
    HiddenCategories,

    /** The badges by a chatter's name on the Chat page, which the chat menu opens. */
    ChatBadges,
}
