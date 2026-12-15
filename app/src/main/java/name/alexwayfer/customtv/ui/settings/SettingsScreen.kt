package name.alexwayfer.customtv.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.AppSettings
import name.alexwayfer.customtv.data.ChatterLabelsRepository
import name.alexwayfer.customtv.data.TwitchCategory
import name.alexwayfer.customtv.ui.components.ChannelPreview
import name.alexwayfer.customtv.ui.home.HomeFollows
import name.alexwayfer.customtv.ui.notifications.SettingsNotificationPrompt
import name.alexwayfer.customtv.ui.watch.OneShotRequest

@Composable
internal fun SettingsScreen(
    onClose: () -> Unit,
    onOpenCategory: (TwitchCategory) -> Unit,
    onOpenProfile: (ChannelPreview) -> Unit,
    onNotice: (String) -> Unit,
    signedIn: Boolean,
    accountName: String?,
    reselected: OneShotRequest<Unit>?,
    onSearchOpenChange: (Boolean) -> Unit,
    viewModel: SettingsViewModel = viewModel(),
    scrollTo: SettingsScrollTarget? = null,
    onScrolled: () -> Unit = {},
    /** Back from the subpage a stream's sheet opened; null when the settings were opened any other way. */
    onBackToPlayer: (() -> Unit)? = null,
    /** The main list showed, so Back no longer leads to the stream. */
    onPlayerReturnDropped: () -> Unit = {},
    follows: HomeFollows? = null,
    onReloadFollows: () -> Unit = {},
) {
    // The main list keeps its place while a subpage is open; a subpage opens at its top.
    val mainScroll = rememberScrollState()
    var page by rememberSaveable { mutableStateOf(scrollTo?.let(::settingsPageFor) ?: SettingsPage.Main) }
    var showUpdateNotes by remember { mutableStateOf<OneShotRequest<Unit>?>(null) }
    LaunchedEffect(scrollTo) {
        if (scrollTo == null) return@LaunchedEffect
        page = settingsPageFor(scrollTo)
        // A page that holds the target's block reports once it has scrolled there; a whole subpage opens at its top.
        if (!settingsScrollsToBlock(scrollTo)) onScrolled()
    }
    val body = storedSettingsBody(viewModel)
    val leaveGuard = remember { SettingsLeaveGuard() }
    val backToMain = { leaveGuard.leave { page = SettingsPage.Main } }
    val backToNotifications = { leaveGuard.leave { page = SettingsPage.Notifications } }
    val back = settingsBackAction(
        page,
        leaveGuard,
        backToMain,
        backToNotifications,
        onClose,
        onBackToPlayer,
        onPlayerReturnDropped,
    )
    BackHandler(onBack = onClose)
    BackHandler(enabled = page != SettingsPage.Main, onBack = back)
    SettingsSearchScaffold(
        page = page,
        accountName = accountName,
        leaveGuard = leaveGuard,
        onBack = back,
        onOpenPage = { page = it },
        reselected = reselected,
        scrollTo = scrollTo,
        onSearchOpenChange = onSearchOpenChange,
        onReselect = settingsReselectAction(page, onMain = { page = SettingsPage.Main }, scroll = mainScroll),
    ) { padding ->
        AnimatedContent(targetState = page, transitionSpec = { settingsPageTransition() }) { current ->
            // The keyboard's inset already holds the navigation bar the Scaffold padded for; without consuming it
            // the bar's height showed twice, as a black strip over the keyboard.
            val pageModifier = Modifier.padding(padding).consumeWindowInsets(padding)
            SettingsPageContent(
                current = current,
                body = body,
                mainScroll = mainScroll,
                leaveGuard = leaveGuard,
                viewModel = viewModel,
                signedIn = signedIn,
                accountName = accountName,
                scrollTo = scrollTo,
                showUpdateNotes = showUpdateNotes,
                follows = follows,
                onReloadFollows = onReloadFollows,
                onScrolled = onScrolled,
                onShowUpdateNotes = { showUpdateNotes = OneShotRequest(Unit) },
                onOpenPage = { page = it },
                onOpenCategory = onOpenCategory,
                onOpenProfile = onOpenProfile,
                onNotice = onNotice,
                modifier = pageModifier,
            )
        }
    }
}

@Composable
private fun SettingsPageContent(
    current: SettingsPage,
    body: SettingsBody?,
    mainScroll: ScrollState,
    leaveGuard: SettingsLeaveGuard,
    viewModel: SettingsViewModel,
    signedIn: Boolean,
    accountName: String?,
    scrollTo: SettingsScrollTarget?,
    showUpdateNotes: OneShotRequest<Unit>?,
    follows: HomeFollows?,
    onReloadFollows: () -> Unit,
    onScrolled: () -> Unit,
    onShowUpdateNotes: () -> Unit,
    onOpenPage: (SettingsPage) -> Unit,
    onOpenCategory: (TwitchCategory) -> Unit,
    onOpenProfile: (ChannelPreview) -> Unit,
    onNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (current) {
        SettingsPage.Main -> SettingsPageColumn(
            scrollTo = scrollTo?.takeIf { settingsPageFor(it) == SettingsPage.Main },
            onScrolled = {
                if (scrollTo == SettingsScrollTarget.Updates) onShowUpdateNotes()
                onScrolled()
            },
            modifier = modifier,
            scroll = mainScroll,
        ) { anchor ->
            SettingsMainEntries(anchor, accountName, viewModel, showUpdateNotes, onOpen = onOpenPage)
        }
        SettingsPage.HiddenCategories -> HiddenCategoriesSettingsPage(onOpenCategory, modifier)
        SettingsPage.HiddenChannels -> HiddenChannelsSettingsPage(onOpenProfile, modifier)
        SettingsPage.ChannelNotifications -> ChannelNotificationsSettingsPage(
            signedIn = signedIn,
            follows = follows,
            onReloadFollows = onReloadFollows,
            onOpenProfile = onOpenProfile,
            onOpenNotificationsPage = { onOpenPage(SettingsPage.Notifications) },
            modifier = modifier,
        )
        SettingsPage.Gestures -> GesturesSettingsPage(modifier)
        SettingsPage.Licenses -> LicensesSettingsPage(modifier)
        // A subpage shows once every stored value is read, so no control animates from a placeholder.
        // The labels page lays out its own column, with Save floating over it.
        SettingsPage.ChatterLabels -> if (body != null) {
            ChatterLabelsSettings(body.labelSeed, leaveGuard, viewModel, onOpenProfile, onNotice, modifier)
        }
        else -> if (body != null) {
            SettingsPageColumn(
                scrollTo = scrollTo?.takeIf { settingsPageFor(it) == current && settingsScrollsToBlock(it) },
                onScrolled = onScrolled,
                modifier = modifier,
            ) { anchor ->
                SettingsSubpage(current, body.settings, signedIn, accountName, viewModel, anchor, onOpenPage)
            }
        }
    }
}

/** What Back does on [page]; once the main list shows, Back no longer leads to the stream. */
@Composable
private fun settingsBackAction(
    page: SettingsPage,
    leaveGuard: SettingsLeaveGuard,
    backToMain: () -> Unit,
    backToNotifications: () -> Unit,
    onClose: () -> Unit,
    onBackToPlayer: (() -> Unit)?,
    onPlayerReturnDropped: () -> Unit,
): () -> Unit {
    LaunchedEffect(page) {
        if (page == SettingsPage.Main) onPlayerReturnDropped()
    }
    return {
        when (settingsBack(page, returnsToPlayer = onBackToPlayer != null)) {
            SettingsBack.Player -> leaveGuard.leave { onBackToPlayer?.invoke() }
            SettingsBack.Notifications -> backToNotifications()
            SettingsBack.Main -> backToMain()
            SettingsBack.Close -> onClose()
        }
    }
}

/** The settings and the Gist fields once both are read, or null until then. */
@Composable
private fun storedSettingsBody(viewModel: SettingsViewModel): SettingsBody? {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val savedCredentials by ChatterLabelsRepository.credentials.collectAsStateWithLifecycle()
    val credentialsLoaded by ChatterLabelsRepository.credentialsLoaded.collectAsStateWithLifecycle()
    return settingsBody(
        animatedControlValue(settings),
        animatedControlValue(
            if (credentialsLoaded) {
                chatterLabelFieldSeed(savedCredentials?.token, savedCredentials?.gistId)
            } else {
                null
            },
        ),
    )
}

/** The list of subpages and the sections that sit on the main page itself. */
@Composable
private fun SettingsMainEntries(
    anchor: SettingsScrollAnchor,
    accountName: String?,
    viewModel: SettingsViewModel,
    showUpdateNotes: OneShotRequest<Unit>?,
    onOpen: (SettingsPage) -> Unit,
) {
    SettingsNotificationPrompt()
    SettingsPageEntry(
        icon = painterResource(R.drawable.ic_chat),
        title = stringResource(R.string.settings_page_chat),
        hint = stringResource(R.string.settings_page_chat_hint),
        onOpen = { onOpen(SettingsPage.Chat) },
    )
    SettingsPageEntry(
        icon = painterResource(R.drawable.ic_alternate_email),
        title = stringResource(R.string.settings_page_mentions),
        hint = stringResource(R.string.settings_page_mentions_hint),
        onOpen = { onOpen(SettingsPage.Mentions) },
    )
    NotificationSettingsEntry(onOpen = { onOpen(SettingsPage.Notifications) })
    SettingsPageEntry(
        icon = rememberVectorPainter(Icons.Outlined.PlayArrow),
        title = stringResource(R.string.settings_section_playback),
        hint = stringResource(R.string.settings_page_playback_hint),
        onOpen = { onOpen(SettingsPage.Playback) },
    )
    HiddenCategoriesSettingsEntry(onOpen = { onOpen(SettingsPage.HiddenCategories) })
    HiddenChannelsSettingsEntry(onOpen = { onOpen(SettingsPage.HiddenChannels) })
    ChatterPortraitSettingsEntry(onOpen = { onOpen(SettingsPage.ChatterPortraits) })
    ChatterLabelsSettingsEntry(onOpen = { onOpen(SettingsPage.ChatterLabels) })
    ExperimentalSettingsEntry(accountName, onOpen = { onOpen(SettingsPage.Experimental) })
    Column(modifier = Modifier.settingsScrollAnchor(anchor)) {
        UpdateSettings(showUpdateNotes)
    }
    PremiumSettings()
    AppearanceSettings(viewModel)
    LanguageSettings()
    AppLinksSettings()
    ActivityStatisticsSettings(viewModel)
    SettingsSection(stringResource(R.string.settings_section_help))
    GesturesSettingsEntry(onOpen = { onOpen(SettingsPage.Gestures) })
    LicensesSettingsEntry(onOpen = { onOpen(SettingsPage.Licenses) })
    ProblemReportSettings()
}

/** A subpage laid out in the common column; the main, gestures, licenses, and labels pages lay out their own. */
@Composable
private fun SettingsSubpage(
    page: SettingsPage,
    settings: AppSettings,
    signedIn: Boolean,
    accountName: String?,
    viewModel: SettingsViewModel,
    anchor: SettingsScrollAnchor,
    onOpenPage: (SettingsPage) -> Unit,
) {
    when (page) {
        SettingsPage.Chat -> ChatSettings(settings, viewModel, anchor)
        SettingsPage.Mentions -> MentionSettings(settings, viewModel)
        SettingsPage.Notifications -> NotificationSettings(
            settings = settings,
            signedIn = signedIn,
            viewModel = viewModel,
            anchor = anchor,
            onOpenChannelNotifications = { onOpenPage(SettingsPage.ChannelNotifications) },
        )
        SettingsPage.Playback -> PlaybackSettings(settings, viewModel)
        SettingsPage.ChatterPortraits -> ChatterPortraitSettings(settings, viewModel)
        SettingsPage.Experimental -> ExperimentalSettings(accountName, settings, viewModel)
        SettingsPage.Main, SettingsPage.Gestures, SettingsPage.Licenses, SettingsPage.ChatterLabels,
        SettingsPage.ChannelNotifications,
        SettingsPage.HiddenCategories -> Unit
        SettingsPage.HiddenChannels -> Unit
    }
}

@Composable
internal fun SettingsSection(title: String, first: Boolean = false) {
    Text(
        text = title,
        modifier = Modifier.settingsSearchAnchor(title).padding(
            start = 16.dp,
            end = 16.dp,
            top = if (first) 8.dp else 24.dp,
            bottom = 4.dp,
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
    )
}

@Composable
internal fun SettingsToggle(
    label: String,
    hint: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .settingsSearchAnchor(label, hint)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
    ) {
        ListItem(
            supportingContent = hint?.let { { Text(it) } },
            trailingContent = {
                Switch(
                    checked = checked,
                    onCheckedChange = null,
                    enabled = enabled,
                )
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        ) {
            Text(label)
        }
    }
}
