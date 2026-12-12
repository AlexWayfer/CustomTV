package name.alexwayfer.customtv.player

import android.webkit.WebView

/**
 * Where Twitch's audience plaque sits on the video: how many dp it keeps from the left, right, and top edges, and
 * whether it anchors to the start edge instead of the end edge to step away from a right-hand overlaid chat.
 */
internal data class PlayerDisclosureRoom(
    val startDp: Int = DEFAULT_DISCLOSURE_ROOM_DP,
    val endDp: Int = DEFAULT_DISCLOSURE_ROOM_DP,
    val topDp: Int = DEFAULT_DISCLOSURE_TOP_DP,
    val alignStart: Boolean = false,
)

/** A 44.dp corner button plus an 8.dp gap. */
private const val DEFAULT_DISCLOSURE_ROOM_DP = 52
internal const val DEFAULT_DISCLOSURE_TOP_DP = 8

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
    call("disclosure-room.js", "${room.startDp}, ${room.endDp}, ${room.topDp}, ${room.alignStart}")
