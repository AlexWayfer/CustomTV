package name.alexwayfer.customtv.ui.watch

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import name.alexwayfer.customtv.chat.ChatViewModel
import name.alexwayfer.customtv.chat.TwitchPubSubClient
import name.alexwayfer.customtv.ui.WatchRouteSlot
import name.alexwayfer.customtv.ui.components.ChannelPreview
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.ScheduledThreadPoolExecutor

@RunWith(RobolectricTestRunner::class)
// The plain application: the app's own starts its stores and workers, which these checks do not need.
@Config(application = Application::class)
class WatchRaidLockedScreenRenderTest {
    private class FakePubSubSocket(private val request: Request) : WebSocket {
        override fun request(): Request = request
        override fun queueSize(): Long = 0
        override fun send(text: String): Boolean = true
        override fun send(bytes: ByteString): Boolean = true
        override fun close(code: Int, reason: String?): Boolean = true
        override fun cancel() = Unit
    }

    @Test
    fun aRaidOpensItsTargetWhileTheActivityIsStopped() {
        var pubSubListener: WebSocketListener? = null
        var pubSubSocket: FakePubSubSocket? = null
        val scheduler = ScheduledThreadPoolExecutor(1)
        val pubSub = TwitchPubSubClient(
            { request, listener ->
                FakePubSubSocket(request).also { socket ->
                    pubSubSocket = socket
                    pubSubListener = listener
                    listener.onOpen(
                        socket,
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
        val opened = mutableListOf<ChannelPreview>()
        lateinit var chatViewModel: ChatViewModel
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            controller.get().setContent {
                chatViewModel = viewModel { ChatViewModel(pubSub = pubSub) }
                val data = collectWatchChatData(chatViewModel)
                WatchRaidEffects(
                    channel = "streamer",
                    chatViewModel = chatViewModel,
                    outgoingRaid = data.outgoingRaid.value,
                    account = WatchAccount(onLogIn = {}, signedIn = true, raidToken = { "token" }),
                    onOpenChannel = { opened += it },
                )
            }
            ShadowLooper.idleMainLooper()
            pubSub.listen("100", "token")
            ShadowLooper.idleMainLooper()

            controller.pause().stop()
            ShadowLooper.idleMainLooper()
            assertEquals(Lifecycle.State.CREATED, controller.get().lifecycle.currentState)

            val raidGoFrame = """{"type":"MESSAGE","data":{"topic":"raid.100","message":""" +
                """"{\"type\":\"raid_go_v2\",\"raid\":{\"id\":\"raid-1\",\"target_login\":\"RaidTarget\",""" +
                """\"target_display_name\":\"RaidTarget\",\"viewer_count\":15,\"transition_jitter_seconds\":0}}"}}"""
            pubSubListener!!.onMessage(pubSubSocket!!, raidGoFrame)
            ShadowLooper.idleMainLooper()

            assertEquals(listOf(ChannelPreview("raidtarget", "RaidTarget")), opened)
            assertNull(chatViewModel.outgoingRaid.value)
        } finally {
            controller.destroy()
            ShadowLooper.idleMainLooper()
            pubSub.close()
            scheduler.shutdownNow()
        }
    }

    @Test
    fun navigatingWhileStoppedDisposesThePreviousChannelWithoutWaitingForFrames() {
        val activeChannels = mutableListOf<String>()
        val mounts = mutableListOf<String>()
        lateinit var navController: NavHostController
        var drawingFrames by mutableStateOf(true)
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            controller.get().setContent {
                navController = rememberNavController()
                val currentEntry = navController.currentBackStackEntryAsState()
                NavHost(
                    navController = navController,
                    startDestination = "home",
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { ExitTransition.None },
                ) {
                    composable(route = "home") {}
                    composable(route = WATCH_CHANNEL_ROUTE, arguments = watchChannelArguments) { entry ->
                        WatchRouteSlot(entry.id, currentEntry.value?.id, drawingFrames) {
                            val channel = watchChannelPreview(entry.arguments).login
                            DisposableEffect(channel) {
                                activeChannels += channel
                                mounts += channel
                                onDispose { activeChannels -= channel }
                            }
                        }
                    }
                }
            }
            ShadowLooper.idleMainLooper()
            navController.navigate(watchRoute(ChannelPreview("streamer")))
            ShadowLooper.idleMainLooper()
            assertEquals(listOf("streamer"), activeChannels)

            controller.pause().stop()
            drawingFrames = false
            ShadowLooper.idleMainLooper()

            navController.navigate(watchRoute(ChannelPreview("raidtarget")))
            ShadowLooper.idleMainLooper()
            assertEquals(listOf("raidtarget"), activeChannels)

            controller.start().resume()
            drawingFrames = true
            ShadowLooper.idleMainLooper()
            assertEquals(listOf("raidtarget"), activeChannels)
            assertEquals(listOf("streamer", "raidtarget"), mounts)

            navController.popBackStack()
            ShadowLooper.idleMainLooper()
            assertEquals(listOf("streamer"), activeChannels)
        } finally {
            controller.destroy()
            ShadowLooper.idleMainLooper()
        }
    }
}
