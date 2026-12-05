package name.alexwayfer.customtv.player

import android.content.res.AssetManager
import java.util.concurrent.ConcurrentHashMap

/** The caller of Play, retained in diagnostics across asynchronous Twitch and video operations. */
internal enum class PlayerPlaySource(val diagnosticName: String) {
    Command("command"), Repeat("repeat"), LateRepeat("late-repeat"), Background("background"),
}

/**
 * The scripts the app runs in the Twitch player page. Each one is a file in `assets/player`, read once a process on
 * first use, and runs after `common.js`, which holds the helpers they share.
 */
internal class TwitchPlayerScripts(
    private val assets: AssetManager,
    private val mediaNetworkPage: () -> String,
) {
    fun play(source: PlayerPlaySource): String = call("play.js", "'${source.diagnosticName}'")

    val pause: String get() = script("pause.js")

    /** Stops and detaches media in the page a new load replaces, while leaving the new page untouched. */
    val stopPage: String get() = call("stop-page.js", "'${mediaNetworkPage()}'")

    /**
     * Shows a recording's controls with a pointer that enters the player and moves over the video: a tap there
     * would play or pause it. They hide on Twitch's own timer, or at once with [hideControls].
     */
    val showControls: String get() = script("show-controls.js")

    /**
     * Hides a recording's shown controls at once with a pointer that leaves the player; a tap on the video would
     * also play or pause it. When the page shows controls without that player area, the app hears once per page
     * load, so a Twitch change shows in the report.
     */
    val hideControls: String get() = script("hide-controls.js")

    /** Closes any open Twitch settings menu, modal dialog, chapter list, or clip share dialog. */
    val closeSettings: String get() = script("close-settings.js")

    val reloadPlayer: String get() = script("reload-player.js")

    /** Pauses a live stream in Twitch's player and plays it again, which resumes it away from where it stood. */
    val restartLive: String get() = script("restart-live.js")

    val hideTopOverlay: String get() = script(HIDE_TOP_OVERLAY)

    /** What the video and Twitch's player show, as an object the WebView hands back as JSON. */
    val playerState: String get() = script("player-state.js")

    /**
     * Switches the player to sound only, remembering whether it chose the quality itself or played a fixed one.
     * Does nothing while the playlist lacks the audio-only rendition.
     */
    val soundOnly: String get() = script("sound-only.js")

    /** Sets the player's own volume to full, so only the system volume and the mute button change the loudness. */
    val fullVolume: String get() = script("full-volume.js")

    /** Brings the video back as it played before [soundOnly]: the player's own choice or the fixed quality. */
    val videoQuality: String get() = script("video-quality.js")

    /**
     * Plays the quality of [mode], `best` or `auto`, saving the viewer's own first, or brings that one back with
     * `user`, handing it to sound only when that plays now.
     */
    fun quality(mode: String): String = call("quality.js", "'$mode'")

    /** Hides the audience plaque over a [zoomed] picture, which the page zooms along, or shows it again. */
    fun zoomOverlays(zoomed: Boolean): String = call("zoom-overlays.js", zoomed.toString())

    /**
     * Opens room of [gapDp] between a recording's time labels and its seek bar, where the app draws over the page, or
     * closes it with 0. The page's CSS pixel is a dp.
     */
    fun seekbarGap(gapDp: Int): String = call("seekbar-gap.js", gapDp.toString())

    /** Moves a recording to [seconds] through Twitch's player, or through the video when the player is not found. */
    fun seek(seconds: Double): String = call("seek.js", seconds.toString())

    /**
     * Hides the control bar in the mini player and picture-in-picture. The bar keeps its layout for height
     * reporting. Picture-in-picture and the transition into it also hide the audience plaque.
     */
    fun pictureInPicture(hideControls: Boolean, hideDisclosure: Boolean): String =
        call("picture-in-picture.js", "$hideControls, $hideDisclosure")

    /** Sets how long the sound fades on play, pause, start, and close; 0 turns the fades off. */
    fun soundFade(fadeMs: Long): String = call("sound-fade.js", fadeMs.toString())

    private fun script(name: String): String = "${helpers(name)}\n${load(name)}"

    /** A script that is a function expression, called with [argument]. */
    internal fun call(name: String, argument: String): String =
        "${helpers(name)}\n${load(name).trimEnd()}($argument);"

    private fun helpers(name: String): String {
        val quality = if (name in QUALITY_SCRIPTS) "\n${load(QUALITY_FLOW)}" else ""
        val audioHandoff = if (name == "sound-only.js") {
            "\n${load("audio-handoff-graph.js")}\n${load("audio-handoff.js")}"
        } else {
            ""
        }
        val mediaNetwork = if (name in MEDIA_NETWORK_SCRIPTS) "\n${load(MEDIA_NETWORK)}" else ""
        val startMediaNetwork = if (name == HIDE_TOP_OVERLAY) {
            val page = mediaNetworkPage()
            val minutes = watchMinuteScript(assets, "watch-minutes")?.let { "\n$it('$page');" }.orEmpty()
            "\ncustomTvStartMediaNetwork('$page');$minutes"
        } else {
            ""
        }
        val overlayModules = if (name == HIDE_TOP_OVERLAY) {
            listOf(OVERLAY_PAGE_STATE, OVERLAY_CHROME, OVERLAY_PLAYBACK).joinToString("") { "\n${load(it)}" }
        } else {
            ""
        }
        return "${load(COMMON)}\n${load(DIAGNOSTICS)}" +
            "$quality$audioHandoff$mediaNetwork$startMediaNetwork$overlayModules"
    }

    private fun load(name: String): String = loaded.getOrPut(name) {
        assets.open("$DIRECTORY/$name").bufferedReader().use { it.readText() }
    }

    private companion object {
        const val DIRECTORY = "player"
        const val COMMON = "common.js"
        const val DIAGNOSTICS = "diagnostics.js"
        const val QUALITY_FLOW = "quality-flow.js"
        const val MEDIA_NETWORK = "media-network.js"
        const val OVERLAY_PAGE_STATE = "overlay-page-state.js"
        const val OVERLAY_CHROME = "overlay-chrome.js"
        const val OVERLAY_PLAYBACK = "overlay-playback.js"
        const val HIDE_TOP_OVERLAY = "hide-top-overlay.js"
        val QUALITY_SCRIPTS = setOf(
            "quality.js", "sound-only.js", "video-quality.js", "hide-top-overlay.js", "restart-live.js",
        )
        val MEDIA_NETWORK_SCRIPTS = setOf("hide-top-overlay.js", "restart-live.js")
        val loaded = ConcurrentHashMap<String, String>()
    }
}
