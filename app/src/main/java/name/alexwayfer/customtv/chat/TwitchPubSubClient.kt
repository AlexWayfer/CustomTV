package name.alexwayfer.customtv.chat

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import name.alexwayfer.customtv.diagnostics.AppLog
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import name.alexwayfer.customtv.data.toJsonObjectOrNull
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds

private val PUBSUB_PING_INTERVAL = 60.seconds

class TwitchPubSubClient internal constructor(
    private val client: WebSocket.Factory,
    private val pingExecutor: ScheduledExecutorService,
) {
    constructor(client: OkHttpClient = pushSocketHttpClient()) : this(
        client,
        Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "pubsub-ping").apply { isDaemon = true }
        },
    )

    private val _messages = MutableSharedFlow<ChatMessage>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val messages: SharedFlow<ChatMessage> = _messages

    private val _pins = MutableSharedFlow<PinnedChatUpdate>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val pins: SharedFlow<PinnedChatUpdate> = _pins

    private val _raids = MutableSharedFlow<RaidPubSubEvent>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    internal val raids: SharedFlow<RaidPubSubEvent> = _raids

    /** Channel IDs whose socket opened; frames sent while it was down are lost. */
    private val _opened = MutableSharedFlow<String>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    internal val opened: SharedFlow<String> = _opened

    /** Channel IDs whose socket reopened after a drop or a server reconnect request. */
    private val _reconnected = MutableSharedFlow<String>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    internal val reconnected: SharedFlow<String> = _reconnected

    private val _shoutouts = MutableSharedFlow<ChannelShoutout>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    internal val shoutouts: SharedFlow<ChannelShoutout> = _shoutouts

    private val _polls = MutableSharedFlow<ChannelPoll>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    internal val polls: SharedFlow<ChannelPoll> = _polls

    private val _predictions = MutableSharedFlow<ChannelPrediction>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    internal val predictions: SharedFlow<ChannelPrediction> = _predictions

    private val _hypeTrains = MutableSharedFlow<HypeTrainEvent>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    internal val hypeTrains: SharedFlow<HypeTrainEvent> = _hypeTrains

    private var webSocket: WebSocket? = null
    private var socketListener: SocketListener? = null
    private var channelId: String? = null
    private var authToken: String? = null
    private var pingFuture: ScheduledFuture<*>? = null
    private var reconnecting = false
    @Volatile
    private var closedByUser = false
    private var lastLoggedPollUpdateId: String? = null
    private var lastLoggedPollUpdateAtMillis = 0L

    @Synchronized
    fun listen(channelId: String, authToken: String? = null) {
        val normalized = channelId.trim()
        if (normalized.isEmpty()) return
        val token = authToken?.takeIf { it.isNotBlank() }
        val sameLogin = this.channelId == normalized && this.authToken == token
        if (sameLogin && webSocket != null && !closedByUser) return
        closedByUser = false
        reconnecting = false
        this.channelId = normalized
        this.authToken = token
        disconnectSocket()
        openSocket()
    }

    @Synchronized
    fun disconnect() {
        closedByUser = true
        reconnecting = false
        channelId = null
        authToken = null
        disconnectSocket()
    }

    @Synchronized
    fun close() {
        disconnect()
        pingExecutor.shutdownNow()
    }

    private fun openSocket() {
        val request = Request.Builder()
            .url(PUBSUB_URL)
            .build()
        val listener = SocketListener()
        // A fast DNS failure can arrive before newWebSocket returns its socket.
        socketListener = listener
        AppLog.i(TAG, "pubsub connecting")
        val opened = client.newWebSocket(request, listener)
        if (socketListener === listener) webSocket = opened else opened.cancel()
    }

    private fun disconnectSocket() {
        pingFuture?.cancel(false)
        pingFuture = null
        val current = webSocket
        webSocket = null
        socketListener = null
        current?.cancel()
    }

    /** Logs each kind of poll frame Twitch sends; updates, which come with every vote, only now and then. */
    private fun logPollFrame(text: String, poll: ChannelPoll?) {
        val type = pubSubMessage(text)?.optString("type").orEmpty()
        val now = System.currentTimeMillis()
        if (!pollFrameLogged(type, poll?.id, now, lastLoggedPollUpdateId, lastLoggedPollUpdateAtMillis)) return
        if (type == POLL_UPDATE) {
            lastLoggedPollUpdateId = poll?.id
            lastLoggedPollUpdateAtMillis = now
        }
        AppLog.i(TAG, if (poll == null) "poll frame $type unreadable" else "poll frame $type votes=${poll.totalVotes}")
    }

    private fun sendListen(webSocket: WebSocket, channelId: String, authToken: String?) {
        val topics = JSONArray()
            .put("community-points-channel-v1.$channelId")
            .put("pinned-chat-updates-v1.$channelId")
            .put("polls.$channelId")
            .put("predictions-channel-v1.$channelId")
            .put("hype-train-events-v2.$channelId")
            .put("shoutout.$channelId")
        val data = JSONObject().put("topics", topics)
        if (!authToken.isNullOrBlank()) {
            topics.put("raid.$channelId")
            data.put("auth_token", authToken)
        }
        val payload = JSONObject()
            .put("type", "LISTEN")
            .put("nonce", UUID.randomUUID().toString())
            .put("data", data)
        webSocket.send(payload.toString())
    }

    private inner class SocketListener : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            withCurrent {
                onCurrentOpen(webSocket)
            }
        }

        private fun onCurrentOpen(webSocket: WebSocket) {
            val id = channelId ?: return
            val wasReconnect = reconnecting
            reconnecting = false
            sendListen(webSocket, id, authToken)
            AppLog.i(TAG, "pubsub connected")
            _opened.tryEmit(id)
            if (wasReconnect) _reconnected.tryEmit(id)
            pingFuture?.cancel(false)
            if (!socketTaskAllowed(closedByUser, pingExecutor.isShutdown)) return
            pingFuture = try {
                pingExecutor.scheduleWithFixedDelay(
                    {
                        withCurrent {
                            webSocket.send("""{"type":"PING"}""")
                        }
                    },
                    PUBSUB_PING_INTERVAL.inWholeSeconds,
                    PUBSUB_PING_INTERVAL.inWholeSeconds,
                    TimeUnit.SECONDS,
                )
            } catch (_: RejectedExecutionException) {
                null
            }
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            withCurrent {
                onCurrentMessage(webSocket, text)
            }
        }

        private fun onCurrentMessage(webSocket: WebSocket, text: String) {
            val type = text.toJsonObjectOrNull()?.optString("type")
            when (type) {
                "PING" -> webSocket.send("""{"type":"PONG"}""")
                "RECONNECT" -> {
                    AppLog.i(TAG, "pubsub asked to reconnect")
                    reconnect()
                }
                "RESPONSE" -> {
                    val error = text.toJsonObjectOrNull()?.optString("error").orEmpty()
                    if (error.isNotBlank()) AppLog.w(TAG, "pubsub listen rejected $error")
                }
                "MESSAGE" -> dispatchMessage(text)
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            withCurrent { webSocket.close(code, reason) }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            withCurrent {
                AppLog.w(TAG, "pubsub closed $code")
                handleDisconnect()
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            withCurrent {
                AppLog.w(TAG, "pubsub failed ${t.javaClass.simpleName}")
                handleDisconnect()
            }
        }

        private fun withCurrent(action: () -> Unit) {
            synchronized(this@TwitchPubSubClient) {
                if (socketListener === this) action()
            }
        }
    }

    /** Hands a `MESSAGE` frame to the flow of its topic; any other topic carries a channel points redemption. */
    private fun dispatchMessage(text: String) {
        val topic = text.toJsonObjectOrNull()?.optJSONObject("data")?.optString("topic").orEmpty()
        when {
            topic.startsWith("pinned-chat-updates-v1.") ->
                PinnedChatParser.parseFrame(text)?.let { _pins.tryEmit(it) }
            topic.startsWith("raid.") ->
                parseRaidPubSubFrame(text, System.currentTimeMillis())?.let { _raids.tryEmit(it) }
            topic.startsWith("polls.") -> {
                val poll = ChannelPollParser.parseFrame(text, System.currentTimeMillis())
                logPollFrame(text, poll)
                poll?.let { _polls.tryEmit(it) }
            }
            topic.startsWith("predictions-channel-v1.") ->
                ChannelPredictionParser.parseFrame(text, System.currentTimeMillis())
                    ?.let { _predictions.tryEmit(it) }
            topic.startsWith("hype-train-events-v2.") ->
                HypeTrainParser.parseFrame(text, System.currentTimeMillis())
                    ?.let { _hypeTrains.tryEmit(it) }
            topic.startsWith("shoutout.") ->
                parseShoutoutPubSubFrame(text, System.currentTimeMillis())?.let { _shoutouts.tryEmit(it) }
            else ->
                ChannelPointsPubSubParser.parseFrame(text)?.let { _messages.tryEmit(it) }
        }
    }

    private fun reconnect() {
        if (closedByUser) return
        val id = channelId ?: return
        disconnectSocket()
        this.channelId = id
        reconnecting = true
        openSocket()
    }

    private fun handleDisconnect() {
        if (closedByUser) return
        val id = channelId ?: return
        pingFuture?.cancel(false)
        pingFuture = null
        webSocket = null
        socketListener = null
        if (!socketTaskAllowed(closedByUser, pingExecutor.isShutdown)) return
        try {
            pingExecutor.schedule(
                {
                    synchronized(this) {
                        if (!closedByUser && channelId == id && socketListener == null) {
                            reconnecting = true
                            openSocket()
                        }
                    }
                },
                2,
                TimeUnit.SECONDS,
            )
        } catch (_: RejectedExecutionException) {
        }
    }

    private companion object {
        const val TAG = "TwitchPubSub"
        const val PUBSUB_URL = "wss://pubsub-edge.twitch.tv/v1"
    }
}
