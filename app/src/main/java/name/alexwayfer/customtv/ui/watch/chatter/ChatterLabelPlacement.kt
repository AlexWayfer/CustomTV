package name.alexwayfer.customtv.ui.watch.chatter

import name.alexwayfer.customtv.data.ChatterLabelIcon
import name.alexwayfer.customtv.data.FADED_CHATTER_LABEL_ALPHA
import name.alexwayfer.customtv.ui.watch.ChatTextSizes

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage

/** The chatter's [labels], as badges after the chat badges. */
internal fun AnnotatedString.Builder.appendChatterLabelBadges(
    labels: List<ChatterLabelIcon>,
    sizes: ChatTextSizes,
    inlineContent: MutableMap<String, InlineTextContent>,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    labels.forEachIndexed { index, label ->
        val key = "chatter_label_$index"
        appendInlineContent(key, label.name)
        inlineContent[key] = badgeInlineContent(
            model = label,
            contentDescription = label.name,
            sizes = sizes,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    }
}

/** The chatter's [labels] as images for a `Row` that shows the name next to its badges. */
@Composable
internal fun ChatterLabelIcons(labels: List<ChatterLabelIcon>, badgeSize: Dp) {
    labels.forEach { label ->
        AsyncImage(
            model = label.image,
            contentDescription = label.name,
            modifier = Modifier
                .padding(end = BadgeGap)
                .size(badgeSize),
            contentScale = ContentScale.Fit,
            alpha = if (label.faded) FADED_CHATTER_LABEL_ALPHA else 1f,
        )
    }
}
