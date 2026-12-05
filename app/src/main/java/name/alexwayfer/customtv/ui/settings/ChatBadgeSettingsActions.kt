package name.alexwayfer.customtv.ui.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import name.alexwayfer.customtv.data.BadgeCategory
import name.alexwayfer.customtv.data.ChatBadgeSettingsStore

/** Saves what the user changes in the badges block of the Chat page. */
class ChatBadgeSettingsActions(private val scope: CoroutineScope, private val store: ChatBadgeSettingsStore) {
    fun setBadgeLimit(limit: Int) {
        scope.launch { store.setBadgeLimit(limit) }
    }

    fun setBadgeOrder(order: List<BadgeCategory>) {
        scope.launch { store.setBadgeOrder(order) }
    }
}
