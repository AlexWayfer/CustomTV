package name.alexwayfer.customtv.chat

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.ScheduledThreadPoolExecutor

class OutgoingRaidTrackerTest {
    private class FakePubSubSocket(private val request: Request) : WebSocket {
        override fun request(): Request = request
        override fun queueSize(): Long = 0
        override fun send(text: String): Boolean = true
        override fun send(bytes: ByteString): Boolean = true
        override fun close(code: Int, reason: String?): Boolean = true
        override fun cancel() = Unit
    }

    private class Harness(server: RaidServerActions) : AutoCloseable {
        var listener: WebSocketListener? = null
        var socket: FakePubSubSocket? = null
        private val scheduler = ScheduledThreadPoolExecutor(1)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val pubSub = TwitchPubSubClient(
            { request, webSocketListener ->
                FakePubSubSocket(request).also { created ->
                    socket = created
                    listener = webSocketListener
                    webSocketListener.onOpen(
                        created,
                        Response.Builder()
                            .request(request)
                            .protocol(Protocol.HTTP_1_1)
                            .code(101)
                            .message("Switching Protocols")
                            .build(),
                    )
                }
            },
            scheduler,
        )
        val messages = MutableStateFlow<List<ChatMessage>>(emptyList())
        val tracker = OutgoingRaidTracker(
            scope = scope,
            pubSub = pubSub,
            currentChannelId = { "100" },
            messages = messages,
            trim = ChatTrim(),
            server = server,
        )

        init {
            pubSub.listen("100", "token")
        }

        fun sendUpdate(raidId: String, viewerCount: Int = 5) {
            val frame = """{"type":"MESSAGE","data":{"topic":"raid.100","message":""" +
                """"{\"type\":\"raid_update_v2\",\"raid\":{\"id\":\"$raidId\",\"target_login\":\"Target\",""" +
                """\"target_display_name\":\"Target\",\"viewer_count\":$viewerCount,""" +
                """\"force_raid_now_seconds\":90}}"}}"""
            listener!!.onMessage(socket!!, frame)
        }

        fun sendGo(raidId: String) {
            val frame = """{"type":"MESSAGE","data":{"topic":"raid.100","message":""" +
                """"{\"type\":\"raid_go_v2\",\"raid\":{\"id\":\"$raidId\",\"target_login\":\"Target\",""" +
                """\"target_display_name\":\"Target\",\"viewer_count\":5,\"transition_jitter_seconds\":5}}"}}"""
            listener!!.onMessage(socket!!, frame)
        }

        override fun close() {
            scope.cancel()
            pubSub.close()
            scheduler.shutdownNow()
        }
    }

    @Test
    fun joinsOnceAcrossUpdatesAndLeavesInOrderAfterInFlightJoin() = runBlocking {
        val calls = mutableListOf<String>()
        val joinStarted = CompletableDeferred<Unit>()
        val releaseJoin = CompletableDeferred<Unit>()
        Harness(
            RaidServerActions(
                join = { id ->
                    joinStarted.complete(Unit)
                    releaseJoin.await()
                    calls.add("join:$id")
                },
                leave = { id -> calls.add("leave:$id") },
            ),
        ).use { harness ->
            harness.sendUpdate("raid-1", viewerCount = 5)
            withTimeout(1.seconds) { joinStarted.await() }
            harness.sendUpdate("raid-1", viewerCount = 8)
            assertEquals(8, harness.tracker.raid.value?.viewerCount)

            harness.tracker.leave()
            assertNull(harness.tracker.raid.value)
            assertEquals(emptyList<String>(), calls)

            harness.sendUpdate("raid-1", viewerCount = 12)
            harness.sendGo("raid-1")
            assertNull(harness.tracker.raid.value)

            releaseJoin.complete(Unit)
            assertEquals(listOf("join:raid-1", "leave:raid-1"), calls)

            harness.tracker.clear()
            harness.sendUpdate("raid-1", viewerCount = 3)
            assertNotNull(harness.tracker.raid.value)
            assertEquals(listOf("join:raid-1", "leave:raid-1", "join:raid-1"), calls)

            harness.tracker.finish()
            assertNull(harness.tracker.raid.value)
            harness.sendGo("raid-1")
            assertNull(harness.tracker.raid.value)
            assertEquals(listOf("join:raid-1", "leave:raid-1", "join:raid-1"), calls)
        }
    }
}
