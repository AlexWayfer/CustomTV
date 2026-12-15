package name.alexwayfer.customtv.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.ui.components.ChannelPreview
import name.alexwayfer.customtv.ui.home.HomeFollows

/** Per-channel notifications are a Premium feature: the free build has no page for them. */
internal val ChannelNotificationsSettingsTitle = R.string.settings

@Composable
internal fun ChannelNotificationsSettingsPage(
    signedIn: Boolean,
    follows: HomeFollows?,
    onReloadFollows: () -> Unit,
    onOpenProfile: (ChannelPreview) -> Unit,
    onOpenNotificationsPage: () -> Unit,
    modifier: Modifier = Modifier,
) = Unit
