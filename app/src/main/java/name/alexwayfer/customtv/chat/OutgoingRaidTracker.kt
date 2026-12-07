package name.alexwayfer.customtv.chat

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import name.alexwayfer.customtv.diagnostics.AppLog

internal class RaidServerActions(
    val join: suspend (String) -> Unit = ::joinTwitchRaid,
    val leave: suspend (String) -> Unit = ::leaveTwitchRaid,
)

/** The raid started from the open channel, followed through PubSub and checked again after a reconnect. */
internal class OutgoingRaidTracker(
    private val scope: CoroutineScope,
    pubSub: TwitchPubSubClient,
    private val currentChannelId: () -> String?,
    private val messages: MutableStateFlow<List<ChatMessage>>,
    private val trim: ChatTrim,
    private val server: RaidServerActions = RaidServerActions(),
) {
    private val _raid = MutableStateFlow<OutgoingRaid?>(null)
    val raid: StateFlow<OutgoingRaid?> = _raid
    private val serverMutex = Mutex()
    private val joinedIds = mutableSetOf<String>()
    private val dismissedIds = mutableSetOf<String>()

    init {
        scope.launch {
            pubSub.raids.collect(::onRaidEvent)
        }
        scope.launch {
            pubSub.opened.collect { channelId ->
                if (channelId != currentChannelId() || _raid.value == null) return@collect
                val lookup = OutgoingRaidLookup.load(channelId)
                if (channelId != currentChannelId()) return@collect
                val next = recheckOutgoingRaid(_raid.value, lookup, System.currentTimeMillis(), dismissedIds)
                _raid.value = next
                joinIfNeeded(next)
                AppLog.i("Raid", "raid recheck after reconnect: ${lookup.javaClass.simpleName}")
            }
        }
    }

    /** Opts the viewer out of the current raid locally and on Twitch, so its `raid_go` will not open the target. */
    fun leave() {
        val raidId = _raid.value?.id ?: return
        dismissedIds.add(raidId)
        _raid.value = null
        scope.launch {
            serverMutex.withLock {
                server.leave(raidId)
            }
        }
    }

    /** Clears the raid once its countdown has opened the target, ignoring late frames of the same raid. */
    fun finish() {
        _raid.value?.id?.let(dismissedIds::add)
        _raid.value = null
    }

    /** Clears the previous channel's raid state when opening another channel. */
    fun clear() {
        _raid.value = null
        joinedIds.clear()
        dismissedIds.clear()
    }

    private fun onRaidEvent(event: RaidPubSubEvent) {
        val current = _raid.value
        val createdId = outgoingRaidCreatedId(current, event, dismissedIds)
        val next = applyRaidEvent(current, event, dismissedIds)
        _raid.value = next
        if (createdId != null) appendRaidCreated(createdId)
        joinIfNeeded(next)
    }

    private fun joinIfNeeded(raid: OutgoingRaid?) {
        val joinId = outgoingRaidToJoin(raid, joinedIds, dismissedIds) ?: return
        joinedIds.add(joinId)
        scope.launch {
            serverMutex.withLock {
                if (joinId !in dismissedIds) server.join(joinId)
            }
        }
    }

    private fun appendRaidCreated(raidId: String) {
        val message = ChatMessage(
            id = "raid-created-$raidId",
            userLogin = "",
            displayName = "",
            color = Color.Unspecified,
            rawText = "",
            parts = emptyList(),
            timestampMillis = System.currentTimeMillis(),
            eventKind = ChatEventKind.Raid,
            raid = ChatRaid(viewerCount = 0, fromDisplayName = "", created = true),
        )
        messages.update { current ->
            if (current.any { it.id == message.id }) current
            else trim.keep(current + message)
        }
    }
}
