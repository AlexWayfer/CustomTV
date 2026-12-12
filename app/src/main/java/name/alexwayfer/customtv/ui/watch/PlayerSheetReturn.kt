package name.alexwayfer.customtv.ui.watch

import name.alexwayfer.customtv.ui.watch.chatter.ChatterCardPage
import name.alexwayfer.customtv.ui.watch.chatter.ChatterCardRequest
import name.alexwayfer.customtv.ui.watch.player.MinimizablePlayerLayout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/** A sheet to show once the stream expands from another section. */
internal sealed interface PlayerSheetReturn {
    /** The stream alone, with no sheet over it, as after the chat menu, which closes as it opens the settings. */
    data object Stream : PlayerSheetReturn

    data object ChatRecap : PlayerSheetReturn

    /** The chatter's card, on its portrait page. */
    data class ChatterPortrait(val card: ChatterCardRequest) : PlayerSheetReturn

    /** The card for the person in the open whisper conversation. */
    data class WhisperChatter(val card: ChatterCardRequest) : PlayerSheetReturn
}

/** Hands the sheet to reopen to the chat, which opens it once the expanding stream shows its content. */
@Composable
internal fun PlayerSheetReopenEffect(
    request: OneShotRequest<PlayerSheetReturn>?,
    chat: WatchChatState,
    layout: MinimizablePlayerLayout,
) {
    val latestLayout by rememberUpdatedState(layout)
    val contentHidden by rememberUpdatedState(LocalPlayerContentHidden.current)
    val expanding = LocalPlayerExpanding.current
    LaunchedEffect(request, expanding) {
        if (expanding) return@LaunchedEffect
        when (val sheet = request?.take() ?: return@LaunchedEffect) {
            PlayerSheetReturn.Stream -> Unit
            PlayerSheetReturn.ChatRecap -> chat.recapOpen = OneShotRequest(Unit)
            is PlayerSheetReturn.ChatterPortrait ->
                chat.fieldCardOpen = OneShotRequest(sheet.card.copy(page = ChatterCardPage.Portrait))
            is PlayerSheetReturn.WhisperChatter -> {
                if (contentHidden && latestLayout.fullscreen) latestLayout.onLeaveFullscreen()
                chat.fieldCardOpen = OneShotRequest(sheet.card)
            }
        }
    }
}

/**
 * Opens what [request] asks for once the stream shows its content: a sheet opened while the player is minimized
 * would close at once, as every chat sheet does while the content is hidden.
 */
@Composable
internal fun <T : Any> OpenWhenPlayerContentShown(request: OneShotRequest<T>?, open: (T) -> Unit) {
    val hidden = LocalPlayerContentHidden.current
    val expanding = LocalPlayerExpanding.current
    val latestOpen by rememberUpdatedState(open)
    LaunchedEffect(request, hidden, expanding) {
        if (hidden || expanding) return@LaunchedEffect
        request?.take()?.let(latestOpen)
    }
}
