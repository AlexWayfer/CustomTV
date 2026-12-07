package name.alexwayfer.customtv.ui.watch

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.ChannelFollowStatus
import name.alexwayfer.customtv.data.ChannelProfile
import name.alexwayfer.customtv.data.ChannelSubscriptionStatus
import name.alexwayfer.customtv.ui.ComposeHost
import name.alexwayfer.customtv.ui.renderAtEdgeSizes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.NumberFormat
import kotlin.math.abs

private val LONG_TITLE = "word ".repeat(60).trim()

private val BASE_PROFILE = ChannelProfile(
    login = "streamer",
    displayName = "Streamer",
    avatarUrl = null,
    id = "42",
    streamTitle = LONG_TITLE,
    categoryName = "Just Chatting",
    categoryId = "509658",
    viewerCount = 2838,
    tags = listOf("English"),
    canSubscribe = true,
)

@RunWith(RobolectricTestRunner::class)
// The plain application: the app's own starts its stores and workers, which a header layout does not need.
@Config(application = Application::class)
class ChannelHeaderRenderTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Composable
    private fun TestHeader(
        profile: ChannelProfile,
        expanded: Boolean = true,
        subscriptionStatus: ChannelSubscriptionStatus = ChannelSubscriptionStatus.NotSubscribed,
        onSubscribeClick: () -> Unit = {},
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
        ChannelHeader(
            channel = profile.login,
            profile = profile,
            expanded = expanded,
            onToggle = {},
            onViewersClick = null,
            onOpenProfile = {},
            onOpenCategory = {},
            followStatus = ChannelFollowStatus.Following,
            followAction = followAction,
            onOpenSettings = {},
            onHeldChange = {},
            subscriptionStatus = subscriptionStatus,
            onSubscribeClick = onSubscribeClick,
        )
    }

    private fun boundsOfText(text: String): DpRect =
        compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    @Test
    fun `the expanded and collapsed stream header lays out at any size`() {
        compose.renderAtEdgeSizes {
            listOf(true, false).forEach { expanded ->
                TestHeader(profile = BASE_PROFILE, expanded = expanded)
            }
        }
    }

    @Test
    fun `the expanded header centers avatar beside name and title and places counters on the tag row`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewersText = NumberFormat.getIntegerInstance().format(2838)
        compose.setContent {
            Box(Modifier.width(240.dp)) {
                TestHeader(profile = BASE_PROFILE)
            }
        }

        val avatar = compose
            .onNodeWithContentDescription(app.getString(R.string.channel_avatar, BASE_PROFILE.displayName))
            .getUnclippedBoundsInRoot()
        val name = boundsOfText(BASE_PROFILE.displayName)
        val subscribe = compose
            .onNodeWithContentDescription(app.getString(R.string.channel_subscribe))
            .getUnclippedBoundsInRoot()
        val follow = compose
            .onNodeWithContentDescription(app.getString(R.string.channel_follow))
            .getUnclippedBoundsInRoot()
        val title = boundsOfText(LONG_TITLE)
        val category = boundsOfText(BASE_PROFILE.categoryName.orEmpty())
        val tag = boundsOfText("English")
        val viewers = boundsOfText(viewersText)

        assertTrue("star=$subscribe heart=$follow", subscribe.left < follow.left)
        assertTrue("title=$title name=$name", title.top >= name.bottom)
        assertTrue("title=$title star=$subscribe", title.right > subscribe.left)
        val avatarCenterY = (avatar.top.value + avatar.bottom.value) / 2f
        val nameAndTitleCenterY = (name.top.value + title.bottom.value) / 2f
        assertTrue("avatarY=$avatarCenterY textY=$nameAndTitleCenterY", abs(avatarCenterY - nameAndTitleCenterY) <= 2f)
        assertTrue("avatarY=$avatarCenterY category=$category", avatarCenterY < category.top.value)
        assertTrue("category=$category title=$title", category.top >= title.bottom)
        assertTrue("tag=$tag category=$category", tag.top >= category.bottom)
        assertTrue("viewers=$viewers tag=$tag", viewers.left > tag.right)
        assertTrue("viewers=$viewers tag=$tag", abs(viewers.bottom.value - tag.bottom.value) <= 6f)
    }

    @Test
    fun `counters wrap below full tags and share the category row without tags`() {
        val viewersText = NumberFormat.getIntegerInstance().format(2838)
        val wideTag = "Tag".repeat(32)
        var tags by mutableStateOf(listOf("English", wideTag))
        compose.setContent {
            Box(Modifier.width(200.dp)) {
                TestHeader(profile = BASE_PROFILE.copy(tags = tags))
            }
        }

        val lastTag = boundsOfText(wideTag)
        val wrappedViewers = boundsOfText(viewersText)
        assertTrue("viewers=$wrappedViewers lastTag=$lastTag", wrappedViewers.top >= lastTag.bottom)

        compose.runOnIdle { tags = emptyList() }
        val category = boundsOfText(BASE_PROFILE.categoryName.orEmpty())
        val inlineViewers = boundsOfText(viewersText)
        assertTrue("viewers=$inlineViewers category=$category", inlineViewers.left > category.right)
        assertTrue(
            "viewers=$inlineViewers category=$category",
            abs(inlineViewers.bottom.value - category.bottom.value) <= 6f,
        )
    }

    @Test
    fun `the subscribe star reflects subscription status and hides when unavailable`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val subscribeLabel = app.getString(R.string.channel_subscribe)
        var status by mutableStateOf(ChannelSubscriptionStatus.Unavailable)
        var clicks = 0
        compose.setContent {
            Box(Modifier.width(360.dp)) {
                TestHeader(
                    profile = BASE_PROFILE,
                    subscriptionStatus = status,
                    onSubscribeClick = { clicks++ },
                )
            }
        }

        compose.onNodeWithContentDescription(subscribeLabel).assertDoesNotExist()
        compose.runOnIdle { status = ChannelSubscriptionStatus.OwnChannel }
        compose.onNodeWithContentDescription(subscribeLabel).assertDoesNotExist()

        compose.runOnIdle { status = ChannelSubscriptionStatus.NotSubscribed }
        compose.onNodeWithContentDescription(subscribeLabel)
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    app.getString(R.string.channel_not_subscribed),
                ),
            )
            .performClick()
        assertEquals(1, clicks)

        compose.runOnIdle { status = ChannelSubscriptionStatus.Subscribed }
        compose.onNodeWithContentDescription(subscribeLabel).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                app.getString(R.string.channel_subscribed),
            ),
        )
    }
}
