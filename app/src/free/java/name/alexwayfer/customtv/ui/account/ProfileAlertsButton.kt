package name.alexwayfer.customtv.ui.account

import androidx.compose.runtime.Composable

/** Per-channel notifications are a Premium feature; the free build shows no bell on a channel profile. */
@Composable
internal fun rememberProfileAlerts(channelId: String?, account: ProfileAlertsAccount?): ProfileAlerts = ProfileAlerts()

@Composable
internal fun ProfileAlertsButton(alerts: ProfileAlerts, channelId: String?, onOpenSettings: () -> Unit) = Unit
