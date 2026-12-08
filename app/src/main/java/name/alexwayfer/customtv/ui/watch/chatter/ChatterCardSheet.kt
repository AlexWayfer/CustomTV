package name.alexwayfer.customtv.ui.watch.chatter

import name.alexwayfer.customtv.ui.watch.DismissWhenPlayerContentHidden
import name.alexwayfer.customtv.ui.watch.LocalOnChatMention
import name.alexwayfer.customtv.ui.watch.LocalOnChatPaste
import name.alexwayfer.customtv.ui.watch.LocalSheetKeyboard
import name.alexwayfer.customtv.ui.watch.OneShotRequest
import name.alexwayfer.customtv.ui.watch.OpenWhenPlayerContentShown
import name.alexwayfer.customtv.ui.watch.copyChatText
import name.alexwayfer.customtv.ui.watch.ffzModBadgeBackground

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.chat.AgeUnit
import name.alexwayfer.customtv.chat.CalendarAge
import name.alexwayfer.customtv.chat.ChatBadge
import name.alexwayfer.customtv.chat.ChatMessage
import name.alexwayfer.customtv.chat.ChatterFollow
import name.alexwayfer.customtv.chat.ChatterHistory
import name.alexwayfer.customtv.chat.ChatterSubscription
import name.alexwayfer.customtv.chat.chatterFactCopyText
import name.alexwayfer.customtv.chat.shownUnits
import name.alexwayfer.customtv.data.ChatterCardCache
import name.alexwayfer.customtv.data.LabeledChatter
import name.alexwayfer.customtv.ui.components.ChannelPreview
import name.alexwayfer.customtv.ui.components.NoSheetWindowDim
import name.alexwayfer.customtv.ui.components.rememberModalSheetState
import name.alexwayfer.customtv.ui.components.lateralTransform
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

internal data class ChatterCardRequest(
    val login: String,
    val displayName: String,
    val userId: String?,
    val badges: List<ChatBadge>,
    val badgeUrls: Map<String, String>,
    /** The message the card was opened from, for the moderator to delete. */
    val message: ChatMessage? = null,
    /** False for a chatter with no message to take [badges] from: the card loads them. */
    val badgesKnown: Boolean = true,
    /** The page the card opens at, such as the portrait that Back from the AI settings returns to. */
    val page: ChatterCardPage = ChatterCardPage.Profile,
)

internal class OwnChannelFollow(
    val userId: String?,
    val login: String,
    private val loadFollow: suspend (broadcasterId: String) -> ChatterFollow?,
) {
    suspend fun follow(broadcasterId: String): ChatterFollow? = loadFollow(broadcasterId)
}

internal val LocalOwnChannelFollow = compositionLocalOf<OwnChannelFollow?> { null }

/** The signed-in user's badges in this channel, such as a moderator's; null while unknown or in a recording. */
internal val LocalOwnChatBadges = compositionLocalOf<List<ChatBadge>?> { null }

internal val LocalOpenChatterCard = compositionLocalOf<((ChatterCardRequest) -> Unit)?> { null }

/** Login of the chatter whose card is currently open; null outside a chatter card. */
internal val LocalOpenChatterCardLogin = compositionLocalOf<String?> { null }

/** Opens a chatter's full channel profile; without one, the card's header is not a button. */
internal val LocalOpenChatterProfile = compositionLocalOf<((ChannelPreview) -> Unit)?> { null }

/** What the open chat's cards already loaded; without one, each card starts empty. */
internal val LocalChatterCardCache = staticCompositionLocalOf<ChatterCardCache?> { null }

@Composable
internal fun ChatterCardHost(
    selfLogin: String,
    chatterHistory: StateFlow<ChatterHistory>,
    fieldCardOpen: OneShotRequest<ChatterCardRequest>?,
    onReply: ((ChatMessage) -> Unit)?,
    /** A chat row; `onReply` is null where the row is not in this chat or the chat cannot reply. */
    renderMessage: @Composable (message: ChatMessage, onReply: ((ChatMessage) -> Unit)?) -> Unit,
    content: @Composable () -> Unit,
) {
    var backStack by remember { mutableStateOf<List<ChatterCardStackEntry>>(emptyList()) }
    val sheetKeyboard = LocalSheetKeyboard.current
    val mention = LocalOnChatMention.current
    OpenWhenPlayerContentShown(fieldCardOpen) { open ->
        sheetKeyboard.open { backStack = listOf(ChatterCardStackEntry(open)) }
    }
    CompositionLocalProvider(LocalOpenChatterCard provides { card ->
        sheetKeyboard.open { backStack = listOf(ChatterCardStackEntry(card)) }
    }) {
        content()
        backStack.lastOrNull()?.let { entry ->
            val onChatMention = mention?.let { mentionChatter ->
                { login: String, displayName: String ->
                    backStack = emptyList()
                    mentionChatter(login, displayName)
                }
            }
            val onChatPaste = LocalOnChatPaste.current?.let { pasteText ->
                { text: String ->
                    backStack = emptyList()
                    pasteText(text)
                }
            }
            CompositionLocalProvider(
                LocalOnChatMention provides onChatMention,
                LocalOnChatPaste provides onChatPaste,
            ) {
                ChatterCardSheet(
                    card = entry.card,
                    selfLogin = selfLogin,
                    chatterHistory = chatterHistory,
                    renderMessage = renderMessage,
                    onDismiss = {
                        backStack = emptyList()
                        sheetKeyboard.onDismiss()
                    },
                    // Not through onDismiss: the field takes the keyboard right away, so it is not hidden first.
                    onReply = onReply?.let { reply ->
                        { message: ChatMessage ->
                            backStack = emptyList()
                            reply(message)
                        }
                    },
                    onMention = onChatMention,
                    nav = entry.nav,
                    stackDepth = backStack.size,
                    onOpenCard = { nextCard -> backStack = backStack + ChatterCardStackEntry(nextCard) },
                    onPopCard = { backStack = backStack.dropLast(1) }.takeIf { backStack.size > 1 },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatterCardSheet(
    card: ChatterCardRequest,
    selfLogin: String,
    chatterHistory: StateFlow<ChatterHistory>,
    /** A chat row; `onReply` is null where the row is not in this chat or the chat cannot reply. */
    renderMessage: @Composable (message: ChatMessage, onReply: ((ChatMessage) -> Unit)?) -> Unit,
    onDismiss: () -> Unit,
    /** Closes the card and starts a reply to the message; null where the chat cannot reply. */
    onReply: ((ChatMessage) -> Unit)?,
    /** Closes the card and mentions the chatter in the draft; null where the chat has no field. */
    onMention: ((login: String, displayName: String) -> Unit)?,
    nav: ChatterCardNavigation = remember(card.login) { ChatterCardNavigation(card.page) },
    stackDepth: Int = 1,
    onOpenCard: ((ChatterCardRequest) -> Unit)? = null,
    onPopCard: (() -> Unit)? = null,
) {
    DismissWhenPlayerContentHidden(onDismiss)
    val sheetState = rememberModalSheetState()
    val sheetInsets = chatterCardSheetInsets()
    val nestedOpenChatterCard = onOpenCard ?: LocalOpenChatterCard.current
    val currentNav by rememberUpdatedState(nav)
    val currentOnPopCard by rememberUpdatedState(onPopCard)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val scope = rememberCoroutineScope()
    val hideSheet = remember(scope, sheetState) {
        var hiding = false
        {
            if (!hiding) {
                hiding = true
                scope.launch {
                    try {
                        sheetState.hide()
                        if (!sheetState.isVisible) currentOnDismiss()
                    } finally {
                        hiding = false
                    }
                }
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { sheetInsets.union(WindowInsets.ime.only(WindowInsetsSides.Bottom)) },
    ) {
        NoSheetWindowDim()
        BackHandler {
            when {
                currentNav.page != ChatterCardPage.Profile -> currentNav.back()
                currentOnPopCard != null -> currentOnPopCard?.invoke()
                else -> hideSheet()
            }
        }
        AnimatedContent(
            targetState = ChatterCardSheetSlot(card = card, nav = nav, depth = stackDepth),
            transitionSpec = { lateralTransform(forward = targetState.depth >= initialState.depth) },
            contentKey = { it.nav },
            label = "chatterCardStack",
        ) { slot ->
            ChatterCardSheetBody(
                card = slot.card,
                selfLogin = selfLogin,
                chatterHistory = chatterHistory,
                sheetState = sheetState,
                sheetInsets = sheetInsets,
                nav = slot.nav,
                openChatterCard = nestedOpenChatterCard,
                renderMessage = renderMessage,
                onDismiss = onDismiss, onReply = onReply, onMention = onMention,
            )
        }
    }
}

private data class ChatterCardSheetSlot(
    val card: ChatterCardRequest,
    val nav: ChatterCardNavigation,
    val depth: Int,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatterCardSheetBody(
    card: ChatterCardRequest,
    selfLogin: String,
    chatterHistory: StateFlow<ChatterHistory>,
    sheetState: SheetState,
    sheetInsets: WindowInsets,
    nav: ChatterCardNavigation,
    openChatterCard: ((ChatterCardRequest) -> Unit)?,
    renderMessage: @Composable (message: ChatMessage, onReply: ((ChatMessage) -> Unit)?) -> Unit,
    onDismiss: () -> Unit,
    onReply: ((ChatMessage) -> Unit)?,
    onMention: ((login: String, displayName: String) -> Unit)?,
) {
    val history by rememberChatterHistory(card.login, chatterHistory)
    val key = card.login.lowercase()
    val userMessages = history.messages[key].orEmpty()
    val userMentions = history.mentions[key].orEmpty()
    val load = rememberChatterCardLoad(card.login, card.userId)
    val chatter = chatterCardChatter(card, selfLogin, load.profile, userMessages, userMentions)
    val scroll = rememberChatterCardScroll()
    FollowChatterMessagesEnd(nav.page, scroll)
    val dismiss = rememberChatterCardDismiss(sheetState, chatter, onReply, onMention)
    val pageTransition = updateTransition(nav.page, label = "chatterCardPage")
    val contentMaxHeight = pageTransition.animateChatterCardContentMaxHeight(sheetInsets)
    // The other pages keep the chatter's banner folded on top, so their own titles need no name.
    val pinTarget = if (nav.page == ChatterCardPage.Profile) 0f else 1f
    val pin by animateFloatAsState(pinTarget, label = "chatterCardHeaderPin")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Label fields may use more room; other pages stop below the player.
            .chatterCardHeight(contentMaxHeight, sheetInsets),
    ) {
        ChatterCardSheetHeader(
            profile = load.profile,
            chatter = chatter,
            collapse = scroll.headerCollapse,
            pinProgress = { pin },
            onDismiss = onDismiss,
            onMention = dismiss.mention,
        )
        CompositionLocalProvider(
            LocalOpenChatterCard provides openChatterCard,
            LocalOnChatMention provides dismiss.messageMention,
            LocalOnChatPaste provides dismiss.paste,
        ) {
            // The recent messages and the logs pages come in from the end and go back the way they came.
            pageTransition.AnimatedContent(
                transitionSpec = { lateralTransform(forward = targetState != ChatterCardPage.Profile) },
                modifier = Modifier.weight(1f, fill = false),
            ) { shownPage ->
                ChatterCardPageContent(
                    page = shownPage,
                    card = card,
                    chatter = chatter,
                    load = load,
                    scroll = scroll,
                    nav = nav,
                    renderMessage = { renderMessage(it, dismiss.reply) },
                    renderLoggedMessage = { renderMessage(it, null) },
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

private class ChatterCardDismiss(
    val reply: ((ChatMessage) -> Unit)?,
    val mention: (() -> Unit)?,
    val messageMention: ((String, String) -> Unit)?,
    val paste: ((String) -> Unit)?,
)

/** Slides the sheet away, then runs the chosen exit once it is hidden. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberChatterCardDismiss(
    sheetState: SheetState,
    chatter: ChatterCardChatter,
    onReply: ((ChatMessage) -> Unit)?,
    onMention: ((login: String, displayName: String) -> Unit)?,
): ChatterCardDismiss {
    val scope = rememberCoroutineScope()
    val currentReply by rememberUpdatedState(onReply)
    val currentMention by rememberUpdatedState(onMention)
    val currentChatMention by rememberUpdatedState(LocalOnChatMention.current)
    val currentPaste by rememberUpdatedState(LocalOnChatPaste.current)
    val hideThen = remember(scope, sheetState) {
        var hiding = false
        { afterHidden: () -> Unit ->
            if (!hiding) {
                hiding = true
                scope.launch {
                    try {
                        sheetState.hide()
                        if (!sheetState.isVisible) afterHidden()
                    } finally {
                        hiding = false
                    }
                }
            }
        }
    }
    return ChatterCardDismiss(
        reply = onReply?.let { { message -> hideThen { currentReply?.invoke(message) } } },
        mention = onMention?.let {
            {
                val login = chatter.login
                val name = chatter.name
                hideThen { currentMention?.invoke(login, name) }
            }
        },
        messageMention = currentChatMention?.let {
            { login, displayName -> hideThen { currentChatMention?.invoke(login, displayName) } }
        },
        paste = currentPaste?.let {
            { text -> hideThen { currentPaste?.invoke(text) } }
        },
    )
}

/** One page of the card; the profile grows and shrinks smoothly as its facts load, and the sheet follows it. */
@Composable
private fun ChatterCardPageContent(
    page: ChatterCardPage,
    card: ChatterCardRequest,
    chatter: ChatterCardChatter,
    load: ChatterCardLoad,
    scroll: ChatterCardScroll,
    nav: ChatterCardNavigation,
    renderMessage: @Composable (ChatMessage) -> Unit,
    renderLoggedMessage: @Composable (ChatMessage) -> Unit,
    onDismiss: () -> Unit,
) {
    CompositionLocalProvider(LocalOpenChatterCardLogin provides card.login) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (page == ChatterCardPage.Profile) Modifier.animateContentSize() else Modifier),
        ) {
            when (page) {
                ChatterCardPage.ModLogs -> ChatterCardModLogsPage(
                    tools = chatter.modTools,
                    initialTab = nav.modLogsTab,
                    renderMessage = renderLoggedMessage,
                    onBack = nav::back,
                )
                ChatterCardPage.Labels -> chatter.userId?.let { id ->
                    ChatterCardLabelsPage(
                        chatter = LabeledChatter(id, chatter.login, chatter.name),
                        onBack = nav::back,
                        channel = LocalChatterCheckChannel.current,
                    )
                }
                ChatterCardPage.Portrait -> ChatterPortraitPageFor(card, chatter, load, onDismiss, onBack = nav::back)
                // Each page's header stays in place while the rest scrolls under it.
                ChatterCardPage.Messages -> ChatterMessagesPage(
                    title = stringResource(R.string.chatter_card_last_messages_count, chatter.messages.size),
                    messages = chatter.messages,
                    scroll = scroll.messages,
                    renderMessage = renderMessage,
                    onBack = nav::back,
                )
                ChatterCardPage.Mentions -> ChatterMessagesPage(
                    title = chatterMentionsTitle(chatter.mentions.size),
                    messages = chatter.mentions,
                    scroll = scroll.mentions,
                    renderMessage = renderMessage,
                    onBack = nav::back,
                )
                ChatterCardPage.Profile -> ChatterProfilePage(chatter, load, scroll, nav, renderMessage, onDismiss)
            }
        }
    }
}

@Composable
internal fun ChatterCardFact(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    copyable: Boolean = false,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val copyLabel = stringResource(R.string.chat_copy)
    val copy = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        context.copyChatText(chatterFactCopyText(title, supporting))
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (copyable) {
                    Modifier
                        .pointerInput(title, supporting) { detectTapGestures(onLongPress = { copy() }) }
                        .semantics(mergeDescendants = true) {
                            onLongClick(label = copyLabel) {
                                copy()
                                true
                            }
                        }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
        )
        Column {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun ChatterCardIconRow(image: Any?, title: String, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = image,
            contentDescription = null,
            modifier = Modifier.size(24.dp).ffzModBadgeBackground(image),
            contentScale = ContentScale.Fit,
        )
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
internal fun subscriptionLabel(subscription: ChatterSubscription): String = when {
    subscription.founder && subscription.months != null ->
        pluralStringResource(
            R.plurals.chatter_card_founder_months,
            subscription.months,
            subscription.months,
        )
    subscription.founder -> stringResource(R.string.chatter_card_founder)
    subscription.months != null ->
        pluralStringResource(
            R.plurals.chatter_card_subscribed_months,
            subscription.months,
            subscription.months,
        )
    else -> stringResource(R.string.chatter_card_subscribed)
}

/** A fact row whose text is still loading: its icon holds the place, and a spinner stands for the text. */
@Composable
internal fun ChatterCardLoadingFact(icon: ImageVector, description: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(24.dp))
        CircularProgressIndicator(
            modifier = Modifier
                .size(20.dp)
                .semantics { contentDescription = description },
            strokeWidth = 2.dp,
        )
    }
}

@Composable
internal fun calendarAgeText(age: CalendarAge): String {
    val resources = LocalResources.current
    return age.shownUnits().joinToString(" ") { [unit, count] ->
        val plural = when (unit) {
            AgeUnit.Years -> R.plurals.chatter_card_age_years
            AgeUnit.Months -> R.plurals.chatter_card_age_months
            AgeUnit.Days -> R.plurals.chatter_card_age_days
            AgeUnit.Hours -> R.plurals.chatter_card_age_hours
            AgeUnit.Minutes -> R.plurals.chatter_card_age_minutes
        }
        resources.getQuantityString(plural, count.toInt(), count.toInt())
    }
}

internal fun formatChatterCreatedDate(millis: Long): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        .withLocale(Locale.getDefault())
        .format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
