package name.alexwayfer.customtv.player

import android.webkit.WebView

/**
 * How many dp Twitch's audience plaque keeps clear of the video's left and right edges: clear of the minimize and
 * sleep timer buttons, the full screen chat gear, and an overlaid chat.
 */
internal data class PlayerDisclosureRoom(
    val startDp: Int = DEFAULT_DISCLOSURE_ROOM_DP,
    val endDp: Int = DEFAULT_DISCLOSURE_ROOM_DP,
)

/** A 44.dp corner button plus an 8.dp gap. */
private const val DEFAULT_DISCLOSURE_ROOM_DP = 52

/**
 * Tells the player page the room [PlayerDisclosureRoom] leaves for Twitch's audience plaque, and tells it again
 * when the page loads anew.
 */
internal class PlayerDisclosureRoomHost(
    private val webView: WebView,
    private val scripts: TwitchPlayerScripts,
    private val isReleased: () -> Boolean,
) {
    private var room = PlayerDisclosureRoom()

    fun set(room: PlayerDisclosureRoom) {
        if (isReleased() || this.room == room) return
        this.room = room
        webView.evaluateJavascript(scripts.disclosureRoom(room), null)
    }

    fun pageLoaded() {
        if (!isReleased() && room != PlayerDisclosureRoom()) {
            webView.evaluateJavascript(scripts.disclosureRoom(room), null)
        }
    }
}

private fun TwitchPlayerScripts.disclosureRoom(room: PlayerDisclosureRoom): String =
    call("disclosure-room.js", "${room.startDp}, ${room.endDp}")
