package name.alexwayfer.customtv.ui.watch

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.chat.ChatMessage
import name.alexwayfer.customtv.chat.ChatPart
import name.alexwayfer.customtv.chat.ReadableChatColor
import name.alexwayfer.customtv.chat.formatTimeoutDuration
import name.alexwayfer.customtv.ui.components.SharedEmoteImage
import name.alexwayfer.customtv.ui.components.resolvedEmoteAspectRatio
import name.alexwayfer.customtv.ui.components.revealLines
import kotlin.math.roundToInt
import name.alexwayfer.customtv.ui.theme.TwitchBg
import name.alexwayfer.customtv.ui.watch.chatter.ChatterCardRequest
import name.alexwayfer.customtv.ui.watch.chatter.LocalChatterLabels
import name.alexwayfer.customtv.ui.watch.chatter.LocalOpenChatterCard
import name.alexwayfer.customtv.ui.watch.chatter.LocalOpenChatterCardLogin
import name.alexwayfer.customtv.ui.watch.emotes.ChatEmotePreview
import name.alexwayfer.customtv.ui.watch.emotes.stackedEmoteSlotAspect
import name.alexwayfer.customtv.ui.watch.preview.ChatGifPreview

internal val LocalOnChatLinkClick = compositionLocalOf<(String) -> Unit> { {} }

/** The link whose menu is open, with its range in the message text to place the menu by. */
private data class ChatLinkMenuTarget(val url: String, val start: Int, val end: Int)

@Composable
internal fun ChatUserMessage(
    message: ChatMessage,
    readableColors: Boolean,
    timestampText: String?,
    textSize: TextUnit,
    timestampSize: TextUnit,
    lineHeight: TextUnit,
    emoteSize: Dp,
    gifSize: Dp,
    badgeSize: Dp,
    badgeUrls: Map<String, String>,
    meMessageItalic: Boolean,
    modifier: Modifier = Modifier,
    includeAuthor: Boolean = true,
    /** False where the row's event line already shows the channel a shared message came from. */
    showSharedChatSource: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    showGifs: Boolean = true,
    linksClickable: Boolean = true,
    onEmoteLongClick: (() -> Unit)? = null,
    foldProgress: (() -> Float)? = null,
) {
    val nickColor = remember(message.color, readableColors) {
        if (readableColors) ReadableChatColor.adjust(message.color, TwitchBg) else message.color
    }
    // Only the colors of this message's nicks: a new chatter elsewhere does not rebuild the text.
    val allNickColors = LocalChatNickColors.current
    val nickColors by remember(message, allNickColors) {
        derivedStateOf { chatNickColorsFor(message, allNickColors.value) }
    }
    val emoteAspects = message.parts.filterIsInstance<ChatPart.Emote>().map { stackedEmoteSlotAspect(it) }
    val deletedNote = chatDeletedNote(message)
    val preview = remember { ChatPartPreview() }
    val authorClickable = isAuthorClickable(message.userLogin)
    val actions = chatMessageTextActions(message, badgeUrls, authorClickable, onEmoteLongClick, preview)
    val cosmetics = rememberChatterCosmetics(message.userId)
    val paints = rememberChatMessagePaints(
        message, cosmetics.paint?.takeIf { includeAuthor }, nickColor, nickColors, readableColors,
    )
    val look = ChatMessageLook(
        nickColor = nickColor,
        actionItalic = message.isAction && meMessageItalic,
        actionColor = message.isAction && !meMessageItalic,
        sizes = chatTextSizes(textSize, timestampSize, emoteSize, badgeSize),
        badgeUrls = badgeUrls,
        chatterLabels = LocalChatterLabels.current,
        nickColors = nickColors,
        readableColors = readableColors,
        linksClickable = linksClickable,
        includeAuthor = includeAuthor,
        timestampText = timestampText,
        topChatter = topChatterBadge(message.userLogin),
        sharedChatSource = sharedChatSourceLook(message.sourceRoomId.takeIf { showSharedChatSource }),
        extraBadges = cosmetics.badges,
        badgeCollapse = LocalBadgeCollapse.current,
        namePaint = paints.name,
        paintedNicks = paints.paintedNicks,
        nickPaints = paints.nickStyles,
    )
    val inlineContent = remember(message) { linkedMapOf<String, InlineTextContent>() }
    val annotated = remember(message, look, deletedNote, emoteAspects, authorClickable) {
        chatMessageText(message, look, deletedNote, inlineContent, actions)
    }
    Column(modifier.fillMaxWidth()) {
        ChatMessageTextWithLinks(
            text = annotated,
            color = look.bodyColor,
            inlineContent = inlineContent,
            lines = ChatTextLines(lineHeight, maxLines, overflow, foldProgress),
            authorClickable = authorClickable,
            onSelectMessage = onEmoteLongClick,
            onOpenLink = actions.openLink,
            onLayout = { layout -> paints.record(annotated, layout) },
        )
        val gifs = message.parts.filterIsInstance<ChatPart.Gif>()
        ChatMessageGifs(gifs, visible = showGifs && gifs.isNotEmpty(), gifSize, actions)
        ChatPartPreviews(preview, onDismiss = actions.closePreview)
    }
}

/** Whether tapping the message's author can open a different chatter's card. */
@Composable
private fun isAuthorClickable(userLogin: String): Boolean =
    LocalOpenChatterCard.current != null &&
        userLogin.isNotBlank() &&
        !userLogin.equals(LocalOpenChatterCardLogin.current, ignoreCase = true)

/** Why a deleted message is gone: a timeout, a ban, or who deleted it. Null while it stands. */
@Composable
private fun chatDeletedNote(message: ChatMessage): String? = when {
    !message.deleted -> null
    message.timeoutSeconds != null -> stringResource(
        R.string.chat_timed_out,
        formatTimeoutDuration(message.timeoutSeconds),
    )
    message.banned -> stringResource(R.string.chat_banned)
    else -> message.deletedBy?.takeIf { it.isNotBlank() }
        ?.let { stringResource(R.string.chat_deleted_by, it) }
        ?: stringResource(R.string.chat_deleted)
}

/** The message's actions; each reads the latest handler the chat provides when it runs. */
@Composable
private fun chatMessageTextActions(
    message: ChatMessage,
    badgeUrls: Map<String, String>,
    authorClickable: Boolean,
    onSelectMessage: (() -> Unit)?,
    preview: ChatPartPreview,
): ChatMessageTextActions {
    val onChatLinkClick = rememberUpdatedState(LocalOnChatLinkClick.current)
    val onSelectMessageState = rememberUpdatedState(onSelectMessage)
    val openChatterCardState = rememberUpdatedState(LocalOpenChatterCard.current)
    val sheetKeyboardState = rememberUpdatedState(LocalSheetKeyboard.current)
    return ChatMessageTextActions(
        openAuthor = if (authorClickable) {
            {
                openChatterCardState.value?.invoke(
                    ChatterCardRequest(
                        login = message.userLogin,
                        displayName = message.displayName,
                        userId = message.userId,
                        badges = message.badges,
                        badgeUrls = badgeUrls,
                        message = message,
                    ),
                )
            }
        } else {
            null
        },
        longClick = { onSelectMessageState.value?.invoke() },
        openLink = { href -> onChatLinkClick.value(href) },
        openEmote = { emote -> sheetKeyboardState.value.open { preview.emote = emote } },
        openGif = { gif -> sheetKeyboardState.value.open { preview.gif = gif } },
        closePreview = { sheetKeyboardState.value.onDismiss() },
    )
}

/** How the message's lines are laid out; a folding card cuts them off from the bottom by [foldProgress]. */
private data class ChatTextLines(
    val lineHeight: TextUnit,
    val maxLines: Int,
    val overflow: TextOverflow,
    val foldProgress: (() -> Float)?,
)

/** The message's text, with touch targets over its author and links and the menu of a held link. */
@Composable
private fun ChatMessageTextWithLinks(
    text: AnnotatedString,
    /** The color of what has no span of its own: an ellipsis that takes an emote's place in cut-off lines. */
    color: Color,
    inlineContent: Map<String, InlineTextContent>,
    lines: ChatTextLines,
    authorClickable: Boolean,
    onSelectMessage: (() -> Unit)?,
    onOpenLink: (String) -> Unit,
    onLayout: (TextLayoutResult) -> Unit,
) {
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var menuLink by remember { mutableStateOf<ChatLinkMenuTarget?>(null) }
    val context = LocalContext.current
    val inlineWithTouchTargets = rememberInlineWithTouchTargets(text, inlineContent)
    Box {
        WithoutMinimumTouchTarget {
            Text(
                text = text,
                color = color,
                inlineContent = inlineWithTouchTargets,
                lineHeight = lines.lineHeight,
                maxLines = lines.maxLines,
                overflow = lines.overflow,
                onTextLayout = {
                    textLayout = it
                    onLayout(it)
                },
                // A folding card lays every line out and cuts them off from the bottom as it closes.
                modifier = lines.foldProgress?.let { progress ->
                    Modifier.revealLines({ textLayout?.getLineBottom(0)?.roundToInt() ?: 0 }, progress)
                } ?: Modifier,
                style = LocalTextStyle.current.copy(
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.None,
                    ),
                ),
            )
        }
        Box(Modifier.matchParentSize()) {
            textLayout?.takeIf { layoutTextMatches(it.layoutInput.text, text) }?.let { layout ->
                WithoutMinimumTouchTarget {
                    ChatLinkTouchTargets(text, layout, authorClickable, onSelectMessage, onLinkMenu = { menuLink = it })
                }
                menuLink?.let { target ->
                    ChatLinkMenuPopup(
                        layout = layout,
                        start = target.start,
                        end = target.end,
                        onOpen = {
                            menuLink = null
                            onOpenLink(target.url)
                        },
                        onCopy = {
                            context.copyChatText(target.url)
                            menuLink = null
                        },
                        onShare = {
                            menuLink = null
                            context.shareChatLink(target.url)
                        },
                        onDismiss = { menuLink = null },
                    )
                }
            }
        }
    }
}

/** Leaves link touch targets at the bounds they ask for; a 48 dp minimum bleeds into adjacent lines and words. */
@Composable
private fun WithoutMinimumTouchTarget(content: @Composable () -> Unit) {
    val viewConfiguration = LocalViewConfiguration.current
    val exact = remember(viewConfiguration) {
        object : ViewConfiguration by viewConfiguration {
            override val minimumTouchTargetSize: DpSize get() = DpSize.Zero
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides exact, content = content)
}

/** Keeps the caller's [LocalViewConfiguration] on badges and emotes when their [Text] turns link padding off. */
@Composable
private fun rememberInlineWithTouchTargets(
    text: AnnotatedString,
    inlineContent: Map<String, InlineTextContent>,
): Map<String, InlineTextContent> {
    val viewConfiguration = LocalViewConfiguration.current
    return remember(text, inlineContent, viewConfiguration) {
        if (inlineContent.isEmpty()) {
            inlineContent
        } else {
            inlineContent.mapValues { [_, item] ->
                InlineTextContent(item.placeholder) { alternateText ->
                    CompositionLocalProvider(LocalViewConfiguration provides viewConfiguration) {
                        item.children(alternateText)
                    }
                }
            }
        }
    }
}

/** A touch target over each name and link: holding a link opens its menu, holding a name selects the message. */
@Composable
private fun ChatLinkTouchTargets(
    text: AnnotatedString,
    layout: TextLayoutResult,
    authorClickable: Boolean,
    onSelectMessage: (() -> Unit)?,
    onLinkMenu: (ChatLinkMenuTarget) -> Unit,
) {
    text.getLinkAnnotations(0, text.length).forEach { range ->
        val link = range.item
        val longPress = chatLinkLongPress(link) ?: return@forEach
        val onClick: (() -> Unit)? = if (longPress == ChatLinkLongPress.SelectMessage && !authorClickable) {
            null
        } else {
            { link.linkInteractionListener?.onClick(link) }
        }
        ChatAuthorTouchTarget(
            layout = layout,
            start = range.start,
            end = range.end,
            onClick = onClick,
            onLongClick = when (longPress) {
                ChatLinkLongPress.SelectMessage -> onSelectMessage
                is ChatLinkLongPress.LinkMenu -> {
                    { onLinkMenu(ChatLinkMenuTarget(longPress.url, range.start, range.end)) }
                }
            },
        )
    }
}

/** The message's GIFs under its text: a tap previews one, and holding it selects the message. */
@Composable
private fun ColumnScope.ChatMessageGifs(
    gifs: List<ChatPart.Gif>,
    visible: Boolean,
    gifSize: Dp,
    actions: ChatMessageTextActions,
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Column {
            gifs.forEach { gif ->
                SharedEmoteImage(
                    url = gif.url,
                    contentDescription = gif.name,
                    size = gifSize,
                    aspectRatio = resolvedEmoteAspectRatio(gif.url, gif.aspectRatio),
                    modifier = Modifier
                        .padding(start = 8.dp, top = 4.dp)
                        .combinedClickable(
                            onLongClick = actions.longClick,
                            onClick = { actions.openGif(gif) },
                        ),
                )
            }
        }
    }
}

/** The emote or GIF of the message shown large. */
@Stable
private class ChatPartPreview {
    var emote by mutableStateOf<ChatPart.Emote?>(null)
    var gif by mutableStateOf<ChatPart.Gif?>(null)
}

@Composable
private fun ChatPartPreviews(preview: ChatPartPreview, onDismiss: () -> Unit) {
    preview.emote?.let { emote ->
        ChatEmotePreview(emote = emote, onDismiss = {
            preview.emote = null
            onDismiss()
        })
    }
    preview.gif?.let { gif ->
        ChatGifPreview(gif = gif, onDismiss = {
            preview.gif = null
            onDismiss()
        })
    }
}

