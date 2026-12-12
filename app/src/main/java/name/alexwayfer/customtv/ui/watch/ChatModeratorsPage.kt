package name.alexwayfer.customtv.ui.watch

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.ChatModerator
import name.alexwayfer.customtv.data.ChatModeratorsRepository
import name.alexwayfer.customtv.data.ChatModeratorsSnapshot
import name.alexwayfer.customtv.ui.rememberHeldWhileLoading
import name.alexwayfer.customtv.ui.components.NoSheetWindowDim
import name.alexwayfer.customtv.ui.components.TextButton
import name.alexwayfer.customtv.ui.components.rememberModalSheetState
import name.alexwayfer.customtv.ui.theme.TwitchPurple
import name.alexwayfer.customtv.ui.theme.TwitchTextSecondary

private sealed interface ModeratorsLoad {
    data object Loading : ModeratorsLoad
    data object Failed : ModeratorsLoad
    data class Loaded(val snapshot: ChatModeratorsSnapshot) : ModeratorsLoad
}

/** Preloads moderators when the stream opens so the chat menu shows their count immediately. */
@Composable
internal fun ChatModeratorsPreloadEffect(channelId: String?, channelLogin: String) {
    val twitch = experimentalLoginOffer() == ExperimentalLoginOffer.LoggedIn
    LaunchedEffect(channelId, channelLogin, twitch) {
        if (channelId == null) return@LaunchedEffect
        val cached = ChatModeratorsRepository.cached(channelId)
        if (cached == null || (twitch && !cached.fromTwitch)) {
            ChatModeratorsRepository.load(channelLogin, channelId, twitch)
        }
    }
}

/** The channel's moderators sheet, opened from the chat menu or `/mods`; it stops at the player. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatModeratorsSheet(
    channelLogin: String,
    channelId: String?,
    readableColors: Boolean,
    onMention: (ChatModerator) -> Unit,
    onDismiss: () -> Unit,
) {
    DismissWhenPlayerContentHidden(onDismiss)
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalSheetState()
    val scrollState = rememberScrollState()
    // A drag back up through the list stops at the top; closing the sheet takes a new drag.
    val overscroll = rememberOverscrollEffect()
    val stopAtTop = rememberStopAtScrollTop(scrollState, overscroll)
    val sheetInsets = chatSheetWindowInsets()
    val maxHeight = chatSheetContentMaxHeight(sheetInsets)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { sheetInsets },
    ) {
        NoSheetWindowDim()
        val sizeModifier = if (maxHeight != Dp.Unspecified && maxHeight > 0.dp) {
            Modifier.height(maxHeight)
        } else {
            Modifier
        }
        Column(modifier = sizeModifier) {
            Text(
                text = stringResource(R.string.chat_moderators),
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .nestedScroll(stopAtTop)
                    .verticalScroll(scrollState, overscrollEffect = overscroll)
                    .padding(bottom = 12.dp),
            ) {
                ChatModeratorsPage(
                    channelLogin = channelLogin,
                    channelId = channelId,
                    readableColors = readableColors,
                    onPick = { moderator ->
                        scope.launch {
                            sheetState.hide()
                            onMention(moderator)
                        }
                    },
                )
            }
        }
    }
}

/** Shows cached moderators immediately when available and refreshes them in the background. */
@Composable
private fun ChatModeratorsPage(
    channelLogin: String,
    channelId: String?,
    readableColors: Boolean,
    onPick: (ChatModerator) -> Unit,
) {
    val twitch = experimentalLoginOffer() == ExperimentalLoginOffer.LoggedIn
    val snapshots by ChatModeratorsRepository.snapshots.collectAsStateWithLifecycle()
    val cached = channelId?.let { snapshots[it] }
    var retry by remember { mutableStateOf(false) }
    var localLoad by remember(channelLogin, twitch) { mutableStateOf<ModeratorsLoad>(ModeratorsLoad.Loading) }
    LaunchedEffect(channelLogin, channelId, twitch, retry) {
        if (cached == null) localLoad = ModeratorsLoad.Loading
        val loaded = ChatModeratorsRepository.load(channelLogin, channelId, twitch)
        if (cached == null) {
            localLoad = if (loaded != null) ModeratorsLoad.Loaded(loaded) else ModeratorsLoad.Failed
        }
    }
    val effective = cached?.let(ModeratorsLoad::Loaded) ?: localLoad
    val shown = rememberHeldWhileLoading(effective, effective == ModeratorsLoad.Loading)
    AnimatedContent(
        targetState = shown,
        contentKey = { it::class },
        label = "chat moderators load",
    ) { state ->
        when (state) {
            ModeratorsLoad.Loading -> {
                val loading = stringResource(R.string.chat_moderators_loading)
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = TwitchPurple,
                        modifier = Modifier.semantics { contentDescription = loading },
                    )
                }
            }
            ModeratorsLoad.Failed -> Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.chat_moderators_failed), color = TwitchTextSecondary)
                TextButton(onClick = { retry = !retry }) { Text(stringResource(R.string.retry)) }
            }
            is ModeratorsLoad.Loaded -> Column {
                val snapshot = state.snapshot
                if (!snapshot.fromTwitch) {
                    Text(
                        stringResource(
                            if (twitch) R.string.chat_moderators_presence_failed else R.string.chat_moderators_public,
                        ),
                        color = TwitchTextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                ChatModeratorsContent(snapshot.moderators, snapshot.appearances, readableColors, onPick)
            }
        }
    }
}
