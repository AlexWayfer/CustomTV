package name.alexwayfer.customtv.ui.watch

import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.chat.MAX_CHAT_TEXT_SIZE
import name.alexwayfer.customtv.chat.MIN_CHAT_TEXT_SIZE
import name.alexwayfer.customtv.chat.chatTextSizeFromStored
import name.alexwayfer.customtv.data.BADGE_LIMIT_ALL
import name.alexwayfer.customtv.data.badgeLimitFromStored
import name.alexwayfer.customtv.ui.settings.SettingsStepSlider
import name.alexwayfer.customtv.ui.watch.composer.BadgeSettingsShortcut

/** Opens the chat appearance subpage with colors, timestamps, badges, text size, and smooth scroll. */
@Composable
internal fun ChatAppearanceRow(
    readableColors: Boolean,
    timestamps: Boolean,
    textSize: Int,
    smoothChatScroll: Boolean,
    badgeSettings: BadgeSettingsShortcut?,
    onReadableColorsChange: (Boolean) -> Unit,
    onTimestampsChange: (Boolean) -> Unit,
    onTextSizeChange: (Int) -> Unit,
    onSmoothChatScrollChange: (Boolean) -> Unit,
    openSubpage: (ChatMenuSubpage) -> Unit,
) {
    val latestReadableColors by rememberUpdatedState(readableColors)
    val latestTimestamps by rememberUpdatedState(timestamps)
    val latestTextSize by rememberUpdatedState(textSize)
    val latestSmoothChatScroll by rememberUpdatedState(smoothChatScroll)
    val latestBadgeSettings by rememberUpdatedState(badgeSettings)
    val latestOnReadableColorsChange by rememberUpdatedState(onReadableColorsChange)
    val latestOnTimestampsChange by rememberUpdatedState(onTimestampsChange)
    val latestOnTextSizeChange by rememberUpdatedState(onTextSizeChange)
    val latestOnSmoothChatScrollChange by rememberUpdatedState(onSmoothChatScrollChange)
    val page = remember {
        ChatMenuSubpage(R.string.chat_appearance) {
            ChatAppearancePage(
                readableColors = latestReadableColors,
                timestamps = latestTimestamps,
                textSize = latestTextSize,
                smoothChatScroll = latestSmoothChatScroll,
                badgeSettings = latestBadgeSettings,
                onReadableColorsChange = latestOnReadableColorsChange,
                onTimestampsChange = latestOnTimestampsChange,
                onTextSizeChange = latestOnTextSizeChange,
                onSmoothChatScrollChange = latestOnSmoothChatScrollChange,
            )
        }
    }
    ChatSettingsRow(
        label = stringResource(R.string.chat_appearance),
        icon = painterResource(R.drawable.ic_palette),
        modifier = Modifier.clickable(role = Role.Button) { openSubpage(page) },
        trailing = { ChatMenuSubpageArrow() },
    )
}

@Composable
private fun ChatAppearancePage(
    readableColors: Boolean,
    timestamps: Boolean,
    textSize: Int,
    smoothChatScroll: Boolean,
    badgeSettings: BadgeSettingsShortcut?,
    onReadableColorsChange: (Boolean) -> Unit,
    onTimestampsChange: (Boolean) -> Unit,
    onTextSizeChange: (Int) -> Unit,
    onSmoothChatScrollChange: (Boolean) -> Unit,
) {
    ChatSettingsToggle(
        label = stringResource(R.string.readable_colors),
        icon = painterResource(R.drawable.ic_contrast),
        checked = readableColors,
        onCheckedChange = onReadableColorsChange,
    )
    ChatSettingsToggle(
        label = stringResource(R.string.timestamps),
        icon = painterResource(R.drawable.ic_schedule),
        checked = timestamps,
        onCheckedChange = onTimestampsChange,
    )
    badgeSettings?.let { shortcut -> BadgeSettingsRow(shortcut) }
    ChatTextSizeSlider(textSize, onTextSizeChange)
    SmoothChatScrollSettings(enabled = smoothChatScroll, onChange = onSmoothChatScrollChange)
}

@Composable
private fun ChatTextSizeSlider(textSize: Int, onTextSizeChange: (Int) -> Unit) {
    SettingsStepSlider(
        title = stringResource(R.string.chat_text_size),
        icon = painterResource(R.drawable.ic_format_size),
        valueText = { it.toString() },
        value = textSize,
        valueRange = MIN_CHAT_TEXT_SIZE.toFloat()..MAX_CHAT_TEXT_SIZE.toFloat(),
        steps = MAX_CHAT_TEXT_SIZE - MIN_CHAT_TEXT_SIZE - 1,
        resolve = ::chatTextSizeFromStored,
        onChange = onTextSizeChange,
        onPreview = {},
    )
}

/** Opens the settings of how many badges by a chatter's name show and which ones stay. */
@Composable
private fun BadgeSettingsRow(shortcut: BadgeSettingsShortcut) {
    val value = if (shortcut.limit == BADGE_LIMIT_ALL) {
        stringResource(R.string.chat_badge_limit_all)
    } else {
        badgeLimitFromStored(shortcut.limit).toString()
    }
    ChatSettingsRow(
        label = stringResource(R.string.chat_badges_section),
        icon = painterResource(R.drawable.ic_label),
        modifier = Modifier.clickable(role = Role.Button, onClick = shortcut.onOpen),
        trailing = {
            Text(
                text = value,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        },
    )
}
