package name.alexwayfer.customtv.ui.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import name.alexwayfer.customtv.data.RepeatedMessageSettingsStore

/** Saves what the user changes in the repeated messages section of the Chat page. */
class RepeatedMessageSettingsActions(
    private val scope: CoroutineScope,
    private val store: RepeatedMessageSettingsStore,
) {
    fun setMarkRepeatedMessages(enabled: Boolean) {
        scope.launch { store.setMarkRepeatedMessages(enabled) }
    }

    fun setOnlyWhenModerator(enabled: Boolean) {
        scope.launch { store.setOnlyWhenModerator(enabled) }
    }

    fun setIgnoreModerators(enabled: Boolean) {
        scope.launch { store.setIgnoreModerators(enabled) }
    }

    fun setThreshold(threshold: Int) {
        scope.launch { store.setThreshold(threshold) }
    }

    fun setSimilarity(percent: Int) {
        scope.launch { store.setSimilarity(percent) }
    }

    fun setWindowSeconds(seconds: Int) {
        scope.launch { store.setWindowSeconds(seconds) }
    }
}
