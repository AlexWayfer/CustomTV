package name.alexwayfer.customtv.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

internal data class ChatModeratorsSnapshot(
    val moderators: List<ChatModerator>,
    val fromTwitch: Boolean,
    val appearances: Map<String, ChatModeratorAppearance>,
)

/**
 * In-memory cache of channel moderators keyed by channel ID, preloaded when a stream opens and silently refreshed
 * when the moderators sheet opens so presence stays fresh without flashing a loading spinner.
 */
internal object ChatModeratorsRepository {
    private val _snapshots = MutableStateFlow<Map<String, ChatModeratorsSnapshot>>(emptyMap())
    val snapshots: StateFlow<Map<String, ChatModeratorsSnapshot>> = _snapshots

    fun cached(channelId: String?): ChatModeratorsSnapshot? = channelId?.let { _snapshots.value[it] }

    fun addModerator(channelId: String, moderator: ChatModerator) {
        _snapshots.update { map ->
            val current = map[channelId] ?: return@update map
            if (current.moderators.any { it.id == moderator.id }) return@update map
            map + (channelId to current.copy(moderators = sortedChatModerators(current.moderators + moderator)))
        }
    }

    fun removeModerator(channelId: String, userId: String) {
        _snapshots.update { map ->
            val current = map[channelId] ?: return@update map
            if (current.moderators.none { it.id == userId }) return@update map
            map + (
                channelId to current.copy(
                    moderators = current.moderators.filterNot { it.id == userId },
                    appearances = current.appearances - userId,
                )
                )
        }
    }

    internal fun setCachedForTest(channelId: String, snapshot: ChatModeratorsSnapshot) {
        _snapshots.update { it + (channelId to snapshot) }
    }

    suspend fun load(channelLogin: String, channelId: String?, twitch: Boolean): ChatModeratorsSnapshot? {
        val direct = if (twitch) {
            withTimeoutOrNull(MODERATORS_LOAD_TIMEOUT) { loadTwitchChatModerators(channelId, channelLogin) }
        } else {
            null
        }
        val moderators = direct ?: run {
            withTimeoutOrNull(MODERATORS_LOAD_TIMEOUT) { loadPublicChatModerators(channelLogin) }
        } ?: return null
        val appearances = withTimeoutOrNull(MODERATORS_LOAD_TIMEOUT) {
            val missing = moderators.filter { it.appearance == null }.map { it.id }
            loadModeratorAppearances(missing, channelId, channelLogin)
        }.orEmpty()
        val snapshot = ChatModeratorsSnapshot(
            moderators = sortedChatModerators(moderators),
            fromTwitch = direct != null,
            appearances = appearances,
        )
        if (channelId != null) {
            _snapshots.update { it + (channelId to snapshot) }
        }
        return snapshot
    }
}

private val MODERATORS_LOAD_TIMEOUT = 30.seconds
