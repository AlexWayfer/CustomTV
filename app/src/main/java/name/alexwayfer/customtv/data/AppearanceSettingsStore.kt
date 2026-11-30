package name.alexwayfer.customtv.data

import android.content.Context
import androidx.datastore.preferences.core.edit

/** Writes the appearance settings of the main settings page; [AppSettingsStore] reads them. */
class AppearanceSettingsStore(context: Context) {
    private val dataStore = context.applicationContext.appSettingsDataStore

    suspend fun setAmoledBlack(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[AMOLED_BLACK] = enabled }
    }
}
