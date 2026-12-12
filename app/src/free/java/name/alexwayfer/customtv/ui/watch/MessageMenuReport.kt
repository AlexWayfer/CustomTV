package name.alexwayfer.customtv.ui.watch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import name.alexwayfer.customtv.chat.ChatMessage
import name.alexwayfer.customtv.chat.messageMenuOffersReport
import name.alexwayfer.customtv.ui.watch.chatter.LocalOwnChannelFollow
import name.alexwayfer.customtv.ui.watch.chatter.openTwitchReportInBrowser

private val LocalMessageMenuReportSelfLogin = staticCompositionLocalOf<String?> { null }

/** Provides [selfLogin] so the message menu knows which messages belong to someone else and can be reported. */
@Composable
internal fun ProvideMessageMenuReport(selfLogin: String, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMessageMenuReportSelfLogin provides selfLogin) {
        content()
    }
}

/**
 * Returns the click handler that opens Twitch's report page in a Custom Tab for [message], or null when reporting
 * is unavailable.
 */
@Composable
internal fun rememberChatMessageReportAction(message: ChatMessage, onChosen: () -> Unit): (() -> Unit)? {
    val selfLogin = LocalMessageMenuReportSelfLogin.current ?: return null
    val selfUserId = LocalOwnChannelFollow.current?.userId
    if (!messageMenuOffersReport(message, selfUserId, selfLogin)) return null
    val context = LocalContext.current
    val login = message.userLogin
    val currentChosen by rememberUpdatedState(onChosen)
    return remember(context, login) {
        {
            currentChosen()
            openTwitchReportInBrowser(context, login)
        }
    }
}
