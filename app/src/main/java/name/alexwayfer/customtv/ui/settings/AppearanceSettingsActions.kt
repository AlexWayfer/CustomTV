package name.alexwayfer.customtv.ui.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import name.alexwayfer.customtv.data.AppearanceSettingsStore

/** Saves what the user changes in the appearance section of the main settings page. */
internal class AppearanceSettingsActions(
    private val scope: CoroutineScope,
    private val store: AppearanceSettingsStore,
) {
    fun setAmoledBlack(enabled: Boolean) {
        scope.launch { store.setAmoledBlack(enabled) }
    }
}
