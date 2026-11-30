package name.alexwayfer.customtv.ui.watch.polls

import androidx.compose.runtime.Composable

/** Creating a poll needs the experimental login, a Premium feature: the free build has no `/poll`. */
@Suppress("FunctionOnlyReturningConstant")
@Composable
internal fun rememberPollCommand(channelId: String?): (() -> Unit)? = null
