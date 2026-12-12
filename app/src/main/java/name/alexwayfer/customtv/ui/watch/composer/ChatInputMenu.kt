package name.alexwayfer.customtv.ui.watch.composer

import name.alexwayfer.customtv.ui.watch.ChannelPanelRows
import name.alexwayfer.customtv.ui.watch.ChatModesRow
import name.alexwayfer.customtv.ui.watch.ChatModeratorsSheet
import name.alexwayfer.customtv.ui.watch.ChatRecapRow
import name.alexwayfer.customtv.ui.watch.ChatSettingsSheet

import androidx.compose.runtime.Composable
import name.alexwayfer.customtv.chat.chatMentionName
import name.alexwayfer.customtv.data.ChatSettings
import name.alexwayfer.customtv.ui.settings.animatedControlValue
import name.alexwayfer.customtv.ui.watch.drops.WatchDropsMenuRow

/** The live chat's settings menu and its shortcuts; a selected moderator hands focus back after it closes. */
@Composable
internal fun ChatInputMenuSheet(input: ChatInput, composer: ChatComposerState, field: ChatFieldState) {
    val menu = input.menu
    val sheetSettings = animatedControlValue(menu.settings)
    val channel = input.channel
    if (!field.menuOpen || sheetSettings == null) return
    ChatSettingsSheet(
        channelLogin = input.channel.login,
        channelId = channel.broadcasterId,
        browserSheetHeightPx = input.channel.browserSheetHeightPx,
        readableColors = sheetSettings.readableColors,
        timestamps = sheetSettings.timestamps,
        textSize = sheetSettings.textSize,
        smoothChatScroll = sheetSettings.smoothChatScroll,
        onReadableColorsChange = menu.onReadableColorsChange,
        onTimestampsChange = menu.onTimestampsChange,
        onTextSizeChange = menu.onTextSizeChange,
        onSmoothChatScrollChange = menu.onSmoothChatScrollChange,
        onRefreshEmotes = menu.onRefreshEmotes,
        onRefreshLabels = menu.onRefreshLabels,
        onOpenOwnProfile = menu.onOpenOwnProfile?.let { open ->
            {
                field.menuOpen = false
                open()
            }
        },
        onViewChatRules = menuRulesOpener(input, composer, field),
        onOpenModerators = {
            field.menuOpen = false
            composer.moderatorsOpen = true
        },
        onDismiss = {
            field.menuOpen = false
            input.sheetKeyboard.onDismiss()
        },
        streamHide = menu.streamHide,
        identityUserId = input.user.userId,
        firstRow = { openSubpage ->
            ChannelPanelRows(channel.broadcasterId, channel.browserSheetHeightPx, openSubpage)
        },
        onGiftSubscribe = menu.onGiftSubscribe,
        modesRow = { hideThen ->
            ChatModesRow(channel.roomModes, channel.modeControl) {
                openAfterChatMenuCloses(field, hideThen) { composer.modesOpen = true }
            }
        },
        dropsRow = { hideThen ->
            WatchDropsMenuRow { open -> openAfterChatMenuCloses(field, hideThen, open) }
        },
        recapRow = { hideThen ->
            menu.recap?.let { source ->
                ChatRecapRow(
                    source = source,
                    onOpen = { openAfterChatMenuCloses(field, hideThen) { composer.recapOpen = true } },
                )
            }
        },
        badgeSettings = menu.badgeSettings?.let { BadgeSettingsShortcut(it.limit, closingMenu(field, it.onOpen)) },
    )
}

/** Closes the menu at once, then does [action], which leaves the stream for another screen. */
private fun closingMenu(field: ChatFieldState, action: () -> Unit): () -> Unit = {
    field.menuOpen = false
    action()
}

private fun openAfterChatMenuCloses(
    field: ChatFieldState,
    hideThen: (() -> Unit) -> Unit,
    open: () -> Unit,
) {
    hideThen {
        field.menuOpen = false
        open()
    }
}

@Composable
internal fun ChatInputModeratorsSheet(input: ChatInput, composer: ChatComposerState) {
    ChatModeratorsSheet(
        channelLogin = input.channel.login,
        channelId = input.channel.broadcasterId,
        // The stored default until the settings are read.
        readableColors = input.menu.settings?.readableColors ?: ChatSettings().readableColors,
        onMention = { moderator ->
            composer.moderatorsOpen = false
            composer.mentionAfterMenu = chatMentionName(moderator.login, moderator.displayName)
        },
        onDismiss = {
            composer.moderatorsOpen = false
            input.sheetKeyboard.onDismiss()
        },
    )
}
