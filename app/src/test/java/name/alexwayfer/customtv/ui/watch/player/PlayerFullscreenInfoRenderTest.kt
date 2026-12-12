package name.alexwayfer.customtv.ui.watch.player

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.ChannelFollowStatus
import name.alexwayfer.customtv.data.ChannelProfile
import name.alexwayfer.customtv.data.ChannelSubscriptionStatus
import name.alexwayfer.customtv.data.FullscreenChatMode
import name.alexwayfer.customtv.data.FullscreenChatSide
import name.alexwayfer.customtv.ui.ComposeHost
import name.alexwayfer.customtv.ui.renderAtEdgeSizes
import name.alexwayfer.customtv.ui.watch.ChannelHeader
import name.alexwayfer.customtv.ui.watch.LocalStreamInfoActionsCenterY
import name.alexwayfer.customtv.ui.watch.StreamInfoPanel
import name.alexwayfer.customtv.ui.watch.rememberChannelFollowAction
import name.alexwayfer.customtv.ui.watch.sleep.PlayerSleepTimerButton
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.NumberFormat
import kotlin.math.abs

private const val MULTILINE_TITLE = "First line\nSecond line\nThird line"
private val LONG_TITLE = "word ".repeat(60).trim()

private val TEST_PROFILE = ChannelProfile(
    login = "melharucos",
    displayName = "melharucos",
    avatarUrl = null,
    id = "42",
    streamTitle = MULTILINE_TITLE,
    categoryName = "FlatOut 2",
    categoryId = "19051",
    viewerCount = 4119,
    canSubscribe = true,
)

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PlayerFullscreenInfoRenderTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Composable
    private fun TestTopBar(
        profile: ChannelProfile,
        modifier: Modifier = Modifier,
        fullscreenActive: Boolean = true,
    ) {
        val followAction = rememberChannelFollowAction(
            channel = profile.login,
            channelId = profile.id,
            channelName = profile.displayName,
            signedIn = true,
            following = true,
            onFollowChanged = {},
            onLogIn = {},
        )
        PlayerFullscreenTopBar(
            infoVisible = fullscreenActive,
            fullscreenActive = fullscreenActive,
            info = {
                ChannelHeader(
                    channel = profile.login,
                    profile = profile,
                    expanded = true,
                    onToggle = {},
                    onViewersClick = null,
                    onOpenProfile = {},
                    onOpenCategory = {},
                    followStatus = ChannelFollowStatus.Following,
                    followAction = followAction,
                    onOpenSettings = {},
                    onHeldChange = {},
                    subscriptionStatus = ChannelSubscriptionStatus.NotSubscribed,
                    containerColor = Color.Transparent,
                    showTags = false,
                )
            },
            chatButton = {
                PlayerFullscreenChatButton(
                    visible = fullscreenActive,
                    fullscreenActive = fullscreenActive,
                    streamHiding = null,
                )
            },
            sleepButton = {
                PlayerSleepTimerButton(visible = true, fullscreen = fullscreenActive)
            },
            modifier = modifier,
        )
    }

    private fun centerY(rect: DpRect): Float = (rect.top.value + rect.bottom.value) / 2f

    @Test
    fun `the fullscreen top bar lays out at any size`() {
        compose.renderAtEdgeSizes {
            listOf(true, false).forEach { fullscreen ->
                TestTopBar(profile = TEST_PROFILE, fullscreenActive = fullscreen)
            }
            TestTopBar(
                profile = TEST_PROFILE,
                modifier = Modifier.fullscreenTopBar(bounds = null) { area ->
                    val bounds = fullscreenChatBounds(
                        mode = FullscreenChatMode.Column,
                        side = FullscreenChatSide.Right,
                        areaWidthPx = area.maxWidth,
                    )
                    fullscreenPlacement(
                        bounds = bounds,
                        areaWidthPx = area.maxWidth,
                        areaHeightPx = area.maxHeight,
                        keyboard = FullscreenKeyboard(),
                        insets = FullscreenChatInsets(controlBarPx = 0),
                    )
                },
            )
        }
    }

    @Test
    fun `in a column chat the top bar anchors to the top of the column above the letterboxed video`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        var side by mutableStateOf(FullscreenChatSide.Right)
        compose.setContent {
            Box(Modifier.size(width = 320.dp, height = 240.dp)) {
                TestTopBar(
                    profile = TEST_PROFILE,
                    modifier = Modifier.fullscreenTopBar(bounds = null) { area ->
                        fullscreenPlacement(
                            bounds = fullscreenChatBounds(FullscreenChatMode.Column, side, area.maxWidth),
                            areaWidthPx = area.maxWidth,
                            areaHeightPx = area.maxHeight,
                            keyboard = FullscreenKeyboard(),
                            insets = FullscreenChatInsets(controlBarPx = 0),
                        )
                    },
                )
            }
        }

        val gearLabel = app.getString(R.string.fullscreen_chat_settings)
        val rightChatName = compose.onNodeWithText(TEST_PROFILE.displayName, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val rightChatGear = compose.onNodeWithContentDescription(gearLabel).getUnclippedBoundsInRoot()
        // A 208 dp column centers a 117 dp 16:9 video at y = 61.5 dp, while the top bar stays at the top edge.
        assertTrue("rightChatName=$rightChatName", rightChatName.top < 20.dp && rightChatName.left < 80.dp)
        assertTrue(
            "rightChatGear=$rightChatGear",
            rightChatGear.top < 10.dp && abs(rightChatGear.right.value - 208f) <= 2f,
        )

        compose.runOnIdle { side = FullscreenChatSide.Left }
        compose.waitForIdle()

        val leftChatName = compose.onNodeWithText(TEST_PROFILE.displayName, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val leftChatGear = compose.onNodeWithContentDescription(gearLabel).getUnclippedBoundsInRoot()
        assertTrue("leftChatName=$leftChatName", leftChatName.top < 20.dp && leftChatName.left >= 112.dp)
        assertTrue(
            "leftChatGear=$leftChatGear",
            leftChatGear.top < 10.dp && abs(leftChatGear.right.value - 320f) <= 2f,
        )
    }

    @Test
    fun `top corner buttons line up vertically with stream header actions with and without a title`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        var title by mutableStateOf<String?>(MULTILINE_TITLE)
        var fullscreen by mutableStateOf(true)
        compose.setContent {
            Box(Modifier.width(480.dp)) {
                TestTopBar(
                    profile = TEST_PROFILE.copy(streamTitle = title),
                    fullscreenActive = fullscreen,
                )
            }
        }

        val subscribeLabel = app.getString(R.string.channel_subscribe)
        val followLabel = app.getString(R.string.channel_follow)
        val sleepLabel = app.getString(R.string.sleep_timer)
        val settingsLabel = app.getString(R.string.fullscreen_chat_settings)

        val titledStarY = centerY(compose.onNodeWithContentDescription(subscribeLabel).getUnclippedBoundsInRoot())
        val titledHeartY = centerY(compose.onNodeWithContentDescription(followLabel).getUnclippedBoundsInRoot())
        val titledSleepY = centerY(compose.onNodeWithContentDescription(sleepLabel).getUnclippedBoundsInRoot())
        val titledGearY = centerY(compose.onNodeWithContentDescription(settingsLabel).getUnclippedBoundsInRoot())

        assertTrue("star=$titledStarY heart=$titledHeartY", abs(titledStarY - titledHeartY) <= 1f)
        assertTrue("star=$titledStarY sleep=$titledSleepY", abs(titledStarY - titledSleepY) <= 1f)
        assertTrue("star=$titledStarY gear=$titledGearY", abs(titledStarY - titledGearY) <= 1f)

        compose.runOnIdle { title = null }
        compose.waitForIdle()

        val untitledStarY = centerY(compose.onNodeWithContentDescription(subscribeLabel).getUnclippedBoundsInRoot())
        val untitledSleepY = centerY(compose.onNodeWithContentDescription(sleepLabel).getUnclippedBoundsInRoot())
        val untitledGearY = centerY(compose.onNodeWithContentDescription(settingsLabel).getUnclippedBoundsInRoot())

        assertTrue("untitled star=$untitledStarY sleep=$untitledSleepY", abs(untitledStarY - untitledSleepY) <= 1f)
        assertTrue("untitled star=$untitledStarY gear=$untitledGearY", abs(untitledStarY - untitledGearY) <= 1f)

        compose.runOnIdle { fullscreen = false }
        compose.waitForIdle()

        val portraitSleep = compose.onNodeWithContentDescription(sleepLabel).getUnclippedBoundsInRoot()
        assertTrue("portrait sleep=$portraitSleep", abs(portraitSleep.top.value) <= 0.5f)
    }

    @Test
    fun `top corner buttons follow changes to the stream info action row alignment line`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        var lineDp by mutableStateOf(18.dp)
        compose.setContent {
            Box(Modifier.width(360.dp)) {
                PlayerFullscreenTopBar(
                    infoVisible = true,
                    fullscreenActive = true,
                    info = {
                        val onActionsCenterY = LocalStreamInfoActionsCenterY.current
                        Layout(content = {}) { _, constraints ->
                            onActionsCenterY?.invoke(lineDp.roundToPx())
                            layout(
                                width = constraints.maxWidth,
                                height = 60.dp.roundToPx(),
                            ) {}
                        }
                    },
                    chatButton = {
                        PlayerFullscreenChatButton(visible = true, fullscreenActive = true, streamHiding = null)
                    },
                    sleepButton = {
                        PlayerSleepTimerButton(visible = true, fullscreen = true)
                    },
                )
            }
        }

        val sleepLabel = app.getString(R.string.sleep_timer)
        val settingsLabel = app.getString(R.string.fullscreen_chat_settings)

        val firstSleepY = centerY(compose.onNodeWithContentDescription(sleepLabel).getUnclippedBoundsInRoot())
        val firstGearY = centerY(compose.onNodeWithContentDescription(settingsLabel).getUnclippedBoundsInRoot())
        assertTrue("sleep=$firstSleepY", abs(firstSleepY - 18f) <= 1f)
        assertTrue("gear=$firstGearY", abs(firstGearY - 18f) <= 1f)

        compose.runOnIdle { lineDp = 32.dp }
        compose.waitForIdle()

        val movedSleepY = centerY(compose.onNodeWithContentDescription(sleepLabel).getUnclippedBoundsInRoot())
        val movedGearY = centerY(compose.onNodeWithContentDescription(settingsLabel).getUnclippedBoundsInRoot())
        assertTrue("moved sleep=$movedSleepY", abs(movedSleepY - 32f) <= 1f)
        assertTrue("moved gear=$movedGearY", abs(movedGearY - 32f) <= 1f)
    }

    @Composable
    private fun TestVodTopBar(profile: ChannelProfile) {
        PlayerFullscreenTopBar(
            infoVisible = true,
            fullscreenActive = true,
            info = {
                StreamInfoPanel(
                    channel = profile.login,
                    profile = profile,
                    title = profile.streamTitle,
                    tags = emptyList(),
                    category = null,
                    expanded = true,
                    onToggle = {},
                    onOpenProfile = {},
                    onOpenCategory = null,
                    meta = { StreamLiveMeta(null, profile.viewerCount, null, onViewersClick = null) },
                    containerColor = Color.Transparent,
                )
            },
            chatButton = {
                PlayerFullscreenChatButton(visible = true, fullscreenActive = true, streamHiding = null)
            },
            sleepButton = {
                PlayerSleepTimerButton(visible = true, fullscreen = true)
            },
        )
    }

    @Test
    fun `stream title and counters span under the top corner buttons while the channel row clears them`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val longName = "Streamer".repeat(20)
        val viewersText = NumberFormat.getIntegerInstance().format(TEST_PROFILE.viewerCount)
        var showActions by mutableStateOf(true)
        compose.setContent {
            Box(Modifier.width(480.dp)) {
                val profile = TEST_PROFILE.copy(displayName = longName, streamTitle = LONG_TITLE)
                if (showActions) TestTopBar(profile = profile) else TestVodTopBar(profile = profile)
            }
        }

        val subscribeLabel = app.getString(R.string.channel_subscribe)
        val followLabel = app.getString(R.string.channel_follow)
        val sleepLabel = app.getString(R.string.sleep_timer)
        val settingsLabel = app.getString(R.string.fullscreen_chat_settings)

        val star = compose.onNodeWithContentDescription(subscribeLabel).getUnclippedBoundsInRoot()
        val heart = compose.onNodeWithContentDescription(followLabel).getUnclippedBoundsInRoot()
        val sleep = compose.onNodeWithContentDescription(sleepLabel).getUnclippedBoundsInRoot()
        val gear = compose.onNodeWithContentDescription(settingsLabel).getUnclippedBoundsInRoot()
        val name = compose.onNodeWithText(longName, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val title = compose.onNodeWithText(LONG_TITLE, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val viewers = compose.onNodeWithText(viewersText, useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertTrue("name=$name star=$star", name.right <= star.left)
        assertTrue("heart=$heart sleep=$sleep", heart.right <= sleep.left)
        assertTrue("title=$title gear=$gear", title.right > gear.left)
        assertTrue("viewers=$viewers gear=$gear", viewers.right > gear.left)

        compose.runOnIdle { showActions = false }
        compose.waitForIdle()

        val vodName = compose.onNodeWithText(longName, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val vodSleep = compose.onNodeWithContentDescription(sleepLabel).getUnclippedBoundsInRoot()
        val vodGear = compose.onNodeWithContentDescription(settingsLabel).getUnclippedBoundsInRoot()
        val vodViewers = compose.onNodeWithText(viewersText, useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertTrue("vodName=$vodName sleep=$vodSleep", vodName.right <= vodSleep.left)
        assertTrue("vodViewers=$vodViewers gear=$vodGear", vodViewers.right > vodGear.left)
    }
}
