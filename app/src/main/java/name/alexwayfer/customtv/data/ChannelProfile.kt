package name.alexwayfer.customtv.data

data class ChannelProfile(
    val login: String,
    val displayName: String,
    val avatarUrl: String?,
    val id: String? = null,
    val streamTitle: String? = null,
    val categoryName: String? = null,
    /** Opens the category in Explore; null when the answer brought none, such as for a stream without one. */
    val categoryId: String? = null,
    val categoryBoxArtUrl: String? = null,
    val streamStartedAtMillis: Long? = null,
    val currentStreamVideoId: String? = null,
    val lastBroadcastAtMillis: Long? = null,
    val viewerCount: Int? = null,
    val sharedViewerCount: Int? = null,
    val collaborationCount: Int? = null,
    /** Avatars of the other channels in the collaboration, in Twitch order. */
    val collaboratorAvatarUrls: List<String> = emptyList(),
    val isLive: Boolean = false,
    val highlightColorHex: String? = null,
    val primaryColorHex: String? = null,
    val highlightRewardCost: Int? = null,
    val channelPointsIconUrl: String? = null,
    val tags: List<String> = emptyList(),
    /** Null until the channel's own profile request brings them; not saved with the profile. */
    val chatRules: List<String>? = null,
    /** Null until a profile query answers whether the channel offers paid subscriptions. */
    val canSubscribe: Boolean? = null,
    /** When Twitch supplied this stream status. Persisted identities have no verified status. */
    val streamReadAtMillis: Long? = null,
) {
    companion object {
        const val DEFAULT_HIGHLIGHT_COST = 100
    }
}
