package name.alexwayfer.customtv.ui.components

import androidx.compose.runtime.saveable.Saver
import name.alexwayfer.customtv.data.ChannelProfile
import name.alexwayfer.customtv.data.FollowedChannel

/**
 * A channel to open: its login, and the identity details the opener already knows so the page renders them on its
 * first frame instead of waiting for the channel's profile request.
 */
internal data class ChannelPreview(
    val login: String,
    val displayName: String? = null,
    val avatarUrl: String? = null,
    val id: String? = null,
    val canSubscribe: Boolean? = null,
) {
    companion object {
        val Saver: Saver<ChannelPreview?, Any> = Saver(
            save = { preview ->
                preview?.let {
                    arrayListOf(it.login, it.displayName, it.avatarUrl, it.id, it.canSubscribe)
                }
            },
            restore = { saved ->
                val [login, displayName, avatarUrl, id, canSubscribe] = saved as List<*>
                ChannelPreview(
                    login = login as String,
                    displayName = displayName as String?,
                    avatarUrl = avatarUrl as String?,
                    id = id as String?,
                    canSubscribe = canSubscribe as Boolean?,
                )
            },
        )
    }
}

/** What a page that opens from [this] profile shows of it before it loads there. */
internal fun ChannelProfile.preview(): ChannelPreview =
    ChannelPreview(login, displayName, avatarUrl, id, canSubscribe)

/** What a page that opens from [this] followed channel knows of it before its full profile loads. */
internal fun FollowedChannel.preview(): ChannelPreview =
    ChannelPreview(login, displayName, avatarUrl, id, canSubscribe)

/** The profile a page shows until the channel's own loads: what is known of it, and the login for a missing name. */
internal fun ChannelPreview.fallbackProfile(): ChannelProfile = ChannelProfile(
    login = login.lowercase(),
    displayName = displayName?.takeIf { it.isNotBlank() } ?: login,
    avatarUrl = avatarUrl?.takeIf { it.isNotBlank() },
    id = id?.takeIf { it.isNotBlank() },
    canSubscribe = canSubscribe,
)

/** Fills in missing identity fields from [fallback], such as when an older cached profile lacked [canSubscribe]. */
internal fun ChannelProfile.withFallback(fallback: ChannelProfile): ChannelProfile = copy(
    id = id ?: fallback.id,
    canSubscribe = canSubscribe ?: fallback.canSubscribe,
)
