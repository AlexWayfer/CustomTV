package name.alexwayfer.customtv.data

import android.content.Context
import androidx.datastore.preferences.core.edit

/** Writes the repeated messages settings of the Chat page; [AppSettingsStore] reads them. */
class RepeatedMessageSettingsStore(context: Context) {
    private val dataStore = context.applicationContext.appSettingsDataStore

    suspend fun setMarkRepeatedMessages(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[MARK_REPEATED_MESSAGES] = enabled }
    }

    suspend fun setOnlyWhenModerator(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[REPEATED_MESSAGES_ONLY_WHEN_MODERATOR] = enabled }
    }

    suspend fun setIgnoreModerators(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[REPEATED_MESSAGES_IGNORE_MODERATORS] = enabled }
    }

    suspend fun setThreshold(threshold: Int) {
        dataStore.edit { prefs -> prefs[REPEATED_MESSAGES_THRESHOLD] = threshold }
    }

    suspend fun setSimilarity(percent: Int) {
        dataStore.edit { prefs -> prefs[REPEATED_MESSAGES_SIMILARITY] = percent }
    }

    suspend fun setWindowSeconds(seconds: Int) {
        dataStore.edit { prefs -> prefs[REPEATED_MESSAGES_WINDOW_SECONDS] = seconds }
    }
}
