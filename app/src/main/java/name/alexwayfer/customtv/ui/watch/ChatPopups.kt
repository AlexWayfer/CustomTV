package name.alexwayfer.customtv.ui.watch

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.diagnostics.AppLog
import name.alexwayfer.customtv.ui.CopiedNotices
import name.alexwayfer.customtv.ui.components.TextButton
import name.alexwayfer.customtv.ui.components.rememberLastNonNull
import name.alexwayfer.customtv.ui.theme.ChatLink
import name.alexwayfer.customtv.ui.theme.TwitchPurpleText
import name.alexwayfer.customtv.ui.theme.appColors
import name.alexwayfer.customtv.ui.theme.TwitchText
import name.alexwayfer.customtv.ui.theme.TwitchTextSecondary
import kotlin.math.roundToInt

/** Puts a mention of a chatter into the chat's draft; null where the chat has no field to write in. */
internal val LocalOnChatMention = compositionLocalOf<((login: String, displayName: String) -> Unit)?> { null }

/**
 * Shown on a long press on the link at [start] until [end] of the text laid out in [layout]. It sits by the
 * link's end as the message menu sits by the message's: below its last line, at its end edge. Call it inside
 * a box that covers the text exactly.
 */
@Composable
internal fun ChatLinkMenuPopup(
    layout: TextLayoutResult,
    start: Int,
    end: Int,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (start >= end) return
    val density = LocalDensity.current
    val lastLineStart = layout.getLineStart(layout.getLineForOffset(end - 1))
    val bounds = layout.getPathForRange(linkLastLineStart(start, lastLineStart), end).getBounds()
    // A popup places itself by the box it is called in, so this box covers the link's last line.
    Box(
        Modifier
            .offset { IntOffset(bounds.left.roundToInt(), bounds.top.roundToInt()) }
            .size(with(density) { bounds.width.toDp() }, with(density) { bounds.height.toDp() }),
    ) {
        ChatActionPopup(onDismiss) {
            Column(modifier = Modifier.width(IntrinsicSize.Max)) {
                ChatMessageActionRow(
                    icon = painterResource(R.drawable.ic_open_in_new),
                    label = stringResource(R.string.chat_open_link),
                    onClick = onOpen,
                )
                ChatMessageActionRow(
                    icon = painterResource(R.drawable.ic_chat_copy),
                    label = stringResource(R.string.chat_copy),
                    onClick = onCopy,
                )
                ChatMessageActionRow(
                    icon = rememberVectorPainter(Icons.Outlined.Share),
                    label = stringResource(R.string.chat_share_link),
                    onClick = onShare,
                )
            }
        }
    }
}

/**
 * Not focusable, so the message field keeps its focus and the keyboard stays up under it. A touch outside still
 * closes it, but Back reaches the app's window, so a handler here takes it.
 */
@Composable
internal fun ChatActionPopup(
    onDismiss: () -> Unit,
    envelope: IntSize = IntSize.Zero,
    content: @Composable (anchorsBottom: Boolean) -> Unit,
) {
    val positionProvider = remember { ChatCopyPopupPositionProvider() }
    DismissWhenPlayerContentHidden(onDismiss)
    BackHandler(onBack = onDismiss)
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false, clippingEnabled = true),
    ) {
        val anchorsBottom = positionProvider.anchorsBottom
        ChatPopupEnvelope(envelope = envelope, anchorsBottom = anchorsBottom, onDismiss = onDismiss) {
            Surface(
                modifier = Modifier.consumePopupTouches(),
                shape = RoundedCornerShape(8.dp),
                color = appColors.surfaceHighest,
                shadowElevation = 6.dp,
            ) {
                content(anchorsBottom)
            }
        }
    }
}

/**
 * Holds the popup window at [envelope] while a shorter submenu page animates inside it, so switching pages does not
 * resize and shift the Android popup window on every frame.
 */
@Composable
internal fun ChatPopupEnvelope(
    envelope: IntSize,
    anchorsBottom: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier.dismissOutsideSurface(onDismiss),
    ) { measurables, constraints ->
        val placeable = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val width = maxOf(envelope.width.coerceAtMost(constraints.maxWidth), placeable.width)
        val height = maxOf(envelope.height.coerceAtMost(constraints.maxHeight), placeable.height)
        layout(width, height) {
            val x = width - placeable.width
            val y = if (anchorsBottom) height - placeable.height else 0
            placeable.placeRelative(x, y)
        }
    }
}

/** A row of a message's or a link's menu. */
@Composable
internal fun ChatMessageActionRow(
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
                end = ChatMenuActionEndPadding,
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
        )
    }
}

/** Asks before [url] opens outside the app; fades in when a link is chosen and out once it is answered. */
@Composable
internal fun ChatOpenLinkOverlay(
    url: String?,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val shownUrl = rememberLastNonNull(url)
    // Registered only while asking, so it is the newest handler and takes Back before the panels under it.
    if (url != null) BackHandler(onBack = onDismiss)
    AnimatedVisibility(visible = url != null, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.54f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.padding(horizontal = 28.dp).blockClicks(),
                color = appColors.surfaceAlt,
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(modifier = Modifier.padding(start = 20.dp, top = 18.dp, end = 12.dp, bottom = 8.dp)) {
                    Text(
                        text = stringResource(R.string.chat_open_link_title),
                        color = TwitchText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    Text(
                        text = shownUrl.orEmpty(),
                        color = ChatLink,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 12.dp, end = 8.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.cancel), color = TwitchTextSecondary)
                        }
                        TextButton(onClick = { url?.let(onOpen) }) {
                            Text(
                                stringResource(R.string.chat_open_link),
                                color = TwitchPurpleText,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Where the part of a link on its last line starts: the link's own start when it fits on one line. */
internal fun linkLastLineStart(linkStart: Int, lastLineStart: Int): Int = maxOf(linkStart, lastLineStart)

internal fun Context.copyChatText(text: String) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    @Suppress("UsePropertyAccessSyntax") // The nullable getter and non-null setter have different types.
    clipboard.setPrimaryClip(ClipData.newPlainText("chat", text))
    CopiedNotices.copied()
}

internal fun Context.shareChatLink(url: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    try {
        startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (error: ActivityNotFoundException) {
        AppLog.w("ChatLink", "share failed ${error.javaClass.simpleName}")
    }
}

private fun Modifier.consumePopupTouches(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!down.isConsumed) down.consume()
    }
}

private fun Modifier.dismissOutsideSurface(onDismiss: () -> Unit): Modifier = pointerInput(onDismiss) {
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        onDismiss()
    }
}

private class ChatCopyPopupPositionProvider : PopupPositionProvider {
    private var placeAbove: Boolean? = null
    var anchorsBottom by mutableStateOf(false)
        private set

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val placement = chatCopyPopupPlacement(anchorBounds, windowSize, layoutDirection, popupContentSize, placeAbove)
        placeAbove = placement.above
        anchorsBottom = placement.anchorsBottom
        return placement.offset
    }
}
