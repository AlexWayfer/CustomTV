package name.alexwayfer.customtv.ui.watch

import android.content.Context
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.chat.ChatViewModel
import name.alexwayfer.customtv.chat.SubForChatMode
import name.alexwayfer.customtv.chat.TwitchPlaqueAction
import name.alexwayfer.customtv.chat.giftSubscribeAction
import name.alexwayfer.customtv.chat.subscribersPlaqueAction
import name.alexwayfer.customtv.data.ChannelProfile
import name.alexwayfer.customtv.data.ChannelSubscriptionStatus
import name.alexwayfer.customtv.data.SessionChannelSubscriptions
import name.alexwayfer.customtv.data.TwitchEmoteCatalogRepository
import name.alexwayfer.customtv.data.channelSubscriptionNeedsRequest
import name.alexwayfer.customtv.data.channelSubscriptionStatus
import name.alexwayfer.customtv.data.isOwnChannel
import name.alexwayfer.customtv.data.messageGrantsOwnSubscription
import name.alexwayfer.customtv.data.starShowsSubscribed
import name.alexwayfer.customtv.data.subscriptionAfterRead
import name.alexwayfer.customtv.data.subscriptionForChatMode
import name.alexwayfer.customtv.data.subscriptionUnlockedInSession
import name.alexwayfer.customtv.ui.theme.TwitchPurple

/**
 * The viewer's paid subscription to the open channel, shared by the header's star and the subscribers-only chat
 * plaque. [unlockGeneration] advances when a subscription starts during the session so badges reload.
 */
internal class ChannelSubscription(
    val status: ChannelSubscriptionStatus,
    val forChatMode: SubForChatMode,
    val unlockGeneration: Int,
    val onBrowserHidden: () -> Unit,
)

private class SubscriptionReadTracker {
    var inFlight: Boolean = false
}

@Composable
internal fun rememberChannelSubscription(
    channel: String,
    profile: ChannelProfile,
    chatViewModel: ChatViewModel,
    account: WatchAccount,
): ChannelSubscription {
    val roomModes by chatViewModel.roomModes.collectAsStateWithLifecycle()
    val id = profile.id?.trim().orEmpty()
    val userId = account.userId?.trim().orEmpty()
    var checked by remember(channel, userId, account.signedIn) {
        mutableStateOf<SubForChatMode>(SubForChatMode.Unknown)
    }
    val known = if (checked != SubForChatMode.Unknown) checked else SessionChannelSubscriptions.get(userId, id)
    val emoteSubscribed = rememberEmoteSubscribed(userId, id)
    var unlockGeneration by remember(channel, userId) { mutableIntStateOf(0) }
    val refreshes = remember(channel, id, userId, account.signedIn) { Channel<Unit>(Channel.CONFLATED) }
    val tracker = remember(channel, id, userId, account.signedIn) { SubscriptionReadTracker() }
    fun requestOnReturn() {
        if (!tracker.inFlight) refreshes.trySend(Unit)
    }
    ObserveReturnFromOutside(::requestOnReturn)
    val needsRequest = channelSubscriptionNeedsRequest(
        canSubscribe = profile.canSubscribe,
        subscribersOnly = roomModes.subscribersOnly,
        signedIn = account.signedIn,
        channelId = id,
        ownUserId = userId,
    )
    ChannelSubscriptionReadEffects(
        channel = channel,
        channelId = id,
        userId = userId,
        needsRequest = needsRequest,
        chatViewModel = chatViewModel,
        account = account,
        refreshes = refreshes,
        tracker = tracker,
        currentChecked = { known },
        onUpdate = { next, unlocked ->
            if (unlocked) unlockGeneration++
            SessionChannelSubscriptions.put(userId, id, next)
            checked = next
        },
    )
    SubscriptionEventsEffect(
        channelId = id,
        userId = userId,
        onSubscriptionChanged = { refreshes.trySend(Unit) },
    )
    val ownsChannel = account.login.equals(channel, ignoreCase = true) || isOwnChannel(id, userId)
    val subscribed = starShowsSubscribed(account.signedIn, known, emoteSubscribed)
    return ChannelSubscription(
        status = channelSubscriptionStatus(profile.canSubscribe, id, userId, subscribed),
        forChatMode = subscriptionForChatMode(account.signedIn, ownsChannel, known),
        unlockGeneration = unlockGeneration,
        onBrowserHidden = ::requestOnReturn,
    )
}

@Composable
private fun rememberEmoteSubscribed(userId: String, channelId: String): Boolean {
    val generation by TwitchEmoteCatalogRepository.userGeneration.collectAsStateWithLifecycle()
    return remember(userId, channelId, generation) {
        channelId.isNotEmpty() && channelId in TwitchEmoteCatalogRepository.subscribedChannelIds(userId)
    }
}

@Composable
private fun ObserveReturnFromOutside(onReturn: () -> Unit) {
    val currentOnReturn = rememberUpdatedState(onReturn)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var paused = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> paused = true
                Lifecycle.Event.ON_RESUME -> if (paused) {
                    paused = false
                    currentOnReturn.value()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

@Composable
private fun ChannelSubscriptionReadEffects(
    channel: String,
    channelId: String,
    userId: String,
    needsRequest: Boolean,
    chatViewModel: ChatViewModel,
    account: WatchAccount,
    refreshes: Channel<Unit>,
    tracker: SubscriptionReadTracker,
    currentChecked: () -> SubForChatMode,
    onUpdate: (next: SubForChatMode, unlocked: Boolean) -> Unit,
) {
    val readSubscriptionState = rememberUpdatedState(account.readOwnSubscription)
    val refreshEmotesState = rememberUpdatedState(account.refreshOwnEmotes)
    val checkedState = rememberUpdatedState(currentChecked)
    val updateState = rememberUpdatedState(onUpdate)
    LaunchedEffect(channelId, userId, needsRequest) {
        if (!needsRequest) return@LaunchedEffect
        refreshes.tryReceive()
        while (true) {
            tracker.inFlight = true
            val read = try {
                readSubscriptionState.value(channelId)
            } finally {
                tracker.inFlight = false
            }
            val current = checkedState.value()
            val next = subscriptionAfterRead(current, read)
            val unlocked = subscriptionUnlockedInSession(current, next)
            if (unlocked) launch { refreshEmotesState.value() }
            updateState.value(next, unlocked)
            refreshes.receive()
        }
    }
    LaunchedEffect(chatViewModel, channel, userId) {
        if (userId.isEmpty()) return@LaunchedEffect
        chatViewModel.liveIrcMessages.collect { message ->
            if (!messageGrantsOwnSubscription(message, userId)) return@collect
            val unlocked = subscriptionUnlockedInSession(checkedState.value(), SubForChatMode.Subscribed, true)
            if (unlocked) this@LaunchedEffect.launch { refreshEmotesState.value() }
            updateState.value(SubForChatMode.Subscribed, unlocked)
        }
    }
}

/** Opens `twitch.tv/subs/<channel>` in a Custom Tab sheet, or starts Log in when the viewer is logged out. */
internal fun openChannelSubscribe(
    context: Context,
    channel: String,
    account: WatchAccount,
    sheetHeightPx: Int,
    onBrowserHidden: () -> Unit,
) {
    openChannelSubscribeAction(
        context = context,
        action = subscribersPlaqueAction(account.signedIn, channel),
        account = account,
        sheetHeightPx = sheetHeightPx,
        onBrowserHidden = onBrowserHidden,
    )
}

/** Opens `twitch.tv/subs/<channel>?gift=true` in a Custom Tab sheet, or starts Log in when the viewer is logged out. */
internal fun openChannelGiftSubscribe(
    context: Context,
    channel: String,
    account: WatchAccount,
    sheetHeightPx: Int,
    onBrowserHidden: () -> Unit,
) {
    openChannelSubscribeAction(
        context = context,
        action = giftSubscribeAction(account.signedIn, channel),
        account = account,
        sheetHeightPx = sheetHeightPx,
        onBrowserHidden = onBrowserHidden,
    )
}

private fun openChannelSubscribeAction(
    context: Context,
    action: TwitchPlaqueAction,
    account: WatchAccount,
    sheetHeightPx: Int,
    onBrowserHidden: () -> Unit,
) {
    when (action) {
        TwitchPlaqueAction.LogIn -> account.onLogIn()
        is TwitchPlaqueAction.Open -> openTwitchPageInBrowser(
            context = context,
            url = action.url,
            sheetHeightPx = sheetHeightPx,
            onVisibleChanged = { shown -> if (!shown) onBrowserHidden() },
        )
    }
}

private const val SUBSCRIBE_STAR_START_SCALE = 0.8f

private val SubscribeStarSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMedium,
)

/** The star beside the channel's follow buttons: outlined while not subscribed, filled while subscribed. */
@Composable
internal fun SubscribeButton(subscribed: Boolean, onClick: () -> Unit) {
    val starScale by animateFloatAsState(
        targetValue = if (subscribed) 1f else SUBSCRIBE_STAR_START_SCALE,
        animationSpec = SubscribeStarSpring,
        label = "channelSubscribeStarScale",
    )
    val stateText = stringResource(if (subscribed) R.string.channel_subscribed else R.string.channel_not_subscribed)
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(FollowButtonSize)
            .semantics { stateDescription = stateText },
    ) {
        Crossfade(targetState = subscribed, label = "channelSubscribeStar") { shownSubscribed ->
            val description = stringResource(R.string.channel_subscribe)
            val iconModifier = Modifier.graphicsLayer {
                val scale = if (shownSubscribed) starScale else 1f
                scaleX = scale
                scaleY = scale
            }
            if (shownSubscribed) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = description,
                    tint = TwitchPurple,
                    modifier = iconModifier,
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_star_outline),
                    contentDescription = description,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = iconModifier,
                )
            }
        }
    }
}
