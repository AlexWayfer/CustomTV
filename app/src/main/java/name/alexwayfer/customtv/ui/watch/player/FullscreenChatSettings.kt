package name.alexwayfer.customtv.ui.watch.player

import name.alexwayfer.customtv.ui.watch.ChatSettingsToggle
import name.alexwayfer.customtv.ui.watch.ChatSettingsViewModel
import name.alexwayfer.customtv.ui.watch.rememberStopAtScrollTop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.ChatSettings
import name.alexwayfer.customtv.data.FullscreenChatMode
import name.alexwayfer.customtv.data.FullscreenChatSide
import name.alexwayfer.customtv.data.GestureHint
import name.alexwayfer.customtv.ui.LocalGestureHints
import name.alexwayfer.customtv.ui.components.NoSheetWindowDim
import name.alexwayfer.customtv.ui.components.rememberModalSheetState
import name.alexwayfer.customtv.ui.theme.appColors

/** The gear in the full screen player's top corner; opens the full screen chat settings. */
@Composable
internal fun PlayerFullscreenChatButton(
    visible: Boolean,
    fullscreenActive: Boolean,
    streamHiding: StreamHiding?,
) {
    var sheetOpen by remember { mutableStateOf(false) }
    AnimatedVisibility(
        visible = visible,
        enter = HeaderFadeIn,
        exit = HeaderFadeOut,
    ) {
        IconButton(
            onClick = { sheetOpen = true },
            modifier = Modifier.size(44.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = stringResource(R.string.fullscreen_chat_settings),
                tint = Color.White,
            )
        }
    }
    if (sheetOpen) {
        FullscreenChatSettingsSheet(
            fullscreenActive = fullscreenActive,
            streamHiding = streamHiding,
            onDismiss = { sheetOpen = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullscreenChatSettingsSheet(
    fullscreenActive: Boolean,
    streamHiding: StreamHiding?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalSheetState()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(fullscreenActive) {
        if (!fullscreenActive) {
            sheetState.hide()
            currentOnDismiss()
        }
    }
    val scrollState = rememberScrollState()
    // A drag back up through the settings stops at the top; closing the sheet takes a new drag.
    val overscroll = rememberOverscrollEffect()
    val stopAtTop = rememberStopAtScrollTop(scrollState, overscroll)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        NoSheetWindowDim()
        Column(
            modifier = Modifier
                .nestedScroll(stopAtTop)
                .verticalScroll(scrollState, overscrollEffect = overscroll)
                .padding(bottom = 12.dp),
        ) {
            FullscreenChatSettingsContent(streamHiding)
        }
    }
}

@Composable
private fun FullscreenChatSettingsContent(streamHiding: StreamHiding?) {
    val viewModel: ChatSettingsViewModel = viewModel()
    val stored by viewModel.settings.collectAsStateWithLifecycle()
    val settings = stored ?: ChatSettings()
    val gestureHints = LocalGestureHints.current
    Text(
        text = stringResource(R.string.fullscreen_chat_settings),
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
    OptionGroup(title = stringResource(R.string.fullscreen_chat_mode)) {
        FullscreenChatMode.entries.forEach { mode ->
            OptionRow(
                label = stringResource(mode.label),
                selected = settings.fullscreenChatMode == mode,
                onSelect = {
                    if (settings.fullscreenChatMode != mode) {
                        val hint = if (mode == FullscreenChatMode.Hidden) {
                            GestureHint.FullscreenChatHide
                        } else {
                            GestureHint.FullscreenChatMode
                        }
                        gestureHints?.slowPathUsed(hint)
                    }
                    viewModel.setFullscreenChatMode(mode)
                },
            )
        }
    }
    OptionGroup(title = stringResource(R.string.fullscreen_chat_position)) {
        FullscreenChatSide.entries.forEach { side ->
            OptionRow(
                label = stringResource(side.label),
                selected = settings.fullscreenChatSide == side,
                onSelect = {
                    if (settings.fullscreenChatSide != side) {
                        gestureHints?.slowPathUsed(GestureHint.FullscreenChatSide)
                    }
                    viewModel.setFullscreenChatSide(side)
                },
            )
        }
    }
    if (streamHiding != null) {
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = appColors.divider,
        )
        ChatSettingsToggle(
            label = stringResource(R.string.hide_stream),
            icon = painterResource(R.drawable.ic_visibility_off),
            checked = streamHiding.hidden,
            onCheckedChange = streamHiding::set,
        )
    }
}

@Composable
private fun OptionGroup(title: String, options: @Composable () -> Unit) {
    Text(
        text = title,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
            .semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.titleSmall,
    )
    Column(modifier = Modifier.selectableGroup()) {
        options()
    }
}

@Composable
private fun OptionRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    ListItem(
        content = { Text(label) },
        trailingContent = { RadioButton(selected = selected, onClick = null) },
        modifier = Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

internal val FullscreenChatMode.label: Int
    get() = when (this) {
        FullscreenChatMode.Overlay -> R.string.fullscreen_chat_overlay
        FullscreenChatMode.Column -> R.string.fullscreen_chat_column
        FullscreenChatMode.Hidden -> R.string.fullscreen_chat_hidden
    }

private val FullscreenChatSide.label: Int
    get() = when (this) {
        FullscreenChatSide.Left -> R.string.fullscreen_chat_left
        FullscreenChatSide.Right -> R.string.fullscreen_chat_right
    }
