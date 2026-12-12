package name.alexwayfer.customtv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/** A full-screen stream fading out to reveal the settings, or back in when Back from them returns to it. */
internal enum class PlayerSettingsFade {
    None,
    Opening,
    Closing,
}

/**
 * Drives the stream's fade over the settings: [PlayerSettingsFade.Opening] fades the full-screen stream out and then
 * parks it minimized off screen; [PlayerSettingsFade.Closing] fades it back in full screen and clears the settings
 * behind it.
 */
@Composable
internal fun rememberPlayerSettingsFadeAlpha(scene: AppScene): Float {
    val shell = scene.shell
    val hidden = miniPlayerHidden(
        shell.section,
        minimized = shell.player.liveMinimized,
        inPictureInPicture = scene.inPip,
        whisperConversationOpen = shell.whisperConversationOpen,
    )
    val fade = remember { Animatable(1f) }
    val step = shell.settingsOverPlayer
    val watching = scene.watching
    val inPip = scene.inPip
    val section = shell.section
    LaunchedEffect(step, hidden, watching, inPip, section) {
        if (!watching || inPip) {
            shell.settingsOverPlayer = PlayerSettingsFade.None
            fade.snapTo(1f)
        } else if (
            step == PlayerSettingsFade.Opening &&
            section != AppSection.Settings &&
            section != AppSection.Whispers
        ) {
            shell.player = shell.player.coveringPlayerMinimized(watching = true)
            shell.settingsOverPlayer = PlayerSettingsFade.None
            fade.snapTo(1f)
        } else {
            when (step) {
                PlayerSettingsFade.None -> fade.snapTo(if (hidden) 0f else 1f)
                PlayerSettingsFade.Opening -> {
                    fade.animateTo(0f, tween(SECTION_FADE_MS))
                    shell.player = shell.player.coveringPlayerMinimized(watching = true)
                    shell.settingsOverPlayer = PlayerSettingsFade.None
                }
                PlayerSettingsFade.Closing -> {
                    fade.animateTo(1f, tween(SECTION_FADE_MS))
                    shell.settingsOverPlayer = PlayerSettingsFade.None
                    shell.section = if (shell.section == AppSection.Whispers) {
                        shell.sectionBeforeWhispers
                    } else {
                        sectionBehindOpenPlayer(shell.section, playerCovering = true)
                    }
                }
            }
        }
    }
    return if (step != PlayerSettingsFade.None) fade.value else 1f
}

internal fun Modifier.playerSettingsFade(alpha: Float): Modifier =
    if (alpha < 1f) graphicsLayer { this.alpha = alpha } else this
