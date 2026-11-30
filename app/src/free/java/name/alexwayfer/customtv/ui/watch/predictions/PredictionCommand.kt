package name.alexwayfer.customtv.ui.watch.predictions

import androidx.compose.runtime.Composable

/** Managing a prediction needs the experimental login, a Premium feature: the free build has no `/prediction`. */
@Suppress("FunctionOnlyReturningConstant")
@Composable
internal fun rememberPredictionCommand(channelId: String?): (() -> Unit)? = null
