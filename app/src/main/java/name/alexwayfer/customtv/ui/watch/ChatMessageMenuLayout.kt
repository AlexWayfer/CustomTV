package name.alexwayfer.customtv.ui.watch

import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import name.alexwayfer.customtv.R

internal val ChatMenuRowStartPadding = 12.dp
internal val ChatMenuActionEndPadding = 16.dp
internal val ChatMenuSubmenuEndPadding = 10.dp
internal val ChatMenuRowVerticalPadding = 10.dp
internal val ChatMenuRowIconSize = 18.dp
internal val ChatMenuRowIconSpacing = 8.dp
internal val ChatMenuRowFontSize = 14.sp

/**
 * Measures the widest and tallest page [ChatMessageCopyPopup] can open for this message, so the popup window picks its
 * side once and keeps one window size while submenus slide inside it.
 */
@Composable
internal fun rememberChatMessageMenuEnvelope(
    hasReply: Boolean,
    hasMention: Boolean,
    copy: ChatMessageCopyActions?,
    moderation: List<ChatMessageMenuAction>,
): IntSize {
    val textMeasurer = rememberTextMeasurer()
    val baseStyle = LocalTextStyle.current
    val density = LocalDensity.current
    val replyLabel = stringResource(R.string.chat_reply)
    val mentionLabel = stringResource(R.string.chat_mention)
    val copyLabel = stringResource(R.string.chat_copy)
    val copyTitle = stringResource(R.string.chat_copy_title)
    val withoutNick = stringResource(R.string.chat_copy_without_nick)
    val withNick = stringResource(R.string.chat_copy_with_nick)
    val andPaste = stringResource(R.string.chat_copy_and_paste)
    val moderationLabel = stringResource(R.string.moderation_section)
    val moderationLabels = moderation.map { it.label }
    return remember(
        textMeasurer,
        baseStyle,
        density,
        hasReply,
        hasMention,
        copy != null,
        copy?.onAndPaste != null,
        replyLabel,
        mentionLabel,
        copyLabel,
        copyTitle,
        withoutNick,
        withNick,
        andPaste,
        moderationLabel,
        moderationLabels,
    ) {
        val metrics = ChatMenuRowMetrics(textMeasurer, baseStyle, density)
        val hasPrimaryRows = hasReply || hasMention || copy != null
        val mainRows = buildList {
            if (hasReply) add(metrics.actionRow(replyLabel))
            if (hasMention) add(metrics.actionRow(mentionLabel))
            if (copy != null) add(metrics.submenuRow(copyLabel))
            if (moderationLabels.isNotEmpty()) add(metrics.submenuRow(moderationLabel))
        }
        val mainDivider = if (moderationLabels.isNotEmpty() && hasPrimaryRows) metrics.dividerPx else 0
        combinePages(
            buildList {
                add(stackRows(mainRows, extraHeightPx = mainDivider))
                if (copy != null) {
                    add(
                        metrics.copyPage(
                            title = copyTitle,
                            withoutNick = withoutNick,
                            withNick = withNick,
                            andPaste = andPaste.takeIf { copy.onAndPaste != null },
                        ),
                    )
                }
                if (moderationLabels.isNotEmpty()) {
                    add(metrics.moderationPage(moderationLabel, moderationLabels))
                }
            },
        )
    }
}

internal fun chatMessageMenuSizeTransform(): SizeTransform = SizeTransform { initialSize, targetSize ->
    val stiffness = if (targetSize.height > initialSize.height) {
        Spring.StiffnessMedium
    } else {
        Spring.StiffnessMediumLow
    }
    spring(stiffness = stiffness, visibilityThreshold = IntSize.VisibilityThreshold)
}

internal fun Modifier.exactMenuWidthPx(widthPx: Int): Modifier = layout { measurable, constraints ->
    val fixed = widthPx.coerceIn(constraints.minWidth, constraints.maxWidth)
    val placeable = measurable.measure(constraints.copy(minWidth = fixed, maxWidth = fixed))
    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
}

private fun combinePages(pages: List<IntSize>): IntSize = IntSize(
    width = pages.maxOfOrNull { it.width } ?: 0,
    height = pages.maxOfOrNull { it.height } ?: 0,
)

private fun stackRows(rows: List<IntSize>, extraHeightPx: Int = 0): IntSize = IntSize(
    width = rows.maxOfOrNull { it.width } ?: 0,
    height = rows.sumOf { it.height } + extraHeightPx,
)

private class ChatMenuRowMetrics(
    private val textMeasurer: TextMeasurer,
    baseStyle: TextStyle,
    density: Density,
) {
    private val itemStyle = baseStyle.merge(TextStyle(fontSize = ChatMenuRowFontSize, fontWeight = FontWeight.Medium))
    private val headerStyle =
        baseStyle.merge(TextStyle(fontSize = ChatMenuRowFontSize, fontWeight = FontWeight.SemiBold))
    val dividerPx = with(density) { DividerDefaults.Thickness.roundToPx() }
    private val iconPx = with(density) { ChatMenuRowIconSize.roundToPx() }
    private val gapPx = with(density) { ChatMenuRowIconSpacing.roundToPx() }
    private val verticalPadPx = with(density) { ChatMenuRowVerticalPadding.roundToPx() } * 2
    private val actionChromePx =
        with(density) { ChatMenuRowStartPadding.roundToPx() + ChatMenuActionEndPadding.roundToPx() } + iconPx + gapPx
    private val submenuChromePx =
        with(density) { ChatMenuRowStartPadding.roundToPx() + ChatMenuSubmenuEndPadding.roundToPx() } +
            (iconPx + gapPx) * 2

    fun actionRow(label: String): IntSize = measureRow(label, itemStyle, actionChromePx)

    fun submenuRow(label: String): IntSize = measureRow(label, itemStyle, submenuChromePx)

    fun copyPage(title: String, withoutNick: String, withNick: String, andPaste: String?): IntSize = stackRows(
        buildList {
            add(headerWithDivider(title))
            add(actionRow(withoutNick))
            add(actionRow(withNick))
            if (andPaste != null) add(actionRow(andPaste))
        },
    )

    fun moderationPage(title: String, labels: List<String>): IntSize = stackRows(
        buildList {
            add(headerWithDivider(title))
            for (label in labels) add(actionRow(label))
        },
    )

    private fun headerWithDivider(title: String): IntSize {
        val row = measureRow(title, headerStyle, actionChromePx)
        return IntSize(row.width, row.height + dividerPx)
    }

    private fun measureRow(text: String, style: TextStyle, chromePx: Int): IntSize {
        val size = textMeasurer.measure(text = text, style = style, softWrap = false).size
        return IntSize(
            width = chromePx + size.width,
            height = verticalPadPx + maxOf(iconPx, size.height),
        )
    }
}
