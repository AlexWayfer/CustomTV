package name.alexwayfer.customtv.ui.watch

import name.alexwayfer.customtv.ui.watch.player.HEADER_FADE_OUT_MS
import name.alexwayfer.customtv.ui.watch.player.HEADER_SIZE_MS
import name.alexwayfer.customtv.ui.watch.player.HeaderEmphasizedAccelerate
import name.alexwayfer.customtv.ui.watch.player.HeaderEmphasizedDecelerate
import name.alexwayfer.customtv.ui.watch.player.HeaderFadeIn
import name.alexwayfer.customtv.ui.watch.player.HeaderFadeOut
import name.alexwayfer.customtv.ui.watch.player.HeaderPanelEasing
import name.alexwayfer.customtv.ui.watch.player.StreamLiveMeta

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.VerticalAlignmentLine
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.ChannelFollowStatus
import name.alexwayfer.customtv.data.ChannelProfile
import name.alexwayfer.customtv.data.ChannelSubscriptionStatus
import name.alexwayfer.customtv.data.TwitchCategory
import name.alexwayfer.customtv.data.showsFollowButton
import name.alexwayfer.customtv.data.showsSubscribeButton
import name.alexwayfer.customtv.ui.components.ChannelAvatar
import name.alexwayfer.customtv.ui.components.StreamTagPill
import name.alexwayfer.customtv.ui.components.collapsibleTextMaxLines
import name.alexwayfer.customtv.ui.components.revealLines
import name.alexwayfer.customtv.ui.theme.ChatLink
import name.alexwayfer.customtv.ui.theme.TwitchText
import name.alexwayfer.customtv.ui.theme.TwitchTextSecondary
import name.alexwayfer.customtv.ui.theme.appColors
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
internal fun StreamInfoPanel(
    channel: String,
    profile: ChannelProfile,
    title: String?,
    tags: List<String>,
    category: TwitchCategory?,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenProfile: () -> Unit,
    /** Opens the category in Explore from the panel shown whole; null where Explore is missing. */
    onOpenCategory: ((TwitchCategory) -> Unit)?,
    meta: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: @Composable () -> Unit = {},
    containerColor: Color = appColors.surface,
    subtitle: String? = null,
    /** Room the content keeps beyond its own padding, such as from the screen's rounded corners. */
    contentPadding: PaddingValues = PaddingValues(),
) {
    val displayName = profile.displayName
    val transition = updateTransition(expanded, label = "channelHeader")
    // Closing fades the details out with the player chrome before the panel's slow settle leaves the title line
    // lingering in the top margin; opening fades them in along the full slide. Read only in layout and drawing.
    val sizeProgress = transition.animateFloat({ HeaderPanelSizeSpec }, label = "headerSize") { if (it) 1f else 0f }
    val contentAlpha = transition.animateFloat(
        transitionSpec = { if (targetState) HeaderPanelSizeSpec else HeaderCollapseFadeSpec },
        label = "headerAlpha",
    ) { if (it) 1f else 0f }
    val showExpandedContent = transition.currentState || transition.targetState
    val fadeModifier = Modifier.graphicsLayer { alpha = contentAlpha.value }
    StreamInfoLayout(
        showExpandedContent = showExpandedContent,
        progress = { sizeProgress.value },
        avatar = {
            ChannelAvatar(
                channel = channel,
                profile = profile,
                size = HeaderAvatarSize,
                modifier = fadeModifier.clip(CircleShape).clickable(role = Role.Button, onClick = onOpenProfile),
            )
        },
        channelName = {
            Text(
                text = displayName,
                modifier = fadeModifier.clickable(role = Role.Button, onClick = onOpenProfile),
                color = TwitchText,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingAction = { Box(modifier = fadeModifier) { trailingAction() } },
        titleBlock = { HeaderTitleBlock(title, subtitle, fadeModifier) },
        categoryLabel = {
            val openable = if (onOpenCategory != null) panelCategoryToOpen(category, expanded) else null
            HeaderBottomLabel(
                label = category?.name ?: displayName.takeIf { !showExpandedContent },
                expanded = showExpandedContent,
                progress = { sizeProgress.value },
                onClick = openable?.let { target -> { onOpenCategory?.invoke(target) } },
            )
        },
        meta = meta,
        tagsBlock = {
            if (tags.isNotEmpty()) {
                StreamTags(tags, modifier = fadeModifier)
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor)
            // What slides up out of the panel goes under its top edge, not under its padding.
            .clipToBounds()
            .clickable(onClick = onToggle)
            .padding(contentPadding),
    )
}

/**
 * Centers [avatar] vertically beside [channelName] and [titleBlock], places [categoryLabel] and [tagsBlock]
 * underneath with [meta] anchored in the bottom-right corner (on the last tag row when room permits), and shifts
 * the upper content up at one speed while [meta] rides the rising bottom-right corner into the collapsed row.
 */
@Composable
private fun StreamInfoLayout(
    showExpandedContent: Boolean,
    progress: () -> Float,
    avatar: @Composable () -> Unit,
    channelName: @Composable () -> Unit,
    trailingAction: @Composable () -> Unit,
    titleBlock: @Composable () -> Unit,
    categoryLabel: @Composable () -> Unit,
    meta: @Composable () -> Unit,
    tagsBlock: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val onActionsCenterY = LocalStreamInfoActionsCenterY.current
    val actionsEndRoom = LocalStreamInfoActionsEndRoom.current
    Layout(
        content = {
            Box { categoryLabel() }
            Box { meta() }
            if (showExpandedContent) {
                Box { avatar() }
                Box { channelName() }
                Box { trailingAction() }
                Box { titleBlock() }
                Box { tagsBlock() }
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        if (!showExpandedContent) {
            with(StreamInfoMeasurer) { measureCollapsed(measurables, constraints) }
        } else {
            with(StreamInfoMeasurer) {
                measureExpanded(measurables, constraints, progress(), actionsEndRoom, onActionsCenterY)
            }
        }
    }
}

private class BaselineRow(left: Placeable, right: Placeable, line: HorizontalAlignmentLine) {
    val leftOffset: Int
    val rightOffset: Int
    val height: Int

    init {
        val leftBase = left[line]
        val rightBase = right[line]
        val align = leftBase != AlignmentLine.Unspecified && rightBase != AlignmentLine.Unspecified
        leftOffset = if (align) maxOf(0, rightBase - leftBase) else 0
        rightOffset = if (align) maxOf(0, leftBase - rightBase) else 0
        height = maxOf(left.height + leftOffset, right.height + rightOffset)
    }
}

private class ExpandedHeaderPlacement(
    val avatarY: Int,
    val rightY: Int,
    val categoryY: Int,
    val tagsY: Int,
    val metaY: Int,
    val contentHeight: Int,
)

private object StreamInfoMeasurer {
    fun MeasureScope.measureCollapsed(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val totalWidth = constraints.maxWidth
        val topOffset = StreamInfoTopPadding.roundToPx() + CollapsedRowExtraTop.roundToPx()
        val bottomPad = HeaderBottomPadding.roundToPx()
        val sidePad = HeaderSidePadding.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val innerWidth = (totalWidth - sidePad * 2).coerceAtLeast(0)
        val slots = measurables.iterator()
        val categoryMeasurable = slots.next()
        val metaPlaceable = slots.next().measure(loose.copy(maxWidth = innerWidth))
        val categoryPlaceable = categoryMeasurable.measure(
            loose.copy(maxWidth = (innerWidth - metaPlaceable.width).coerceAtLeast(0)),
        )
        val collapsed = BaselineRow(categoryPlaceable, metaPlaceable, FirstBaseline)
        return layout(totalWidth, topOffset + collapsed.height + bottomPad) {
            categoryPlaceable.placeRelative(sidePad, topOffset + collapsed.leftOffset)
            metaPlaceable.placeRelative(totalWidth - sidePad - metaPlaceable.width, topOffset + collapsed.rightOffset)
        }
    }

    fun MeasureScope.measureExpanded(
        measurables: List<Measurable>,
        constraints: Constraints,
        fraction: Float,
        actionsEndRoom: Dp,
        onActionsCenterY: ((Int) -> Unit)?,
    ): MeasureResult {
        val totalWidth = constraints.maxWidth
        val topPad = StreamInfoTopPadding.roundToPx()
        val sidePad = HeaderSidePadding.roundToPx()
        val collapsedTop = CollapsedRowExtraTop.roundToPx()
        val avatarStart = HeaderAvatarStartPadding.roundToPx()
        val rightStart = avatarStart + HeaderAvatarSlotWidth.roundToPx()
        val rightSpan = totalWidth - rightStart
        val extraActionsEnd = actionsEndRoom.roundToPx()
        val actionsEndPad = HeaderActionsEndPadding.roundToPx() + extraActionsEnd
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val slots = measurables.iterator()
        val categoryMeasurable = slots.next()
        val metaPlaceable = slots.next().measure(loose.copy(maxWidth = (totalWidth - sidePad * 2).coerceAtLeast(0)))
        val avatarPlaceable = slots.next().measure(loose)
        val nameMeasurable = slots.next()
        val actionsMaxWidth = (rightSpan - actionsEndPad).coerceAtLeast(0)
        val actionsPlaceable = slots.next().measure(loose.copy(maxWidth = actionsMaxWidth))
        val nameMaxWidth = (rightSpan - sidePad - extraActionsEnd - actionsPlaceable.width).coerceAtLeast(0)
        val namePlaceable = nameMeasurable.measure(loose.copy(maxWidth = nameMaxWidth))
        val rightWidth = (rightSpan - sidePad).coerceAtLeast(0)
        val fixedRight = Constraints(minWidth = rightWidth, maxWidth = rightWidth)
        val titlePlaceable = slots.next().measure(fixedRight)
        val tagsPlaceable = slots.next().measure(fixedRight)
        val categoryStart = lerpPx(sidePad, rightStart, fraction)
        val metaShare = if (tagsPlaceable.height == 0) 1f else 1f - fraction
        val categoryMaxWidth =
            (totalWidth - categoryStart - sidePad - (metaPlaceable.width * metaShare).roundToInt()).coerceAtLeast(0)
        val categoryPlaceable = categoryMeasurable.measure(loose.copy(maxWidth = categoryMaxWidth))
        val collapsed = BaselineRow(categoryPlaceable, metaPlaceable, FirstBaseline)
        val nameAndTitleHeight = namePlaceable.height + titlePlaceable.height
        val expanded = expandedHeaderPlacement(
            avatarPlaceable.height, nameAndTitleHeight, categoryPlaceable, tagsPlaceable, metaPlaceable,
        )
        val contentHeight = lerpPx(collapsedTop + collapsed.height, expanded.contentHeight, fraction)
        val shiftUp = ((1f - fraction) * (expanded.categoryY - (collapsedTop + collapsed.leftOffset))).roundToInt()
        val actionsCenterY = topPad + expanded.rightY + namePlaceable.height / 2 - shiftUp
        onActionsCenterY?.invoke(actionsCenterY)
        val metaY = lerpPx(collapsedTop + collapsed.rightOffset, expanded.metaY, fraction)
        return layout(totalWidth, topPad + contentHeight + HeaderBottomPadding.roundToPx()) {
            avatarPlaceable.placeRelative(avatarStart, topPad + expanded.avatarY - shiftUp)
            namePlaceable.placeRelative(rightStart, topPad + expanded.rightY - shiftUp)
            titlePlaceable.placeRelative(rightStart, topPad + expanded.rightY + namePlaceable.height - shiftUp)
            tagsPlaceable.placeRelative(rightStart, topPad + expanded.tagsY - shiftUp)
            actionsPlaceable.placeRelative(
                totalWidth - actionsEndPad - actionsPlaceable.width,
                actionsCenterY - actionsPlaceable.height / 2,
            )
            categoryPlaceable.placeRelative(categoryStart, topPad + expanded.categoryY - shiftUp)
            metaPlaceable.placeRelative(totalWidth - sidePad - metaPlaceable.width, topPad + metaY)
        }
    }
}

private fun lerpPx(from: Int, to: Int, fraction: Float): Int = from + ((to - from) * fraction).roundToInt()

private fun MeasureScope.expandedHeaderPlacement(
    avatarHeight: Int,
    nameAndTitleHeight: Int,
    categoryPlaceable: Placeable,
    tagsPlaceable: Placeable,
    metaPlaceable: Placeable,
): ExpandedHeaderPlacement {
    val headerBlockHeight = maxOf(avatarHeight, nameAndTitleHeight)
    val avatarY = (headerBlockHeight - avatarHeight) / 2
    val rightY = (headerBlockHeight - nameAndTitleHeight) / 2
    val belowTitleY = rightY + nameAndTitleHeight + HeaderCategoryTopGap.roundToPx()
    if (tagsPlaceable.height == 0) {
        val row = BaselineRow(categoryPlaceable, metaPlaceable, LastBaseline)
        val bottomExtent = if (row.height > 0) belowTitleY + row.height else rightY + nameAndTitleHeight
        return ExpandedHeaderPlacement(
            avatarY = avatarY,
            rightY = rightY,
            categoryY = belowTitleY + row.leftOffset,
            tagsY = bottomExtent,
            metaY = belowTitleY + row.rightOffset,
            contentHeight = maxOf(headerBlockHeight, bottomExtent),
        )
    }
    val tagsY = if (categoryPlaceable.height > 0) {
        belowTitleY + categoryPlaceable.height
    } else {
        rightY + nameAndTitleHeight
    }
    val lastTagEnd = tagsPlaceable[LastTagRowEnd]
    val fitsOnLastTagRow = lastTagEnd != AlignmentLine.Unspecified &&
        lastTagEnd + HeaderMetaStartGap.roundToPx() + metaPlaceable.width <= tagsPlaceable.width
    val metaY = when {
        metaPlaceable.height == 0 -> tagsY
        fitsOnLastTagRow -> {
            val tagsBase = tagsPlaceable[LastBaseline]
            val metaBase = metaPlaceable[LastBaseline]
            if (tagsBase != AlignmentLine.Unspecified && metaBase != AlignmentLine.Unspecified) {
                tagsY + tagsBase - metaBase
            } else {
                tagsY + tagsPlaceable.height - metaPlaceable.height
            }
        }
        else -> tagsY + tagsPlaceable.height + TagPillVerticalGap.roundToPx()
    }
    val bottomExtent = maxOf(tagsY + tagsPlaceable.height, metaY + metaPlaceable.height)
    return ExpandedHeaderPlacement(
        avatarY = avatarY,
        rightY = rightY,
        categoryY = belowTitleY,
        tagsY = tagsY,
        metaY = metaY,
        contentHeight = maxOf(headerBlockHeight, bottomExtent),
    )
}

/** The stream's title and an optional secondary line, such as who cut a clip, under the channel row. */
@Composable
private fun HeaderTitleBlock(
    title: String?,
    subtitle: String?,
    modifier: Modifier = Modifier,
) {
    if (title == null && subtitle == null) return
    Column(modifier = modifier.padding(top = HeaderTitleTopPadding)) {
        title?.let { streamTitle ->
            Text(
                text = streamTitle,
                color = TwitchText,
                fontSize = 13.sp,
            )
        }
        subtitle?.let { line ->
            Text(
                text = line,
                modifier = if (title != null) Modifier.padding(top = 2.dp) else Modifier,
                color = TwitchTextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val LastTagRowEnd = VerticalAlignmentLine(::max)

@Composable
private fun StreamTags(tags: List<String>, modifier: Modifier = Modifier) {
    Layout(
        content = { tags.forEach { tag -> StreamTagPill(tag) } },
        modifier = modifier.padding(top = HeaderTagsTopPadding),
    ) { measurables, constraints ->
        val hGap = TagPillHorizontalGap.roundToPx()
        val vGap = TagPillVerticalGap.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        var x = 0
        var y = 0
        var rowHeight = 0
        var lastRowEnd = 0
        val xs = IntArray(placeables.size)
        val ys = IntArray(placeables.size)
        placeables.forEachIndexed { index, placeable ->
            if (x > 0 && x + placeable.width > constraints.maxWidth) {
                y += rowHeight + vGap
                x = 0
                rowHeight = 0
            }
            xs[index] = x
            ys[index] = y
            x += placeable.width + hGap
            lastRowEnd = x - hGap
            rowHeight = maxOf(rowHeight, placeable.height)
        }
        val totalHeight = if (placeables.isEmpty()) 0 else y + rowHeight
        val lastBaseline = placeables.lastOrNull()?.let { last ->
            val baseline = last[LastBaseline]
            if (baseline != AlignmentLine.Unspecified) y + baseline else totalHeight
        } ?: 0
        layout(
            width = constraints.maxWidth,
            height = totalHeight,
            alignmentLines = mapOf(LastTagRowEnd to lastRowEnd, LastBaseline to lastBaseline),
        ) {
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(xs[index], ys[index])
            }
        }
    }
}

/**
 * The category under the title, or the name in the collapsed panel; [progress] is the panel's opening. [onClick] opens
 * the category; without it a tap goes to the panel.
 */
@Composable
private fun HeaderBottomLabel(
    label: String?,
    expanded: Boolean,
    progress: () -> Float,
    onClick: (() -> Unit)?,
) {
    val openLabel = stringResource(R.string.stream_category_open)
    // A category that opens is in the link color; it fades as the panel closes and the tap goes to the panel.
    val color by animateColorAsState(
        targetValue = if (onClick != null) ChatLink else TwitchTextSecondary,
        animationSpec = tween(HEADER_SIZE_MS, easing = HeaderPanelEasing),
        label = "headerBottomLabelColor",
    )
    // A recording's category changes with its chapters: the old one fades out as the new one
    // fades in, and the row takes the new height at the panel's own pace.
    AnimatedContent(
        targetState = label,
        transitionSpec = {
            (HeaderFadeIn togetherWith HeaderFadeOut).using(
                SizeTransform { _, _ -> tween(HEADER_SIZE_MS, easing = HeaderEmphasizedDecelerate) },
            )
        },
        label = "headerBottomLabel",
    ) { shownLabel ->
        if (shownLabel == null) return@AnimatedContent
        // Every line stays laid out while the panel moves, and the panel's progress reveals them
        // from the first line down, so a closing panel cuts them off as it shrinks, not at once.
        var firstLineBottomPx by remember { mutableIntStateOf(0) }
        Text(
            text = shownLabel,
            color = color,
            fontSize = 12.sp,
            maxLines = collapsibleTextMaxLines(expanded),
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout -> firstLineBottomPx = layout.getLineBottom(0).roundToInt() },
            // The row stretches the label to the meta; the tap and its ripple keep to the text.
            modifier = Modifier
                .wrapContentWidth(Alignment.Start)
                .revealLines({ firstLineBottomPx }, progress)
                .padding(end = 8.dp)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(onClickLabel = openLabel, role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                ),
        )
    }
}

@Composable
internal fun ChannelHeader(
    channel: String,
    profile: ChannelProfile,
    expanded: Boolean,
    onToggle: () -> Unit,
    onViewersClick: (() -> Unit)?,
    onOpenProfile: () -> Unit,
    onOpenCategory: ((TwitchCategory) -> Unit)?,
    followStatus: ChannelFollowStatus,
    followAction: FollowAction,
    onOpenSettings: () -> Unit,
    onHeldChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subscriptionStatus: ChannelSubscriptionStatus = ChannelSubscriptionStatus.Unavailable,
    onSubscribeClick: () -> Unit = {},
    containerColor: Color = appColors.surface,
    showTags: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(),
) {
    StreamInfoPanel(
        modifier = modifier,
        contentPadding = contentPadding,
        channel = channel,
        profile = profile,
        title = profile.streamTitle,
        tags = if (showTags) profile.tags else emptyList(),
        category = profile.categoryName?.let { name ->
            TwitchCategory(name, profile.categoryBoxArtUrl, profile.categoryId)
        },
        expanded = expanded,
        onToggle = onToggle,
        onOpenProfile = onOpenProfile,
        onOpenCategory = onOpenCategory,
        meta = {
            StreamLiveMeta(
                profile.streamStartedAtMillis,
                profile.viewerCount,
                profile.sharedViewerCount,
                onViewersClick = onViewersClick,
            )
        },
        trailingAction = {
            ChannelHeaderActions(
                channelId = profile.id,
                followStatus = followStatus,
                followAction = followAction,
                subscriptionStatus = subscriptionStatus,
                onSubscribeClick = onSubscribeClick,
                onOpenSettings = onOpenSettings,
                onHeldChange = onHeldChange,
            )
        },
        containerColor = containerColor,
    )
}

@Composable
private fun ChannelHeaderActions(
    channelId: String?,
    followStatus: ChannelFollowStatus,
    followAction: FollowAction,
    subscriptionStatus: ChannelSubscriptionStatus,
    onSubscribeClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onHeldChange: (Boolean) -> Unit,
) {
    // The star precedes the heart so a subscription read does not shift the follow buttons;
    // the bell shows beside the heart only while the channel is followed.
    Row {
        HeaderActionReveal(visible = subscriptionStatus.showsSubscribeButton) {
            SubscribeButton(
                subscribed = subscriptionStatus == ChannelSubscriptionStatus.Subscribed,
                onClick = onSubscribeClick,
            )
        }
        HeaderActionReveal(visible = followStatus.showsFollowButton) {
            FollowButton(followStatus == ChannelFollowStatus.Following, followAction)
        }
        HeaderActionReveal(visible = followStatus == ChannelFollowStatus.Following) {
            ChannelAlertsButton(channelId, onOpenSettings, onHeldChange)
        }
    }
}

@Composable
private fun HeaderActionReveal(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(HEADER_ACTION_REVEAL_MS, easing = FastOutSlowInEasing)) +
            scaleIn(HeaderActionScaleSpring, initialScale = 0f) +
            expandHorizontally(
                tween(HEADER_SIZE_MS, easing = HeaderEmphasizedDecelerate),
                expandFrom = Alignment.End,
                clip = false,
            ),
        exit = HeaderFadeOut +
            scaleOut(
                tween(HEADER_FADE_OUT_MS, easing = FastOutLinearInEasing),
                targetScale = 0f,
            ) +
            shrinkHorizontally(
                tween(HEADER_SIZE_MS, easing = HeaderEmphasizedAccelerate),
                shrinkTowards = Alignment.End,
                clip = false,
            ),
    ) {
        content()
    }
}

private const val HEADER_ACTION_REVEAL_MS = 220

private val HeaderActionScaleSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMediumLow,
)

private val HeaderPanelSizeSpec = tween<Float>(HEADER_SIZE_MS, easing = HeaderPanelEasing)
private val HeaderCollapseFadeSpec = tween<Float>(HEADER_FADE_OUT_MS, easing = FastOutLinearInEasing)

/** How far the stream info's content sits below the panel's top. */
internal val StreamInfoTopPadding = 10.dp

/** Reports the vertical middle of the channel name and trailing action buttons row in an expanded [StreamInfoPanel]. */
internal val LocalStreamInfoActionsCenterY = staticCompositionLocalOf<((Int) -> Unit)?> { null }

/** Extra end room kept on the channel name and trailing action buttons row for overlaid corner controls. */
internal val LocalStreamInfoActionsEndRoom = staticCompositionLocalOf { 0.dp }
private val CollapsedRowExtraTop = 2.dp
private val HeaderBottomPadding = 12.dp
private val HeaderSidePadding = 14.dp
private val HeaderTitleTopPadding = 6.dp
private val HeaderCategoryTopGap = 4.dp
private val HeaderTagsTopPadding = 8.dp
private val HeaderMetaStartGap = 8.dp
private val TagPillHorizontalGap = 2.dp
private val TagPillVerticalGap = 4.dp

/**
 * A round avatar recedes slightly from a straight text margin, and a trailing 40 dp icon button
 * already holds 10 dp of empty room around its glyph.
 */
private val HeaderAvatarStartPadding = 13.dp
private val HeaderActionsEndPadding = 4.dp
private val HeaderAvatarSize = 40.dp
private val HeaderAvatarEndPadding = 10.dp
private val HeaderAvatarSlotWidth = HeaderAvatarSize + HeaderAvatarEndPadding
