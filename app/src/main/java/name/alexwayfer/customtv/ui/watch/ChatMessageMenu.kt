package name.alexwayfer.customtv.ui.watch

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.chat.ChatMessage
import name.alexwayfer.customtv.chat.copyableTextWithAuthor
import name.alexwayfer.customtv.chat.formatChatTimestamp
import name.alexwayfer.customtv.data.GestureHint
import name.alexwayfer.customtv.ui.LocalGestureHints
import name.alexwayfer.customtv.ui.components.lateralTransform
import name.alexwayfer.customtv.ui.components.rememberLastNonNull
import name.alexwayfer.customtv.ui.theme.TwitchText
import name.alexwayfer.customtv.ui.theme.TwitchTextSecondary
import name.alexwayfer.customtv.ui.theme.appColors

/** Puts copied message text into the chat's draft; null where the chat has no field to write in. */
internal val LocalOnChatPaste = compositionLocalOf<((String) -> Unit)?> { null }

internal class ChatMessageCopyActions(
    val onWithoutNick: () -> Unit,
    val onWithNick: () -> Unit,
    val onAndPaste: (() -> Unit)?,
)

internal class ChatMessageMenuAction(
    val icon: Painter,
    val label: String,
    val onClick: () -> Unit,
)

private enum class ChatMessageMenuPage {
    Main,
    Copy,
    Moderation,
}

@Composable
internal fun rememberChatMessageCopyActions(
    message: ChatMessage,
    copyText: String?,
    onCopied: () -> Unit,
    onPasted: () -> Unit,
): ChatMessageCopyActions? {
    if (copyText == null) return null
    val context = LocalContext.current
    val onPaste = LocalOnChatPaste.current
    val currentMessage by rememberUpdatedState(message)
    val currentCopied by rememberUpdatedState(onCopied)
    val currentPasted by rememberUpdatedState(onPasted)
    return remember(context, copyText, onPaste) {
        ChatMessageCopyActions(
            onWithoutNick = {
                context.copyChatText(copyText)
                currentCopied()
            },
            onWithNick = {
                context.copyChatMessageWithAuthor(currentMessage)
                currentCopied()
            },
            onAndPaste = onPaste?.let { paste ->
                {
                    context.copyChatText(copyText)
                    paste(copyText)
                    currentPasted()
                }
            },
        )
    }
}

internal fun Context.copyChatMessageWithAuthor(message: ChatMessage) {
    val timestamp = if (message.timestampMillis > 0L) formatChatTimestamp(this, message.timestampMillis) else ""
    val text = message.copyableTextWithAuthor(timestamp)
    if (text != null) copyChatText(text)
}

/**
 * The long-press menu of [message]: Reply, Mention, Copy (opening Without nick, With nick, and And paste), and in
 * Premium a Moderation submenu with the moderator's actions.
 */
@Composable
internal fun ChatMessageCopyPopup(
    message: ChatMessage,
    onReply: (() -> Unit)?,
    onMention: (() -> Unit)?,
    copy: ChatMessageCopyActions?,
    onDismiss: () -> Unit,
) {
    val moderation = chatMessageModerationActions(message, onChosen = onDismiss)
    val onReport = rememberChatMessageReportAction(message, onChosen = onDismiss)
    val envelope = rememberChatMessageMenuEnvelope(
        hasReply = onReply != null,
        hasMention = onMention != null,
        copy = copy,
        moderation = moderation,
        hasReport = onReport != null,
    )
    ChatActionPopup(onDismiss = onDismiss, envelope = envelope) { anchorsBottom ->
        key(message.id) {
            ChatMessageMenuPages(
                onReply = onReply,
                onMention = onMention,
                copy = copy,
                moderation = moderation,
                onReport = onReport,
                menuWidthPx = envelope.width,
                anchorsBottom = anchorsBottom,
            )
        }
    }
}

@Composable
internal fun ChatMessageMenuPages(
    onReply: (() -> Unit)?,
    onMention: (() -> Unit)?,
    copy: ChatMessageCopyActions?,
    moderation: List<ChatMessageMenuAction>,
    onReport: (() -> Unit)? = null,
    menuWidthPx: Int? = null,
    anchorsBottom: Boolean = false,
) {
    var page by remember { mutableStateOf(ChatMessageMenuPage.Main) }
    val lastCopy = rememberLastNonNull(copy)
    val lastModeration = rememberLastNonNull(moderation.takeIf { it.isNotEmpty() })
    val shownPage = when (page) {
        ChatMessageMenuPage.Copy if copy == null -> ChatMessageMenuPage.Main
        ChatMessageMenuPage.Moderation if moderation.isEmpty() -> ChatMessageMenuPage.Main
        else -> page
    }
    BackHandler(enabled = shownPage != ChatMessageMenuPage.Main) {
        page = ChatMessageMenuPage.Main
    }
    val columnModifier = if (menuWidthPx != null) {
        Modifier.exactMenuWidthPx(menuWidthPx)
    } else {
        Modifier.width(IntrinsicSize.Max)
    }
    AnimatedContent(
        targetState = shownPage,
        transitionSpec = {
            lateralTransform(forward = targetState != ChatMessageMenuPage.Main)
                .using(chatMessageMenuSizeTransform())
        },
        contentAlignment = if (anchorsBottom) Alignment.BottomStart else Alignment.TopStart,
        label = "chatMessageMenuPage",
    ) { targetPage ->
        Column(modifier = columnModifier) {
            when (targetPage) {
                ChatMessageMenuPage.Main -> ChatMessageMainRows(
                    onReply = onReply,
                    onMention = onMention,
                    hasCopy = copy != null,
                    onReport = onReport,
                    hasModeration = moderation.isNotEmpty(),
                    onOpenCopy = { page = ChatMessageMenuPage.Copy },
                    onOpenModeration = { page = ChatMessageMenuPage.Moderation },
                )
                ChatMessageMenuPage.Copy -> if (lastCopy != null) {
                    ChatMessageSubmenuHeader(
                        title = stringResource(R.string.chat_copy_title),
                        onBack = { page = ChatMessageMenuPage.Main },
                    )
                    ChatMessageCopyRows(lastCopy)
                }
                ChatMessageMenuPage.Moderation -> if (lastModeration != null) {
                    ChatMessageSubmenuHeader(
                        title = stringResource(R.string.moderation_section),
                        onBack = { page = ChatMessageMenuPage.Main },
                    )
                    ChatMessageActionRows(lastModeration)
                }
            }
        }
    }
}

@Composable
private fun ChatMessageMainRows(
    onReply: (() -> Unit)?,
    onMention: (() -> Unit)?,
    hasCopy: Boolean,
    onReport: (() -> Unit)?,
    hasModeration: Boolean,
    onOpenCopy: () -> Unit,
    onOpenModeration: () -> Unit,
) {
    val gestureHints = LocalGestureHints.current
    if (onReply != null) {
        ChatMessageActionRow(
            icon = painterResource(R.drawable.ic_reply_arrow),
            label = stringResource(R.string.chat_reply),
            onClick = {
                gestureHints?.slowPathUsed(GestureHint.Reply)
                onReply()
            },
        )
    }
    if (onMention != null) {
        ChatMessageActionRow(
            icon = painterResource(R.drawable.ic_chat_mention),
            label = stringResource(R.string.chat_mention),
            onClick = onMention,
        )
    }
    if (hasCopy) {
        ChatMessageSubmenuRow(
            icon = painterResource(R.drawable.ic_chat_copy),
            label = stringResource(R.string.chat_copy),
            onClick = onOpenCopy,
        )
    }
    if (onReport != null) {
        ChatMessageActionRow(
            icon = painterResource(R.drawable.ic_report_flag),
            label = stringResource(R.string.report_user),
            onClick = onReport,
        )
    }
    if (hasModeration) {
        val hasPrimaryRows = hasCopy || listOf(onReply, onMention, onReport).any { it != null }
        if (hasPrimaryRows) {
            HorizontalDivider(color = appColors.divider)
        }
        ChatMessageSubmenuRow(
            icon = painterResource(R.drawable.ic_moderation_shield_outline),
            label = stringResource(R.string.moderation_section),
            onClick = onOpenModeration,
        )
    }
}

@Composable
private fun ChatMessageCopyRows(copy: ChatMessageCopyActions) {
    ChatMessageActionRow(
        icon = painterResource(R.drawable.ic_chat_copy),
        label = stringResource(R.string.chat_copy_without_nick),
        onClick = copy.onWithoutNick,
    )
    ChatMessageActionRow(
        icon = rememberVectorPainter(Icons.Outlined.Person),
        label = stringResource(R.string.chat_copy_with_nick),
        onClick = copy.onWithNick,
    )
    if (copy.onAndPaste != null) {
        ChatMessageActionRow(
            icon = rememberVectorPainter(Icons.Outlined.Edit),
            label = stringResource(R.string.chat_copy_and_paste),
            onClick = copy.onAndPaste,
        )
    }
}

@Composable
private fun ChatMessageActionRows(actions: List<ChatMessageMenuAction>) {
    for (action in actions) {
        ChatMessageActionRow(
            icon = action.icon,
            label = action.label,
            onClick = action.onClick,
        )
    }
}

@Composable
private fun ChatMessageSubmenuRow(
    icon: Painter,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                start = ChatMenuRowStartPadding,
                end = ChatMenuSubmenuEndPadding,
                top = ChatMenuRowVerticalPadding,
                bottom = ChatMenuRowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChatMenuRowIconSpacing),
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = TwitchText,
            modifier = Modifier.size(ChatMenuRowIconSize),
        )
        Text(
            text = label,
            color = TwitchText,
            fontSize = ChatMenuRowFontSize,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TwitchTextSecondary,
            modifier = Modifier.size(ChatMenuRowIconSize),
        )
    }
}

@Composable
private fun ChatMessageSubmenuHeader(
    title: String,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onBack)
            .padding(
                start = ChatMenuRowStartPadding,
                end = ChatMenuActionEndPadding,
                top = ChatMenuRowVerticalPadding,
                bottom = ChatMenuRowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChatMenuRowIconSpacing),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.navigate_back),
            tint = TwitchTextSecondary,
            modifier = Modifier.size(ChatMenuRowIconSize),
        )
        Text(
            text = title,
            color = TwitchTextSecondary,
            fontSize = ChatMenuRowFontSize,
            fontWeight = FontWeight.SemiBold,
        )
    }
    HorizontalDivider(color = appColors.divider)
}
