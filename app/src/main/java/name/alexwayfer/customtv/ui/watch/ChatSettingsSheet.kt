package name.alexwayfer.customtv.ui.watch

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.chat.MAX_CHAT_TEXT_SIZE
import name.alexwayfer.customtv.ui.watch.composer.BadgeSettingsShortcut
import name.alexwayfer.customtv.ui.watch.composer.StreamHideToggle
import name.alexwayfer.customtv.ui.watch.drops.ChatMenuIconDot
import name.alexwayfer.customtv.chat.MIN_CHAT_TEXT_SIZE
import name.alexwayfer.customtv.chat.chatTextSizeFromStored
import name.alexwayfer.customtv.data.BADGE_LIMIT_ALL
import name.alexwayfer.customtv.data.ChatModerator
import name.alexwayfer.customtv.data.badgeLimitFromStored
import name.alexwayfer.customtv.ui.components.NoSheetWindowDim
import name.alexwayfer.customtv.ui.components.rememberModalSheetState
import name.alexwayfer.customtv.ui.settings.SettingsStepSlider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatSettingsSheet(
    channelLogin: String,
    channelId: String?,
    /** Null over a recording's or a clip's replayed chat: the site and the experimental login are for the live one. */
    browserSheetHeightPx: (() -> Int)?,
    readableColors: Boolean,
    timestamps: Boolean,
    textSize: Int,
    smoothChatScroll: Boolean,
    onReadableColorsChange: (Boolean) -> Unit,
    onTimestampsChange: (Boolean) -> Unit,
    onTextSizeChange: (Int) -> Unit,
    onSmoothChatScrollChange: (Boolean) -> Unit,
    onRefreshEmotes: () -> Job,
    onRefreshLabels: () -> Job,
    /** Null when logged out: there is no own profile to show. */
    onOpenOwnProfile: (() -> Unit)?,
    /** Null when the channel has no rules to show. */
    onViewChatRules: (() -> Unit)?,
    /** Null over replayed chat, which has no composer to mention a moderator in. */
    onMentionModerator: ((ChatModerator) -> Unit)?,
    onDismiss: () -> Unit,
    /** `/mods` opens the moderators page directly, with Back leading to the menu rows. */
    atModerators: Boolean = false,
    /** The Hide stream switch over the live stream; none over a replayed chat. */
    streamHide: StreamHideToggle? = null,
    /** The viewer whose Twitch chat identity can be edited, in live chat. */
    identityUserId: String? = null,
    /** The page the menu opens at instead of its rows, such as the chat modes. */
    initialSubpage: ChatMenuSubpage? = null,
    /**
     * The menu's first rows, such as Send a donation and Open MemeAlerts, given a way to open a page of the menu;
     * none over a replayed chat.
     */
    firstRow: @Composable (openSubpage: (ChatMenuSubpage) -> Unit) -> Unit = {},
    /** Opens the channel's gift subscription page; null when the channel has no subscriptions or in replayed chat. */
    onGiftSubscribe: (() -> Unit)? = null,
    /** The chat modes' row under the chat rules, for the streamer and moderators; none over a replayed chat. */
    modesRow: @Composable (openSubpage: (ChatMenuSubpage) -> Unit) -> Unit = {},
    /** The current channel's Drops campaigns, given a way to close the menu before opening their sheet. */
    dropsRow: @Composable (hideThen: (() -> Unit) -> Unit) -> Unit = {},
    /** The chat recap's row, given a way to close the sheet before its action; none over a replayed chat. */
    recapRow: @Composable (hideThen: (() -> Unit) -> Unit) -> Unit = {},
    /** The Badges by the name row and its current limit; null where the menu has no such row. */
    badgeSettings: BadgeSettingsShortcut? = null,
) {
    DismissWhenPlayerContentHidden(onDismiss)
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalSheetState()
    val hideThen: (() -> Unit) -> Unit = { action ->
        scope.launch {
            sheetState.hide()
            action()
        }
    }
    val modsPage = rememberChatModeratorsSubpage(channelLogin, channelId, readableColors, hideThen, onMentionModerator)
    val identityPage = rememberChatIdentityPage(identityUserId, channelId, readableColors)
    val scrollState = rememberScrollState()
    // A drag back up through the settings stops at the top; closing the sheet takes a new drag.
    val overscroll = rememberOverscrollEffect()
    val stopAtTop = rememberStopAtScrollTop(scrollState, overscroll)
    val sheetInsets = chatSheetWindowInsets()
    // The sheet stops at the player, so the stream stays in sight.
    val maxHeight = chatSheetContentMaxHeight(sheetInsets)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, contentWindowInsets = { sheetInsets }) {
        NoSheetWindowDim()
        ChatMenuPages(maxHeight, if (atModerators) modsPage else initialSubpage) { openSubpage ->
            Column(
                modifier = Modifier
                    .heightIn(max = maxHeight)
                    .nestedScroll(stopAtTop)
                    .verticalScroll(scrollState, overscrollEffect = overscroll)
                    .padding(bottom = 12.dp),
            ) {
                dropsRow(hideThen)
                firstRow(openSubpage)
                GiftSubscribeRow(onGiftSubscribe)
                ChatBrowserRows(
                    channelLogin = channelLogin,
                    browserSheetHeightPx = browserSheetHeightPx,
                    loggedIn = onOpenOwnProfile != null,
                    onExperimentalLogin = { hideThen(onDismiss) },
                )
                val openModerators = onMentionModerator?.let { { openSubpage(modsPage) } }
                val openIdentity = identityPage?.let { page -> { openSubpage(page()) } }
                ChatProfileAndRulesRows(onOpenOwnProfile, openIdentity, onViewChatRules, openModerators, hideThen)
                modesRow(openSubpage)
                recapRow(hideThen)
                streamHide?.let { toggle -> StreamHideRow(toggle) }
                ChatLookToggles(readableColors, timestamps, onReadableColorsChange, onTimestampsChange)
                badgeSettings?.let { shortcut -> BadgeSettingsRow(shortcut) }
                ChatTextSizeSlider(textSize, onTextSizeChange)
                SmoothChatScrollSettings(enabled = smoothChatScroll, onChange = onSmoothChatScrollChange)
                RefreshEmotesRow(
                    scope = scope,
                    refresh = { listOf(onRefreshEmotes(), onRefreshLabels()) },
                    onRefreshed = {
                        sheetState.hide()
                        onDismiss()
                    },
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.GiftSubscribeRow(onGiftSubscribe: (() -> Unit)?) {
    AnimatedVisibility(
        visible = onGiftSubscribe != null,
        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
    ) {
        ChatSettingsRow(
            label = stringResource(R.string.gift_subscription),
            icon = painterResource(R.drawable.ic_card_giftcard),
            modifier = Modifier.clickable(role = Role.Button) { onGiftSubscribe?.invoke() },
        )
    }
}

@Composable
private fun ChatTextSizeSlider(textSize: Int, onTextSizeChange: (Int) -> Unit) {
    SettingsStepSlider(
        title = stringResource(R.string.chat_text_size),
        icon = painterResource(R.drawable.ic_format_size),
        valueText = { it.toString() },
        value = textSize,
        valueRange = MIN_CHAT_TEXT_SIZE.toFloat()..MAX_CHAT_TEXT_SIZE.toFloat(),
        steps = MAX_CHAT_TEXT_SIZE - MIN_CHAT_TEXT_SIZE - 1,
        resolve = ::chatTextSizeFromStored,
        onChange = onTextSizeChange,
        onPreview = {},
    )
}

/** Opens the settings of how many badges by a chatter's name show and which ones stay. */
@Composable
private fun BadgeSettingsRow(shortcut: BadgeSettingsShortcut) {
    val value = if (shortcut.limit == BADGE_LIMIT_ALL) {
        stringResource(R.string.chat_badge_limit_all)
    } else {
        badgeLimitFromStored(shortcut.limit).toString()
    }
    ChatSettingsRow(
        label = stringResource(R.string.chat_badges_section),
        icon = painterResource(R.drawable.ic_label),
        modifier = Modifier.clickable(role = Role.Button, onClick = shortcut.onOpen),
        trailing = {
            Text(
                text = value,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        },
    )
}

/** Hides the stream and leaves the chat, as a drag up on the stream info does; switched off, brings it back. */
@Composable
private fun StreamHideRow(toggle: StreamHideToggle) {
    ChatSettingsToggle(
        label = stringResource(R.string.hide_stream),
        icon = painterResource(R.drawable.ic_visibility_off),
        checked = toggle.hidden,
        onCheckedChange = toggle.onChange,
    )
}

@Composable
private fun ChatLookToggles(
    readableColors: Boolean,
    timestamps: Boolean,
    onReadableColorsChange: (Boolean) -> Unit,
    onTimestampsChange: (Boolean) -> Unit,
) {
    ChatSettingsToggle(
        label = stringResource(R.string.readable_colors),
        icon = painterResource(R.drawable.ic_contrast),
        checked = readableColors,
        onCheckedChange = onReadableColorsChange,
    )
    ChatSettingsToggle(
        label = stringResource(R.string.timestamps),
        icon = painterResource(R.drawable.ic_schedule),
        checked = timestamps,
        onCheckedChange = onTimestampsChange,
    )
}

/** Your profile and chat identity, followed by the moderators and the chat rules. */
@Composable
private fun ChatProfileAndRulesRows(
    onOpenOwnProfile: (() -> Unit)?,
    onOpenChatIdentity: (() -> Unit)?,
    onViewChatRules: (() -> Unit)?,
    onOpenModerators: (() -> Unit)?,
    hideThen: (() -> Unit) -> Unit,
) {
    onOpenOwnProfile?.let { open ->
        ChatSettingsRow(
            label = stringResource(R.string.chat_own_profile),
            icon = rememberVectorPainter(Icons.Outlined.Person),
            modifier = Modifier.clickable { hideThen(open) },
        )
    }
    ChatIdentityRow(onOpenChatIdentity)
    onOpenModerators?.let { open ->
        ChatSettingsRow(
            label = stringResource(R.string.chat_moderators),
            icon = painterResource(R.drawable.ic_groups_outline),
            modifier = Modifier.clickable(role = Role.Button, onClick = open),
        )
    }
    onViewChatRules?.let { view ->
        ChatSettingsRow(
            label = stringResource(R.string.view_chat_rules),
            icon = painterResource(R.drawable.ic_gavel),
            modifier = Modifier.clickable { hideThen(view) },
        )
    }
}

/** Open chat in browser, or the offer of the experimental login that replaces it. */
@Composable
private fun ColumnScope.ChatBrowserRows(
    channelLogin: String,
    browserSheetHeightPx: (() -> Int)?,
    loggedIn: Boolean,
    onExperimentalLogin: () -> Unit,
) {
    val context = LocalContext.current
    val browserRows = chatBrowserRows(
        experimentalLoginOffer(),
        loggedIn = loggedIn,
        liveChat = browserSheetHeightPx != null,
    )
    AnimatedVisibility(
        visible = browserRows.openInBrowser,
        enter = expandVertically(),
        exit = shrinkVertically(),
    ) {
        ChatSettingsRow(
            label = stringResource(R.string.open_chat_in_browser),
            icon = painterResource(R.drawable.ic_open_in_new),
            supportingText = stringResource(R.string.open_chat_in_browser_hint),
            modifier = Modifier.clickable {
                browserSheetHeightPx?.let { openTwitchChatInBrowser(context, channelLogin, it()) }
            },
        )
    }
    AnimatedVisibility(
        visible = browserRows.experimentalLogin,
        enter = expandVertically(),
        exit = shrinkVertically(),
    ) {
        ExperimentalLoginChatRow(onClick = onExperimentalLogin)
    }
}

/** Reloads the emotes and chatter labels, then closes the sheet; a second tap while it runs does nothing. */
@Composable
private fun RefreshEmotesRow(scope: CoroutineScope, refresh: () -> List<Job>, onRefreshed: suspend () -> Unit) {
    var refreshing by remember { mutableStateOf(false) }
    ChatSettingsRow(
        label = stringResource(R.string.refresh_emotes_and_labels),
        icon = rememberVectorPainter(Icons.Outlined.Refresh),
        modifier = Modifier.clickable {
            if (!refreshing) {
                refreshing = true
                scope.launch {
                    try {
                        refresh().joinAll()
                    } finally {
                        if (isActive) onRefreshed()
                    }
                }
            }
        },
        trailing = {
            AnimatedVisibility(
                visible = refreshing,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        },
    )
}

@Composable
internal fun ChatSettingsToggle(
    label: String,
    icon: Painter,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ChatSettingsRow(
        label = label,
        icon = icon,
        modifier = Modifier.toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = null,
            )
        },
    )
}

/** A row of the chat menu, with an [icon] for what it does, so the rows are told apart at a glance. */
@Composable
internal fun ChatSettingsRow(
    label: String,
    icon: Painter,
    modifier: Modifier,
    supportingText: String? = null,
    showIconDot: Boolean = false,
    trailing: @Composable (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(modifier),
    ) {
        ListItem(
            content = { Text(label) },
            leadingContent = {
                Box {
                    Icon(icon, contentDescription = null)
                    ChatMenuIconDot(showIconDot)
                }
            },
            supportingContent = supportingText?.let { text -> { Text(text) } },
            trailingContent = trailing,
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}
