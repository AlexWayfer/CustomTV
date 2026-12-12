package name.alexwayfer.customtv.ui.watch.composer

import name.alexwayfer.customtv.ui.watch.ChatModesSheet
import name.alexwayfer.customtv.ui.watch.ChatRecapSheet
import name.alexwayfer.customtv.ui.watch.ChatRulesSheet
import name.alexwayfer.customtv.ui.watch.DismissWhenPlayerContentHidden
import name.alexwayfer.customtv.ui.watch.LocalImeDismissFocus
import name.alexwayfer.customtv.ui.watch.LocalSheetKeyboard
import name.alexwayfer.customtv.ui.watch.OpenWhenPlayerContentShown
import name.alexwayfer.customtv.ui.watch.askForFieldAfterWindowFocus
import name.alexwayfer.customtv.ui.watch.blockClicks
import name.alexwayfer.customtv.ui.watch.chatFieldSideButtons
import name.alexwayfer.customtv.ui.watch.player.chatInputBarAlpha
import name.alexwayfer.customtv.ui.watch.chatTextToSubmit
import name.alexwayfer.customtv.ui.watch.draftWithShared
import name.alexwayfer.customtv.ui.watch.openTwitchChatInBrowser
import name.alexwayfer.customtv.ui.watch.rememberChatRulesGate
import name.alexwayfer.customtv.ui.watch.rememberKeyboardHeight

import name.alexwayfer.customtv.ui.watch.emotes.EmotePickerCatalog
import name.alexwayfer.customtv.ui.watch.emotes.EmotePickerPanel

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.drop
import name.alexwayfer.customtv.chat.sectionsWithFrequentlyUsed
import name.alexwayfer.customtv.chat.EmoteUse
import name.alexwayfer.customtv.data.ChatSendError
import name.alexwayfer.customtv.data.ChatSettings
import name.alexwayfer.customtv.data.chatRulesFingerprint
import name.alexwayfer.customtv.ui.components.rememberLastNonNull
import name.alexwayfer.customtv.ui.theme.appColors

/** The input row's side padding: narrow at the end, where the end button's own padding makes up the rest. */
internal val CHAT_FIELD_START_PADDING = 10.dp
internal val CHAT_FIELD_END_PADDING = 2.dp

@Composable
internal fun ChatInputBar(
    channel: ChatInputChannel,
    user: ChatInputUser,
    compose: ChatCompose,
    menu: ChatMenu,
    bar: ChatInputBarLook,
    sendMessage: ChatMessageSender = rememberChatMessageSender(channel, user),
) {
    val composer = remember(channel.login, user.userId) { ChatComposerState() }
    val field = rememberChatFieldState()
    val scope = rememberCoroutineScope()
    val keyboardHeight = rememberKeyboardHeight()
    val panel = chatComposerPanel(composer, keyboardHeight)
    val rulesGate = rememberChatRulesGate(channel.broadcasterId)
    val rulesFingerprint = remember(channel.rules) { channel.rules?.let(::chatRulesFingerprint) }
    val warningGate = rememberChatWarningGate(channel.broadcasterId, user.userId)
    val timeouts by channel.timeouts.state.collectAsStateWithLifecycle()
    val timeoutSeconds = rememberChatTimeoutSeconds(
        timeouts.deadline(channel.login, user.userId),
        channel.timeouts.nowMillis,
    )
    val input = ChatInput(
        channel = channel,
        user = user,
        compose = compose,
        menu = menu,
        bar = bar,
        rulesGate = rulesGate,
        rulesFingerprint = rulesFingerprint,
        rulesNeedConfirmation = rulesGate.needsConfirmation(user.canSend, channel.rules, rulesFingerprint),
        warningGate = warningGate,
        warned = warningGate.warning != null,
        timeoutSeconds = timeoutSeconds,
        timeoutAccess = chatTimeoutAccess(timeoutSeconds, composer.timeoutUnresolved),
        timeoutLookup = rememberChatTimeoutLookup(channel.broadcasterId, user.userId.takeIf { user.canSend }),
        imeOpen = panel.imeOpen,
        keyboard = LocalSoftwareKeyboardController.current,
        focusManager = LocalFocusManager.current,
        sheetKeyboard = LocalSheetKeyboard.current,
        imeDismissFocus = LocalImeDismissFocus.current,
        keyboardHeight = keyboardHeight,
        sendMessage = sendMessage,
    )
    val current = rememberUpdatedState(input)
    val actions = remember(composer) { ChatInputActions(composer, field, ChatDraftEditor(current), scope, current) }
    CheckChatTimeoutOnOpen(input)
    ChatComposerEffects(input, composer, field, panel)
    ChatComposerRestrictionEffect(input, composer)
    ChatFieldRequestEffects(input, composer, actions)
    ChatInputBarBody(input, composer, field, panel, actions)
    if (composer.rulesOpen) ChatInputRulesSheet(input, actions, onDismiss = { composer.rulesOpen = false })
    key(channel.login) { ChatInputMenuSheet(input, composer, field) }
    if (composer.moderatorsOpen) ChatInputModeratorsSheet(input, composer)
    if (composer.modesOpen) {
        ChatModesSheet(input.channel.roomModes) {
            composer.modesOpen = false
            input.sheetKeyboard.onDismiss()
        }
    }
    OpenWhenPlayerContentShown(menu.recap?.reopen) { composer.recapOpen = true }
    if (composer.recapOpen) ChatInputRecapSheet(input, composer)
}

/** How the picker, the keyboard, and a warning hand the room under the field to one another. */
@Composable
private fun ChatComposerEffects(
    input: ChatInput,
    composer: ChatComposerState,
    field: ChatFieldState,
    panel: ChatComposerPanel,
) {
    LaunchedEffect(field.presses) {
        field.presses.interactions.collect { interaction ->
            if (interaction is PressInteraction.Press && composer.pickerOpen) {
                // The tap brings the keyboard up in the picker's place.
                composer.pickerOpen = false
                composer.keyboardReturning = true
            }
        }
    }
    val focusManager = input.focusManager
    BackHandler(enabled = composer.pickerOpen || (field.focused && !panel.imeOpen)) {
        if (composer.pickerOpen) composer.pickerOpen = false else focusManager.clearFocus(force = true)
    }
    DismissWhenPlayerContentHidden {
        composer.pickerOpen = false
        if (field.focused) focusManager.clearFocus(force = true)
    }
    val pickerPanelPx = if (composer.pickerOpen || composer.keyboardReturning) panel.panelPx else 0
    val currentOnPickerPanelPx by rememberUpdatedState(input.bar.onPickerPanelPx)
    LaunchedEffect(pickerPanelPx) { currentOnPickerPanelPx(pickerPanelPx) }
    val canSend = input.user.canSend
    LaunchedEffect(canSend) { if (!canSend) composer.pickerOpen = false }
    val onComposerOpenChange = rememberUpdatedState(input.bar.onComposerOpenChange)
    LaunchedEffect(panel.composerOpen) {
        onComposerOpenChange.value(panel.composerOpen)
        // The history plaque goes with the keyboard and the picker.
        if (!panel.composerOpen) composer.historyOpen = false
    }
    val draft = input.compose.draft
    LaunchedEffect(draft) {
        snapshotFlow { draft.text.toString() to draft.selection }.drop(1).collect { composer.sendError = null }
    }
}

@Composable
private fun ChatComposerRestrictionEffect(input: ChatInput, composer: ChatComposerState) {
    val blocked = input.warned || input.timedOut
    LaunchedEffect(blocked) {
        if (!blocked) return@LaunchedEffect
        composer.pickerOpen = false
        composer.keyboardReturning = false
        input.focusManager.clearFocus(force = true)
    }
    LaunchedEffect(input.timeoutAccess) {
        when (input.timeoutAccess) {
            ChatTimeoutAccess.Editable -> composer.timeoutSendRefused = false
            ChatTimeoutAccess.Countdown -> composer.timeoutUnresolved = false
            ChatTimeoutAccess.Retry -> Unit
        }
    }
}

/** What asks for the field once: confirmed rules, a shared text, and Reply or Share. */
@Composable
private fun ChatFieldRequestEffects(input: ChatInput, composer: ChatComposerState, actions: ChatInputActions) {
    val windowInfo = LocalWindowInfo.current
    val draft = input.compose.draft
    val timedOut by rememberUpdatedState(input.timedOut)
    val menuMention = composer.mentionAfterMenu
    LaunchedEffect(menuMention) {
        if (menuMention == null) return@LaunchedEffect
        composer.mentionAfterMenu = null
        actions.editor.insertMention(menuMention)
        askForFieldAfterWindowFocus(windowInfo, actions::askForField)
    }
    // Runs after the confirmed rules removed the tap cover, so the field's focus requester is attached.
    LaunchedEffect(composer.focusAfterRules) {
        if (!composer.focusAfterRules) return@LaunchedEffect
        askForFieldAfterWindowFocus(windowInfo) {
            actions.focusField()
            composer.focusAfterRules = false
        }
    }
    val shareOffer = input.compose.shareOffer
    // An offer's text, such as an unlocked emote, goes in the field once, before the field asks for the keyboard.
    LaunchedEffect(shareOffer?.prefill) {
        val shared = shareOffer?.prefill?.take() ?: return@LaunchedEffect
        if (!timedOut) draft.setTextAndPlaceCursorAtEnd(draftWithShared(draft.text.toString(), shared))
    }
    // Choosing Reply asks for the field once per choice, not again when the bar returns from picture-in-picture.
    // Choosing Share asks for the field once, like Reply.
    LaunchedEffect(shareOffer?.focusRequest) {
        shareOffer?.focusRequest?.take() ?: return@LaunchedEffect
        askForFieldAfterWindowFocus(windowInfo, actions::askForField)
    }
    val replyFocusRequest = input.compose.replyFocusRequest
    LaunchedEffect(replyFocusRequest) {
        replyFocusRequest?.take() ?: return@LaunchedEffect
        askForFieldAfterWindowFocus(windowInfo, actions::askForField)
    }
    // Mention puts the nick at the cursor once, then asks for the field as Reply does.
    val mentionRequest = input.compose.mentionRequest
    LaunchedEffect(mentionRequest) {
        val name = mentionRequest?.take() ?: return@LaunchedEffect
        actions.editor.insertMention(name)
        askForFieldAfterWindowFocus(windowInfo, actions::askForField)
    }
    val pasteRequest = input.compose.pasteRequest
    LaunchedEffect(pasteRequest) {
        val text = pasteRequest?.take() ?: return@LaunchedEffect
        actions.editor.insertMessage(text)
        askForFieldAfterWindowFocus(windowInfo, actions::askForField)
    }
}

@Composable
private fun ChatInputBarBody(
    input: ChatInput,
    composer: ChatComposerState,
    field: ChatFieldState,
    panel: ChatComposerPanel,
    actions: ChatInputActions,
) {
    val catalog = rememberChatPickerCatalog(input)
    val draftEmotes = rememberDraftEmotes(input, catalog.sections)
    val completion = rememberChatCompletion(input, composer.pickerOpen, field.focused, draftEmotes)
    val historyButton = chatHistoryButtonShown(
        enabled = input.compose.historyEnabled,
        canSend = input.canEdit,
        composerOpen = panel.composerOpen,
        hasHistory = input.compose.sentHistory.isNotEmpty(),
    )
    BarWithOverlayAbove(
        overlay = { ChatInputOverlay(input, composer, completion, historyButton, actions) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        val barAlpha by animateFloatAsState(
            targetValue = chatInputBarAlpha(input.bar.overVideo, panel.composerOpen),
            label = "chat input bar alpha",
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .blockClicks()
                .background(appColors.background.copy(alpha = barAlpha)),
        ) {
            Column(
                modifier = Modifier.padding(
                    start = CHAT_FIELD_START_PADDING,
                    end = CHAT_FIELD_END_PADDING,
                    top = 8.dp,
                    bottom = 8.dp,
                ),
            ) {
                ChatFieldNotesArea(input, composer.sendError.takeUnless { input.timedOut }) {
                    openChatModes(composer, input.sheetKeyboard)
                }
                if (!input.warned && !input.timedOut && input.compose.shareOffer?.composing != true) {
                    ChatImageUploadFeedback(composer.imageUpload, input.compose.draft)
                }
                val look = ChatFieldLook(chatFieldColors(barAlpha), draftEmotes, panel.composerOpen, historyButton)
                ChatFieldRow(input, composer, field, actions, look)
            }
            if (panel.panelPx > 0) ChatEmotePanel(panel, composer.pickerOpen, catalog, draftEmotes.usage, actions)
        }
    }
}

/** Above the field: what Send shares, the chat's modes and send errors, and a warning to acknowledge. */
@Composable
private fun ColumnScope.ChatFieldNotesArea(input: ChatInput, sendError: ChatSendError?, openModes: () -> Unit) {
    val shareOffer = input.compose.shareOffer
    val shownOffer = rememberLastNonNull(shareOffer)
    AnimatedVisibility(
        visible = shareOffer != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        shownOffer?.note?.invoke()
    }
    val modeControl = input.channel.modeControl
    ChatFieldNotes(
        plaques = input.bar.plaques,
        signedIn = input.user.canSend,
        sendError = sendError,
        onFollow = input.bar.onFollow,
        onSubscribe = input.bar.onSubscribe,
        onOpenModes = openModes.takeIf { modeControl is ChatModeControl.Available },
        onSendErrorTap = sendErrorTap(sendError, modeControl),
    )
    val context = LocalContext.current
    val shownWarning = rememberLastNonNull(input.warningGate.warning)
    AnimatedVisibility(
        visible = input.warned,
        enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
    ) {
        shownWarning?.let { warning ->
            ChatWarningPlaque(
                gate = input.warningGate,
                warning = warning,
                // As Open chat in browser in the chat menu: a sheet up to the player.
                onOpenInBrowser = {
                    openTwitchChatInBrowser(context, input.channel.login, input.channel.browserSheetHeightPx())
                },
                modifier = Modifier.padding(end = CHAT_FIELD_START_PADDING - CHAT_FIELD_END_PADDING),
            )
        }
    }
}

/** The channel points button, the field, and Send or the chat menu after it. */
@Composable
private fun ColumnScope.ChatFieldRow(
    input: ChatInput,
    composer: ChatComposerState,
    field: ChatFieldState,
    actions: ChatInputActions,
    look: ChatFieldLook,
) {
    val sharing = input.compose.shareOffer?.takeIf { it.composing }
    val hasMessage = input.timeoutAccess != ChatTimeoutAccess.Countdown && chatTextToSubmit(
        input.compose.draft.text.toString(),
        emptyAllowed = sharing?.emptyAllowed == true,
    ) != null
    val sideButtons = chatFieldSideButtons(
        look.composerOpen,
        hasMessage = hasMessage,
        sending = composer.sending,
        fullscreen = input.bar.fullscreen,
    )
    // A warning to acknowledge first takes the field's place, as on the Twitch web.
    AnimatedVisibility(
        visible = !input.warned,
        enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
    ) {
        // The icon buttons keep their touch targets without holding the low field's row at the 48 dp they take.
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (input.user.canSend) input.bar.channelPoints(sideButtons.start)
                ChatMessageField(input, composer, field, actions, look)
                ChatFieldEnd(
                    visible = sideButtons.endButton || input.timedOut,
                    icon = chatFieldEndIcon(composer.sending, hasMessage = hasMessage),
                    cancelable = composer.sendCancelable,
                    onClick = { actions.tapEndButton(hasMessage) },
                )
            }
        }
    }
}

@Composable
private fun RowScope.ChatFieldEnd(visible: Boolean, icon: ChatFieldEndIcon, cancelable: Boolean, onClick: () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = expandHorizontally(expandFrom = Alignment.End) + slideInHorizontally { it },
        exit = shrinkHorizontally(shrinkTowards = Alignment.End) + slideOutHorizontally { it },
    ) {
        IconButton(onClick = onClick) {
            ChatFieldEndIconContent(icon, cancelable)
        }
    }
    // Without the end button the row's narrow end padding would put the field at the edge;
    // this makes up the rest of the start padding.
    val endGap by animateDpAsState(
        if (visible) 0.dp else CHAT_FIELD_START_PADDING - CHAT_FIELD_END_PADDING,
        label = "chat field end gap",
    )
    Spacer(Modifier.width(endGap))
}

/** The room under the field, where the emote picker takes the keyboard's place. */
@Composable
private fun ChatEmotePanel(
    panel: ChatComposerPanel,
    pickerOpen: Boolean,
    catalog: EmotePickerCatalog,
    usage: List<EmoteUse>,
    actions: ChatInputActions,
) {
    val density = LocalDensity.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(with(density) { panel.panelPx.toDp() })
            .background(appColors.background),
    ) {
        if (pickerOpen) {
            EmotePickerPanel(
                catalog = catalog.copy(sections = sectionsWithFrequentlyUsed(catalog.sections, usage)),
                onPick = actions.editor::insertEmote,
                onSearch = actions::searchEmotes,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = with(density) { panel.navigationPx.toDp() }),
            )
        }
    }
}

@Composable
private fun ChatInputRulesSheet(input: ChatInput, actions: ChatInputActions, onDismiss: () -> Unit) {
    val rules = input.channel.rules ?: return
    ChatRulesSheet(
        channelLogin = input.channel.login,
        channelName = input.channel.owner.displayName,
        rules = rules,
        onConfirm = if (input.rulesNeedConfirmation) actions::confirmRules else null,
        onDismiss = onDismiss,
    )
}

@Composable
private fun ChatInputRecapSheet(input: ChatInput, composer: ChatComposerState) {
    val source = input.menu.recap ?: return
    ChatRecapSheet(
        source = source,
        // The stored default until the settings are read.
        readableColors = input.menu.settings?.readableColors ?: ChatSettings().readableColors,
        onDismiss = {
            composer.recapOpen = false
            input.sheetKeyboard.onDismiss()
        },
    )
}
