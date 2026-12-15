package name.alexwayfer.customtv.ui.settings

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import name.alexwayfer.customtv.R

/** A page of the settings: the main list, or a subpage it opens. */
internal enum class SettingsPage {
    Main,
    Chat,
    Mentions,
    Notifications,
    ChannelNotifications,
    Playback,
    ChatterPortraits,
    ChatterLabels,
    Experimental,
    HiddenCategories,
    HiddenChannels,
    Gestures,
    Licenses,
}

/** The page that holds the section another screen opens Settings at. */
internal fun settingsPageFor(target: SettingsScrollTarget): SettingsPage = when (target) {
    SettingsScrollTarget.Updates -> SettingsPage.Main
    SettingsScrollTarget.Notifications -> SettingsPage.Notifications
    SettingsScrollTarget.ChatterPortraits -> SettingsPage.ChatterPortraits
    SettingsScrollTarget.Whispers -> SettingsPage.Notifications
    SettingsScrollTarget.HiddenCategories -> SettingsPage.HiddenCategories
    SettingsScrollTarget.ChatBadges -> SettingsPage.Chat
}

/**
 * Whether the page scrolls to the target's block, which only a part of it holds. A target that is the whole subpage
 * opens at its top.
 */
internal fun settingsScrollsToBlock(target: SettingsScrollTarget): Boolean = when (target) {
    SettingsScrollTarget.Updates, SettingsScrollTarget.Whispers, SettingsScrollTarget.ChatBadges -> true
    SettingsScrollTarget.Notifications, SettingsScrollTarget.ChatterPortraits,
    SettingsScrollTarget.HiddenCategories,
    -> false
}

/** What a tap on Settings in the navigation does while Settings is already open. */
internal enum class SettingsReselect {
    BackToMain,
    ScrollToTop,
}

/** A subpage goes back to the main list, the way Back does; the main list scrolls to its top. */
internal fun settingsReselect(page: SettingsPage): SettingsReselect =
    if (page == SettingsPage.Main) SettingsReselect.ScrollToTop else SettingsReselect.BackToMain

@Composable
internal fun settingsReselectAction(page: SettingsPage, onMain: () -> Unit, scroll: ScrollState): () -> Unit {
    val scope = rememberCoroutineScope()
    return {
        when (settingsReselect(page)) {
            SettingsReselect.BackToMain -> onMain()
            SettingsReselect.ScrollToTop -> scope.launch { scroll.animateScrollTo(0) }
        }
    }
}

/** Where Back from the settings goes. */
internal enum class SettingsBack {
    /** To the stream, which reopens the sheet that opened the settings. */
    Player,
    Notifications,
    Main,
    Close,
}

/**
 * A subpage a stream's sheet opened returns to that stream, as if the settings were part of the sheet; any other
 * subpage goes back to the main list, and the main list closes the settings.
 */
internal fun settingsBack(page: SettingsPage, returnsToPlayer: Boolean): SettingsBack = when {
    page == SettingsPage.Main -> SettingsBack.Close
    page == SettingsPage.ChannelNotifications -> SettingsBack.Notifications
    returnsToPlayer -> SettingsBack.Player
    else -> SettingsBack.Main
}

@StringRes
internal fun SettingsPage.titleRes(): Int = when (this) {
    SettingsPage.Main -> R.string.settings
    SettingsPage.Chat -> R.string.settings_page_chat
    SettingsPage.Mentions -> R.string.settings_page_mentions
    SettingsPage.Notifications -> NotificationSettingsTitle
    SettingsPage.ChannelNotifications -> ChannelNotificationsSettingsTitle
    SettingsPage.Playback -> R.string.settings_section_playback
    SettingsPage.ChatterPortraits -> ChatterPortraitSettingsTitle
    SettingsPage.ChatterLabels -> ChatterLabelsSettingsTitle
    SettingsPage.Experimental -> ExperimentalSettingsTitle
    SettingsPage.HiddenCategories -> HiddenCategoriesSettingsTitle
    SettingsPage.HiddenChannels -> HiddenChannelsSettingsTitle
    SettingsPage.Gestures -> R.string.gestures
    SettingsPage.Licenses -> R.string.settings_licenses
}

/** How far a page slides, as a share of its width. */
private const val PAGE_SLIDE_SHARE = 0.25f

private fun SettingsPage.depth(): Int = when (this) {
    SettingsPage.Main -> 0
    SettingsPage.ChannelNotifications -> 2
    else -> 1
}

internal fun settingsPageSlideForward(from: SettingsPage, to: SettingsPage): Boolean =
    to.depth() > from.depth()

/** A subpage slides in from the end and the list moves aside; going back reverses it. */
internal fun AnimatedContentTransitionScope<SettingsPage>.settingsPageTransition(): ContentTransform {
    val forward = settingsPageSlideForward(initialState, targetState)
    val direction = if (forward) 1 else -1
    return (slideInHorizontally { (direction * it * PAGE_SLIDE_SHARE).toInt() } + fadeIn()) togetherWith
        (slideOutHorizontally { (-direction * it * PAGE_SLIDE_SHARE).toInt() } + fadeOut())
}
