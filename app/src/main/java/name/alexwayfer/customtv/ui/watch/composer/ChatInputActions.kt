package name.alexwayfer.customtv.ui.watch.composer

import name.alexwayfer.customtv.ui.watch.ChatRulesFollowUp
import name.alexwayfer.customtv.ui.watch.ChatRulesTrigger
import name.alexwayfer.customtv.ui.watch.ChatShareOffer
import name.alexwayfer.customtv.ui.watch.SheetKeyboard
import name.alexwayfer.customtv.ui.watch.chatRulesFollowUp
import name.alexwayfer.customtv.ui.watch.chatTextToSubmit

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.State
import androidx.compose.ui.text.TextRange
import kotlinx.coroutines.CoroutineScope
import name.alexwayfer.customtv.chat.ChatNick
import name.alexwayfer.customtv.chat.PickerEmote
import name.alexwayfer.customtv.chat.chatSendTimedOut
import name.alexwayfer.customtv.chat.chatSendWarned
import name.alexwayfer.customtv.chat.textWithCompletedEmote
import name.alexwayfer.customtv.chat.textWithCompletedNick
import name.alexwayfer.customtv.chat.textWithEmoteSearchColon
import name.alexwayfer.customtv.chat.textWithInsertedEmote
import name.alexwayfer.customtv.chat.textWithInsertedMention
import name.alexwayfer.customtv.chat.textWithInsertedMessage
import name.alexwayfer.customtv.data.CHAT_MESSAGE_MAX_LENGTH
import name.alexwayfer.customtv.data.ChatSendResult
import name.alexwayfer.customtv.data.chatMessageToSend
import name.alexwayfer.customtv.data.chatSendError

/**
 * Completions and emotes put into the draft. The lists keep rows built earlier, so each edit reads the draft and the
 * settings at the tap, and text and cursor always come from one state.
 */
internal class ChatDraftEditor(private val input: State<ChatInput>) {
    private val draft get() = input.value.compose.draft

    fun replace(text: String, cursor: Int) {
        if (input.value.timedOut) return
        draft.edit {
            replace(0, length, text)
            selection = TextRange(cursor)
        }
    }

    fun pickEmote(emote: PickerEmote) {
        val inserted = textWithCompletedEmote(
            draft.text.toString(),
            draft.selection.end,
            emote.name,
            CHAT_MESSAGE_MAX_LENGTH,
            withoutColon = input.value.compose.emotes.completionWithoutColon,
        ) ?: return
        replace(inserted.text, inserted.cursor)
    }

    fun pickCommand(command: ChatCommand) {
        val completed = textWithCompletedCommand(
            draft.text.toString(),
            draft.selection.end,
            command,
            CHAT_MESSAGE_MAX_LENGTH,
        ) ?: return
        replace(completed.text, completed.cursor)
    }

    fun pickNick(nick: ChatNick) {
        val completed = textWithCompletedNick(
            draft.text.toString(),
            draft.selection.end,
            nick.displayName,
            CHAT_MESSAGE_MAX_LENGTH,
        ) ?: return
        replace(completed.text, completed.cursor)
    }

    fun insertEmote(name: String) {
        val inserted = textWithInsertedEmote(
            draft.text.toString(),
            draft.selection.start,
            draft.selection.end,
            name,
            CHAT_MESSAGE_MAX_LENGTH,
        ) ?: return
        replace(inserted.text, inserted.cursor)
    }

    /** Puts `@name` at the cursor, as Mention in a message's menu asks. */
    fun insertMention(name: String) {
        textWithInsertedMention(
            draft.text.toString(),
            draft.selection.start,
            draft.selection.end,
            name,
            CHAT_MESSAGE_MAX_LENGTH,
        )?.let { replace(it.text, it.cursor) }
    }

    /** Puts copied message [text] at the cursor, shortened to the draft's limit when needed. */
    fun insertMessage(text: String) {
        textWithInsertedMessage(
            draft.text.toString(),
            draft.selection.start,
            draft.selection.end,
            text,
            CHAT_MESSAGE_MAX_LENGTH,
        )?.let { replace(it.text, it.cursor) }
    }

    /** Puts a `:` at the cursor, so the field's completion takes over the picker's search. */
    fun addEmoteSearchColon() {
        textWithEmoteSearchColon(
            draft.text.toString(),
            draft.selection.start,
            draft.selection.end,
            CHAT_MESSAGE_MAX_LENGTH,
        )?.let { replace(it.text, it.cursor) }
    }
}

/** What the bar does: it opens the picker, the rules, and the menu, and sends the draft. */
internal class ChatInputActions(
    private val composer: ChatComposerState,
    private val field: ChatFieldState,
    val editor: ChatDraftEditor,
    private val scope: CoroutineScope,
    private val input: State<ChatInput>,
) {
    val history = ChatHistoryActions(composer, editor, input)

    fun focusField() {
        val now = input.value
        if (!now.canEdit || now.warned) return
        field.focus.requestFocus()
        now.keyboard?.show()
    }

    fun openRules(trigger: ChatRulesTrigger) {
        composer.rulesTrigger = trigger
        composer.pickerOpen = false
        input.value.sheetKeyboard.open { composer.rulesOpen = true }
    }

    fun togglePicker() {
        val now = input.value
        if (!now.canEdit) return
        if (!composer.pickerOpen && now.rulesNeedConfirmation) {
            openRules(ChatRulesTrigger.EmotePicker)
            return
        }
        if (composer.pickerOpen) {
            composer.pickerOpen = false
            composer.keyboardReturning = true
            focusField()
            return
        }
        if (now.imeOpen) now.imeDismissFocus.keepFocus = true
        now.keyboard?.hide()
        // Heights of a keyboard the user has since switched away from would size the picker wrong.
        now.keyboardHeight.useCurrentKeyboard()
        composer.pickerOpen = true
    }

    /** The picker hands its search to the `:` completion, which shows matches above the keyboard. */
    fun searchEmotes() {
        editor.addEmoteSearchColon()
        composer.pickerOpen = false
        composer.keyboardReturning = true
        focusField()
    }

    /** Reply or Share asked for the field: the keyboard comes up, or the rules first. */
    fun askForField() {
        val now = input.value
        if (now.timedOut) return
        when (chatReplyComposer(now.user.canSend, now.warned, now.rulesNeedConfirmation)) {
            ChatReplyComposer.Keyboard -> focusField()
            ChatReplyComposer.Rules -> openRules(ChatRulesTrigger.MessageField)
            ChatReplyComposer.Nothing -> Unit
        }
    }

    fun confirmRules() {
        val now = input.value
        composer.rulesOpen = false
        now.rulesGate.acknowledge(scope, now.rulesFingerprint)
        if (now.timedOut) return
        when (chatRulesFollowUp(composer.rulesTrigger)) {
            ChatRulesFollowUp.EmotePicker -> {
                now.keyboardHeight.useCurrentKeyboard()
                composer.pickerOpen = true
            }
            ChatRulesFollowUp.Keyboard -> composer.focusAfterRules = true
            ChatRulesFollowUp.Nothing -> Unit
        }
    }

    /** The end button sends the draft, cancels a slow send, or opens the chat menu when there is nothing to send. */
    fun tapEndButton(hasMessage: Boolean) {
        val countdown = input.value.timeoutAccess == ChatTimeoutAccess.Countdown
        when (chatFieldEndTap(composer.sending, composer.sendCancelable, hasMessage && !countdown)) {
            ChatFieldEndTap.CancelSend -> {
                composer.cancelSend()
                if (chatCancelFocusesField(field.focused, composer.pickerOpen)) focusField()
            }
            ChatFieldEndTap.Nothing -> Unit
            ChatFieldEndTap.Send -> submit(explicitRetry = true)
            ChatFieldEndTap.Menu -> openChatMenu(composer, field, input.value.sheetKeyboard)
        }
    }

    fun submit(explicitRetry: Boolean = false) {
        val now = input.value
        if (!now.timeoutAccess.canSubmit(explicitRetry)) return
        // Commands have their own validation and sending paths.
        if (!now.timedOut && runFieldCommand()) return
        val sharing = now.compose.shareOffer?.takeIf { it.composing && !now.timedOut }
        val message = chatTextToSubmit(now.compose.draft.text.toString(), emptyAllowed = sharing?.emptyAllowed == true)
        val held = now.compose.slowSendBlocked || !now.user.canSend || composer.sending
        if (message == null || held) return
        // Rules that arrived after the field was already focused still come before the first message.
        if (now.rulesNeedConfirmation) {
            openRules(ChatRulesTrigger.Send)
            return
        }
        composer.sendError = null
        if (chatSendHidesKeyboard(now.compose.keepKeyboardAfterSend)) {
            now.focusManager.clearFocus(force = true)
            now.keyboard?.hide()
        }
        // The send works with the chat it was tapped in, even if the screen moves on, such as with a raid.
        composer.startSend(scope) {
            if (sharing != null) share(sharing, message, now.compose) else send(message, now)
        }
    }

    /**
     * Handles commands in the draft. Returns true when a command consumed the Send action.
     */
    private fun runFieldCommand(): Boolean {
        val now = input.value
        val compose = now.compose
        val text = compose.draft.text.toString()
        if (isModeratorsCommand(text)) {
            compose.draft.clearText()
            composer.pickerOpen = false
            now.sheetKeyboard.open { composer.moderatorsOpen = true }
            return true
        }
        val modeControl = now.channel.modeControl
        val announcementCommand = chatAnnouncementCommand(text)
        if (announcementCommand != null) {
            composer.runAnnouncementCommand(announcementCommand, modeControl, text, compose.draft, scope)
            return true
        }
        val modeCommand = modeControl?.let { chatModeCommand(text) }
        if (modeControl != null && modeCommand != null) {
            composer.runChatModeCommand(modeCommand, modeControl, text, compose.draft, scope)
            return true
        }
        val shoutoutCommand = modeControl?.let { chatShoutoutCommand(text, compose.sessionChatters()) }
        if (modeControl != null && shoutoutCommand != null) {
            composer.runShoutoutCommand(shoutoutCommand, modeControl, text, compose.draft, scope)
            return true
        }
        val openPrediction = compose.onOpenPrediction
        if (openPrediction != null && isPredictionCommand(text)) {
            compose.draft.clearText()
            composer.pickerOpen = false
            now.sheetKeyboard.open { openPrediction() }
            return true
        }
        val openPoll = compose.onOpenPoll
        if (openPoll != null && isPollCommand(text)) {
            compose.draft.clearText()
            composer.pickerOpen = false
            now.sheetKeyboard.open { openPoll() }
            return true
        }
        return when (val command = chatUserCommand(text, compose.sessionChatters())) {
            is ChatUserCommand.Open -> {
                compose.draft.clearText()
                compose.onOpenChatterCard(command.login)
                true
            }
            ChatUserCommand.Invalid -> true
            null -> false
        }
    }

    private suspend fun share(sharing: ChatShareOffer, message: String, compose: ChatCompose) {
        val error = sharing.share(message)
        if (error == null) {
            compose.draft.clearText()
            compose.onSent()
        } else {
            composer.sendError = error
        }
    }

    /** Sends [message] as of [sent], the bar when Send was tapped: its channel, user, reply, and draft. */
    private suspend fun send(message: String, sent: ChatInput) {
        val compose = sent.compose
        val result = sent.sendMessage(message, compose.replyParentMessageId)
        if (result == ChatSendResult.Sent || (result is ChatSendResult.Dropped && !chatSendTimedOut(result))) {
            composer.timeoutUnresolved = false
            composer.timeoutSendRefused = false
        }
        val draftMatches = chatMessageToSend(compose.draft.text.toString()) == message
        if (chatSendCompleted(result, draftMatches)) {
            compose.shareOffer?.onPlainSent?.invoke()
            compose.draft.clearText()
            compose.onSent()
        } else if (chatSendWarned(result)) {
            // The plaque says it, and the draft stays for after the warning is acknowledged.
            sent.warningGate.sendRefused()
        } else if (chatSendTimedOut(result)) {
            recoverChatInputTimeout(sent, composer, (result as? ChatSendResult.Dropped)?.timeoutEndsAtMillis)
        } else {
            composer.sendError = chatSendError(result)
        }
    }
}

/** Opens the chat menu at its rows. */
internal fun openChatMenu(
    composer: ChatComposerState,
    field: ChatFieldState,
    sheetKeyboard: SheetKeyboard,
) {
    if (field.menuOpen) return
    composer.pickerOpen = false
    sheetKeyboard.open { field.menuOpen = true }
}

/** Opens the chat modes sheet directly, without the chat menu under it. */
internal fun openChatModes(composer: ChatComposerState, sheetKeyboard: SheetKeyboard) {
    if (composer.modesOpen) return
    composer.pickerOpen = false
    sheetKeyboard.open { composer.modesOpen = true }
}

/** The menu's Chat rules row: closes the menu and opens the rules; null when the channel has none. */
internal fun menuRulesOpener(input: ChatInput, composer: ChatComposerState, field: ChatFieldState): (() -> Unit)? =
    if (input.channel.rules.isNullOrEmpty()) {
        null
    } else {
        {
            field.menuOpen = false
            composer.rulesTrigger = ChatRulesTrigger.Settings
            composer.rulesOpen = true
        }
    }

/**
 * A chat mode command: the free build points to Premium, and Premium sends the change as the send under way. The
 * draft goes once Twitch makes the change; a refusal stays over the field with the draft, to fix it.
 */
private fun ChatComposerState.runChatModeCommand(
    command: ChatModeCommandInput,
    control: ChatModeControl,
    text: String,
    draft: TextFieldState,
    scope: CoroutineScope,
) {
    if (sending) return
    when (val run = chatModeCommandRun(command, locked = control is ChatModeControl.Locked)) {
        is ChatModeCommandRun.Show -> sendError = run.error
        is ChatModeCommandRun.Send -> {
            val change = (control as? ChatModeControl.Available)?.change ?: return
            sendError = null
            startSend(scope) {
                val error = change(run.change)
                if (error != null) {
                    sendError = error
                } else if (draft.text.toString() == text) {
                    draft.clearText()
                }
            }
        }
    }
}

/**
 * A `/shoutout`: the free build points to Premium, and Premium gives the shoutout as the send under way. The draft goes
 * once Twitch gives it; a refusal stays over the field with the draft, to fix it.
 */
private fun ChatComposerState.runShoutoutCommand(
    command: ChatShoutoutCommand,
    control: ChatModeControl,
    text: String,
    draft: TextFieldState,
    scope: CoroutineScope,
) {
    if (sending) return
    when (val run = chatShoutoutCommandRun(command, locked = control is ChatModeControl.Locked)) {
        is ChatShoutoutCommandRun.Show -> sendError = run.error
        is ChatShoutoutCommandRun.Send -> {
            val shoutout = (control as? ChatModeControl.Available)?.shoutout ?: return
            sendError = null
            startSend(scope) {
                val error = shoutout(run.login)
                if (error != null) {
                    sendError = error
                } else if (draft.text.toString() == text) {
                    draft.clearText()
                }
            }
        }
    }
}
