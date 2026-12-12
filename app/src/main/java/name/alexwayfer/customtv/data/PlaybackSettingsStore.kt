package name.alexwayfer.customtv.data

import android.content.Context
import androidx.datastore.preferences.core.edit

/** Writes the settings of the Playback page; [AppSettingsStore] reads them. */
class PlaybackSettingsStore(context: Context) {
    private val dataStore = context.applicationContext.appSettingsDataStore

    suspend fun setSmoothSound(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[SMOOTH_SOUND] = enabled }
    }

    suspend fun setBlankScreenOnProximity(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[BLANK_SCREEN_ON_PROXIMITY] = enabled }
    }

    suspend fun setBlankScreenOnProximityInLandscape(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[BLANK_SCREEN_ON_PROXIMITY_IN_LANDSCAPE] = enabled }
    }
}
