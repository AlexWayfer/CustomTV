package name.alexwayfer.customtv.data

import android.content.Context
import androidx.datastore.preferences.core.edit

/** Writes how many badges by a chatter's name show and which ones stay; [AppSettingsStore] reads them. */
class ChatBadgeSettingsStore(context: Context) {
    private val dataStore = context.applicationContext.appSettingsDataStore

    suspend fun setBadgeLimit(limit: Int) {
        dataStore.edit { prefs -> prefs[BADGE_LIMIT] = limit }
    }

    suspend fun setBadgeOrder(order: List<BadgeCategory>) {
        dataStore.edit { prefs -> prefs[BADGE_ORDER] = storedBadgeOrder(order) }
    }
}
