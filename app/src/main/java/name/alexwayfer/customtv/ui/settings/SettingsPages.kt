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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.launch
import name.alexwayfer.customtv.R
import kotlin.math.roundToInt

/** A page of the settings: the main list, or a subpage it opens. */
internal enum class SettingsPage {
    Main,
    Chat,
    Mentions,
    Notifications,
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
    Main,
    Close,
}

/**
 * A subpage a stream's sheet opened returns to that stream, as if the settings were part of the sheet; any other
 * subpage goes back to the main list, and the main list closes the settings.
 */
internal fun settingsBack(page: SettingsPage, returnsToPlayer: Boolean): SettingsBack = when {
    page == SettingsPage.Main -> SettingsBack.Close
    returnsToPlayer -> SettingsBack.Player
    else -> SettingsBack.Main
}

@StringRes
internal fun SettingsPage.titleRes(): Int = when (this) {
    SettingsPage.Main -> R.string.settings
    SettingsPage.Chat -> R.string.settings_page_chat
    SettingsPage.Mentions -> R.string.settings_page_mentions
    SettingsPage.Notifications -> NotificationSettingsTitle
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

/** A subpage slides in from the end and the list moves aside; going back reverses it. */
internal fun AnimatedContentTransitionScope<SettingsPage>.settingsPageTransition(): ContentTransform {
    val forward = targetState != SettingsPage.Main
    val direction = if (forward) 1 else -1
    return (slideInHorizontally { (direction * it * PAGE_SLIDE_SHARE).toInt() } + fadeIn()) togetherWith
        (slideOutHorizontally { (-direction * it * PAGE_SLIDE_SHARE).toInt() } + fadeOut())
}

/** A row in the main settings list that opens a subpage, with an outlined [icon] for the page. */
@Composable
internal fun SettingsPageEntry(icon: Painter, title: String, hint: String, onOpen: () -> Unit) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null) },
        content = { Text(title) },
        supportingContent = { Text(hint) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().settingsSearchAnchor(title, hint)
            .clickable(role = Role.Button, onClick = onOpen),
    )
}

/** Where on its page the block another screen opens Settings at is placed. */
internal class SettingsScrollAnchor {
    var top by mutableStateOf<Int?>(null)
}

/** Marks the block a page scrolls to when Settings opens at it. */
internal fun Modifier.settingsScrollAnchor(anchor: SettingsScrollAnchor): Modifier =
    onPlaced { anchor.top = it.positionInParent().y.roundToInt() }

/**
 * A scrolling settings page. When Settings opened at [scrollTo], it scrolls to the block marked with the anchor once
 * that block is placed, then reports [onScrolled].
 */
@Composable
internal fun SettingsPageColumn(
    modifier: Modifier = Modifier,
    scrollTo: SettingsScrollTarget? = null,
    onScrolled: () -> Unit = {},
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.(SettingsScrollAnchor) -> Unit,
) {
    val anchor = remember { SettingsScrollAnchor() }
    // A section is placed only once the stored settings are read, so wait for its position.
    LaunchedEffect(scrollTo, anchor.top) {
        if (scrollTo == null) return@LaunchedEffect
        val top = anchor.top ?: return@LaunchedEffect
        scroll.scrollTo(top)
        onScrolled()
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .graphicsLayer { alpha = if (scrollTo != null && anchor.top != null) 0f else 1f }
            .verticalScroll(scroll),
    ) {
        content(anchor)
    }
}
