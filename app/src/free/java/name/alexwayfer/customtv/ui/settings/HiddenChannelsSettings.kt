package name.alexwayfer.customtv.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.ui.components.ChannelPreview

/** Hiding channels in Explore is a Premium feature: the free settings have no page for it. */
internal val HiddenChannelsSettingsTitle = R.string.settings

/** The hidden channels row shows locked, and a tap shows the Premium banner. */
@Composable
internal fun HiddenChannelsSettingsEntry(onOpen: () -> Unit) {
    SettingsLockedEntry(
        icon = painterResource(R.drawable.ic_visibility_off),
        title = stringResource(R.string.settings_hidden_channels),
        source = "the hidden channels settings",
    )
}

@Composable
internal fun HiddenChannelsSettingsPage(
    onOpenProfile: (ChannelPreview) -> Unit,
    modifier: Modifier = Modifier,
) = Unit
