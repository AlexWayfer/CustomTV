package name.alexwayfer.customtv.ui.watch

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import name.alexwayfer.customtv.chat.NoBadgeCollapse
import name.alexwayfer.customtv.ui.theme.TwitchTextSecondary
import name.alexwayfer.customtv.ui.watch.chatter.BadgeGap

/** How the icons before chatters' names fold; outside a chat's rows, all of them show. */
internal val LocalBadgeCollapse = staticCompositionLocalOf { NoBadgeCollapse }

/** The count's text size as a share of a badge's height. */
private const val COUNT_TEXT_SHARE = 0.7f

/** About how wide a digit or a plus is, as a share of the text size. */
private const val COUNT_CHAR_WIDTH = 0.62f

private const val HIDDEN_BADGES_KEY = "badges_hidden"

private fun hiddenBadgeCountText(hidden: Int): String = "+$hidden"

/** `+3` after the badges that show, for the [hidden] ones; a tap opens the author's card, which shows them all. */
internal fun AnnotatedString.Builder.appendHiddenBadgeCount(
    hidden: Int,
    sizes: ChatTextSizes,
    inlineContent: MutableMap<String, InlineTextContent>,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    if (hidden == 0) return
    val text = hiddenBadgeCountText(hidden)
    val textSize = (sizes.badgeSlotHeight.value * COUNT_TEXT_SHARE).sp
    val gap = sizes.badgeSlotWidth.value - sizes.badgeSlotHeight.value
    val width = maxOf(sizes.badgeSlotWidth.value, textSize.value * COUNT_CHAR_WIDTH * text.length + gap).sp
    appendInlineContent(HIDDEN_BADGES_KEY, text)
    inlineContent[HIDDEN_BADGES_KEY] = InlineTextContent(
        Placeholder(width, sizes.badgeSlotHeight, PlaceholderVerticalAlign.Center),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (onClick != null) {
                        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            HiddenBadgeCountText(text, textSize)
        }
    }
}

/** `+3` after the badges in a row that shows a name beside them. */
@Composable
internal fun HiddenBadgeCount(hidden: Int, badgeSize: Dp) {
    if (hidden == 0) return
    val textSize = with(LocalDensity.current) { (badgeSize * COUNT_TEXT_SHARE).toSp() }
    Box(modifier = Modifier.padding(end = BadgeGap)) {
        HiddenBadgeCountText(hiddenBadgeCountText(hidden), textSize)
    }
}

@Composable
private fun HiddenBadgeCountText(text: String, textSize: TextUnit) {
    Text(
        text = text,
        color = TwitchTextSecondary,
        fontSize = textSize,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
    )
}
