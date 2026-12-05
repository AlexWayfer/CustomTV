package name.alexwayfer.customtv.ui.settings

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import name.alexwayfer.customtv.BuildConfig
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.AppSettings
import name.alexwayfer.customtv.data.BADGE_LIMIT_ALL
import name.alexwayfer.customtv.data.BadgeCategory
import name.alexwayfer.customtv.data.MAX_BADGE_LIMIT
import name.alexwayfer.customtv.data.MIN_BADGE_LIMIT
import name.alexwayfer.customtv.data.movedBadgeOrder
import sh.calvin.reorderable.ReorderableColumn
import sh.calvin.reorderable.ReorderableListItemScope

/** The slider's place past the largest limit, where every badge shows. */
private const val ALL_BADGES_POSITION = MAX_BADGE_LIMIT + 1

/**
 * How many icons before a chatter's name show before a count of the rest, and which kinds stay. The chat menu opens
 * the settings at this block.
 */
@Composable
internal fun ChatBadgeSettings(settings: AppSettings, viewModel: SettingsViewModel, anchor: SettingsScrollAnchor) {
    Column(modifier = Modifier.settingsScrollAnchor(anchor)) {
        SettingsSection(stringResource(R.string.chat_badges_section))
        BadgeLimitSlider(settings.badgeLimit, viewModel.badges::setBadgeLimit)
        BadgeOrderList(settings.badgeOrder, viewModel.badges::setBadgeOrder)
    }
}

@Composable
private fun BadgeLimitSlider(limit: Int, onChange: (Int) -> Unit) {
    val title = stringResource(R.string.chat_badge_limit)
    val hint = stringResource(R.string.chat_badge_limit_hint)
    val all = stringResource(R.string.chat_badge_limit_all)
    Column(modifier = Modifier.settingsSearchAnchor(title, hint)) {
        SettingsStepSlider(
            title = title,
            valueText = { if (it == ALL_BADGES_POSITION) all else it.toString() },
            value = if (limit == BADGE_LIMIT_ALL) {
                ALL_BADGES_POSITION
            } else {
                limit.coerceIn(MIN_BADGE_LIMIT, MAX_BADGE_LIMIT)
            },
            valueRange = MIN_BADGE_LIMIT.toFloat()..ALL_BADGES_POSITION.toFloat(),
            steps = ALL_BADGES_POSITION - MIN_BADGE_LIMIT - 1,
            resolve = { it.coerceIn(MIN_BADGE_LIMIT, ALL_BADGES_POSITION) },
            onChange = { onChange(if (it == ALL_BADGES_POSITION) BADGE_LIMIT_ALL else it) },
            onPreview = {},
        )
        SettingsHint(hint)
    }
}

/** The kinds of icons, the most important first, which a hold on a row drags to another place. */
@Composable
private fun BadgeOrderList(order: List<BadgeCategory>, onChange: (List<BadgeCategory>) -> Unit) {
    // Moved at once, so the row does not jump back while the store saves the new order.
    var current by remember(order) { mutableStateOf(order) }
    val shown = remember {
        BadgeCategory.entries.filter { it != BadgeCategory.TopChatter || BuildConfig.PREMIUM }.toSet()
    }
    val visible = current.filter { it in shown }
    val haptic = LocalHapticFeedback.current
    val move = { from: Int, to: Int ->
        current = movedBadgeOrder(current, shown, from, to)
        onChange(current)
    }
    val title = stringResource(R.string.chat_badge_order)
    val hint = stringResource(R.string.chat_badge_order_hint)
    Text(
        text = title,
        modifier = Modifier.settingsSearchAnchor(title, hint)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        style = MaterialTheme.typography.bodyLarge,
    )
    SettingsHint(hint)
    ReorderableColumn(
        list = visible,
        onSettle = { from, to -> move(from, to) },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        onMove = { haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
    ) { index, category, dragging ->
        key(category) {
            ReorderableItem {
                BadgeCategoryRow(
                    category = category,
                    dragging = dragging,
                    onMoveUp = if (index > 0) ({ move(index, index - 1) }) else null,
                    onMoveDown = if (index < visible.lastIndex) ({ move(index, index + 1) }) else null,
                )
            }
        }
    }
}

/** A kind of icons, which a hold anywhere on the row starts dragging, so a scroll that starts on it does not. */
@Composable
private fun ReorderableListItemScope.BadgeCategoryRow(
    category: BadgeCategory,
    dragging: Boolean,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
) {
    val haptic = LocalHapticFeedback.current
    val elevation by animateDpAsState(if (dragging) 6.dp else 0.dp, label = "badgeCategoryElevation")
    val moveUp = stringResource(R.string.chatter_labels_move_up)
    val moveDown = stringResource(R.string.chatter_labels_move_down)
    Surface(
        shadowElevation = elevation,
        modifier = Modifier
            .fillMaxWidth()
            .longPressDraggableHandle(
                onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                onDragStopped = { haptic.performHapticFeedback(HapticFeedbackType.GestureEnd) },
            )
            // TalkBack cannot drag, so it moves the row one place with an action.
            .semantics {
                customActions = listOfNotNull(
                    onMoveUp?.let { move -> CustomAccessibilityAction(moveUp) { move(); true } },
                    onMoveDown?.let { move -> CustomAccessibilityAction(moveDown) { move(); true } },
                )
            },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_drag_handle),
                contentDescription = null,
                modifier = Modifier.padding(12.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(stringResource(category.titleRes()), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun SettingsHint(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@StringRes
private fun BadgeCategory.titleRes(): Int = when (this) {
    BadgeCategory.Role -> R.string.chat_badge_category_role
    BadgeCategory.Prediction -> R.string.chat_badge_category_prediction
    BadgeCategory.Label -> R.string.chatter_labels
    BadgeCategory.CustomTv -> R.string.chat_platform_custom_tv
    BadgeCategory.TopChatter -> R.string.chat_badge_category_top_chatter
    BadgeCategory.Subscription -> R.string.chat_badge_category_subscription
    BadgeCategory.OtherTwitch -> R.string.chat_badge_category_other_twitch
    BadgeCategory.ThirdParty -> R.string.chat_badge_category_third_party
}
