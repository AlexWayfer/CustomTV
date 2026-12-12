package name.alexwayfer.customtv.ui.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import name.alexwayfer.customtv.data.PlaybackSettingsStore

/** Saves what the user changes on the Playback settings page. */
internal class PlaybackSettingsActions(
    private val scope: CoroutineScope,
    private val store: PlaybackSettingsStore,
) {
    fun setSmoothSound(enabled: Boolean) {
        scope.launch { store.setSmoothSound(enabled) }
    }

    fun setBlankScreenOnProximity(enabled: Boolean) {
        scope.launch { store.setBlankScreenOnProximity(enabled) }
    }

    fun setBlankScreenOnProximityInLandscape(enabled: Boolean) {
        scope.launch { store.setBlankScreenOnProximityInLandscape(enabled) }
    }
}
