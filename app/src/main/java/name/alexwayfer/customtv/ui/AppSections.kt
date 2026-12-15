package name.alexwayfer.customtv.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import name.alexwayfer.customtv.data.TwitchCategory
import name.alexwayfer.customtv.ui.account.AccountLoginScreen
import name.alexwayfer.customtv.ui.account.AccountScreen
import name.alexwayfer.customtv.ui.account.ChannelAboutScreen
import name.alexwayfer.customtv.ui.account.ProfileAlertsAccount
import name.alexwayfer.customtv.ui.account.channelProfileMenuItems
import name.alexwayfer.customtv.ui.components.ChannelPreview
import name.alexwayfer.customtv.ui.explore.ExploreSection
import name.alexwayfer.customtv.ui.home.HomeChannelTarget
import name.alexwayfer.customtv.ui.home.HomeScreen
import name.alexwayfer.customtv.ui.home.homeChannelTarget
import name.alexwayfer.customtv.ui.settings.SettingsScrollTarget
import name.alexwayfer.customtv.ui.theme.appColors
import name.alexwayfer.customtv.ui.watch.OneShotRequest
import name.alexwayfer.customtv.ui.watch.PlayerSheetReturn
import name.alexwayfer.customtv.ui.watch.hiddenAtFullSize
import name.alexwayfer.customtv.ui.whispers.WhispersSection

/** Home and the navigation bar or rail; Home stays under the full player and hidden at full size in PiP. */
@Composable
internal fun AppHomeLayer(scene: AppScene, layout: AppLayout, modifier: Modifier) {
    val shell = scene.shell
    Row(modifier.fillMaxSize()) {
        if (layout.railShown) {
            AppNavigation(scene, layout, Modifier.onSizeChanged { shell.navigationRailWidthPx = it.width })
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val homeUnderFullPlayer = scene.watching && !shell.player.liveMinimized && shell.fullPlayerCovering
                if (shell.section == AppSection.Home || homeUnderFullPlayer) {
                    // Home leaves composition under another section; this keeps its scroll position for the way back.
                    scene.homeState.SaveableStateProvider(AppSection.Home) { AppHome(scene) }
                }
            }
            if (layout.bottomBarShown) {
                AppNavigation(scene, layout, Modifier.onSizeChanged { shell.navigationBarHeightPx = it.height })
            }
        }
    }
}

@Composable
private fun AppNavigation(scene: AppScene, layout: AppLayout, modifier: Modifier) {
    val shell = scene.shell
    AppNavigationBar(
        rail = layout.navigationRail,
        section = shell.section,
        account = scene.account,
        onHome = {
            if (navigationTapReselects(shell.section, AppSection.Home)) shell.homeListToTop = OneShotRequest(Unit)
            shell.section = AppSection.Home
        },
        onExplore = {
            if (navigationTapReselects(shell.section, AppSection.Explore)) {
                shell.exploreReselected = OneShotRequest(Unit)
            }
            shell.section = AppSection.Explore
        },
        onWhispers = scene::openWhispers,
        onAccount = { shell.section = AppSection.Account },
        onLogIn = scene::logIn,
        onSettings = {
            if (navigationTapReselects(shell.section, AppSection.Settings)) {
                shell.settingsReselected = OneShotRequest(Unit)
            }
            shell.section = AppSection.Settings
        },
        modifier = modifier,
    )
}

@Composable
private fun AppHome(scene: AppScene) {
    val shell = scene.shell
    val accountViewModel = scene.accountViewModel
    val player = shell.player
    HomeScreen(
        viewModel = scene.homeViewModel,
        homeVisible = shell.section == AppSection.Home && (!scene.watching || (player.liveMinimized && !scene.inPip)),
        signedIn = scene.account != null,
        followsReady = scene.accountState.followsReady,
        signedInUserId = scene.account?.userId,
        followAccess = accountViewModel.session::userAccess,
        earlyFollowAccess = accountViewModel.session::freshSavedAccess,
        onFollowPermissionRejected = accountViewModel::rejectForNewPermissions,
        scrollListToTop = shell.homeListToTop,
        padForIme = homeUsesImePadding(shell.keepNavigationBarWhileImeCloses, shell.homeSearchOpen),
        onSearchOpenChange = { shell.homeSearchOpen = it },
        onOpenCategory = scene::openExploreCategory,
        onWatch = { channel -> scene.openChannel(channel, true) },
        onOpenProfile = { channel -> scene.openProfileFrom(AppSection.Home, channel) },
        onLogIn = scene::logIn,
    )
}

/** Opens [channel]'s profile from a section at the top of the app, which Back from the profile returns to. */
private fun AppScene.openProfileFrom(section: AppSection, channel: ChannelPreview) {
    homeViewModel.addRecent(channel.login)
    shell.profileChannel = channel
    shell.profileOpenedFrom = section
    shell.section = AppSection.ChannelProfile
}

/** Opens Explore on its categories, as a category's tag filtered them from a profile. */
private fun AppScene.showExploreCategories() {
    shell.exploreShowCategories = OneShotRequest(Unit)
    shell.section = AppSection.Explore
}

/** Opens [category] in Explore, over its categories, as the search picked it from Home or from Explore itself. */
private fun AppScene.openExploreCategory(category: TwitchCategory) {
    shell.exploreOpenCategory = OneShotRequest(ExploreCategoryOpen(category))
    shell.section = AppSection.Explore
}
/**
 * The sections over Home: the whispers, the account, a channel's profile, and the settings. A [hidden] section stays
 * composed at [fullSize] without being placed, under picture-in-picture.
 */
@Composable
internal fun AppSections(scene: AppScene, layout: AppLayout, hidden: Boolean, fullSize: Constraints) {
    val shell = scene.shell
    val density = LocalDensity.current
    AnimatedContent(
        targetState = shell.section,
        modifier = Modifier
            .hiddenAtFullSize(hidden, fullSize)
            .fillMaxSize()
            .appSectionNavigationPadding(
                railWidth = if (layout.railShown) with(density) { shell.navigationRailWidthPx.toDp() } else 0.dp,
                bottomBarHeight = if (layout.bottomBarShown) {
                    with(density) { shell.navigationBarHeightPx.toDp() }
                } else {
                    0.dp
                },
            )
            .then(if (shell.section == AppSection.Home) Modifier.clearAndSetSemantics {} else Modifier),
        contentAlignment = Alignment.TopStart,
        transitionSpec = {
            if (targetState == AppSection.ChannelProfile || shell.settingsOverPlayer != PlayerSettingsFade.None) {
                ContentTransform(EnterTransition.None, ExitTransition.None)
            } else {
                ContentTransform(
                    fadeIn(tween(SECTION_FADE_MS)),
                    fadeOut(tween(SECTION_FADE_MS)),
                    sizeTransform = null,
                )
            }
        },
        label = "app section",
    ) { page ->
        if (page != AppSection.Home) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(appColors.background),
            ) {
                AppSectionPage(scene, page)
            }
        }
    }
}

@Composable
private fun AppSectionPage(scene: AppScene, page: AppSection) {
    val shell = scene.shell
    if (page == AppSection.Whispers) {
        WhispersSection(
            onConversationOpenChange = { shell.whisperConversationOpen = it },
            onClosed = { returnCard ->
                val canFadePlayer = shell.expandPlayerAfterWhispers && scene.watching && !scene.inPip
                if (canFadePlayer && shell.whisperConversationOpen) {
                    if (returnCard != null) {
                        shell.playerSheetReopen = OneShotRequest(PlayerSheetReturn.WhisperChatter(returnCard))
                    }
                    shell.settingsOverPlayer = PlayerSettingsFade.Closing
                    shell.player = shell.player.returnedFromWhispers(true)
                } else {
                    shell.section = shell.sectionBeforeWhispers
                    if (shell.expandPlayerAfterWhispers) {
                        shell.player = shell.player.returnedFromWhispers(scene.watching)
                        if (returnCard != null) {
                            shell.playerSheetReopen = OneShotRequest(PlayerSheetReturn.WhisperChatter(returnCard))
                        }
                    }
                }
                shell.expandPlayerAfterWhispers = false
            },
            onOpenChannel = { channel ->
                shell.profileChannel = channel
                shell.profileOpenedFrom = AppSection.Whispers
                shell.section = AppSection.ChannelProfile
            },
            onOpenChatterCard = scene.openWhisperChatterCard(),
            // As the navigation's Settings does, at the whispers' block.
            onOpenSettings = {
                shell.settingsScrollTarget = SettingsScrollTarget.Whispers
                shell.section = AppSection.Settings
            },
        )
    }
    if (page == AppSection.Explore) {
        // Kept like Home's, so the list is where it was after another section.
        scene.homeState.SaveableStateProvider(AppSection.Explore) { ExploreSectionPage(scene) }
    }
    if (page == AppSection.Account) AccountSectionPage(scene)
    if (page == AppSection.ChannelProfile) {
        shell.profileChannel?.let { channel -> ProfileSectionPage(scene, channel) }
    }
    if (page == AppSection.Settings) SettingsSectionPage(scene)
}

@Composable
private fun ExploreSectionPage(scene: AppScene) {
    val shell = scene.shell
    ExploreSection(
        homeViewModel = scene.homeViewModel,
        signedIn = scene.account != null,
        // A full stream over Explore minimizes on Back first, as over a profile.
        backEnabled = profileHandlesBack(scene.watching, shell.player.liveMinimized),
        reselected = shell.exploreReselected,
        showCategories = shell.exploreShowCategories,
        openCategory = shell.exploreOpenCategory,
        closeCategory = shell.exploreCloseCategory,
        onBackToPlayer = if (scene.playerMinimized) scene::expandPlayerOverExploreCategory else null,
        onBackToSettings = scene::showHiddenCategories,
        onBack = { shell.section = AppSection.Home },
        onOpen = { channel, live ->
            when (homeChannelTarget(live)) {
                HomeChannelTarget.Stream -> scene.openChannel(channel, true)
                HomeChannelTarget.Profile -> scene.openProfileFrom(AppSection.Explore, channel)
            }
        },
        onOpenCategory = scene::openExploreCategory,
        onSearchOpenChange = { shell.homeSearchOpen = it },
    )
}

@Composable
private fun AccountSectionPage(scene: AppScene) {
    val shell = scene.shell
    val accountViewModel = scene.accountViewModel
    val signedIn = scene.account
    val accountPage = accountSectionPage(scene.accountState.loggingIn, signedIn = signedIn != null)
    if (accountPage == AccountSectionPage.LoginLoader) {
        val reopenShown by accountViewModel.deviceLogin.reopen.shown.collectAsStateWithLifecycle()
        AccountLoginScreen(
            reopenShown = reopenShown && scene.accountState.loginPrompt != null,
            onReopen = { shell.loginPageReopen = OneShotRequest(Unit) },
            onCancel = accountViewModel.deviceLogin::cancel,
        )
    }
    if (accountPage == AccountSectionPage.Profile && signedIn != null) {
        AccountScreen(
            account = signedIn,
            onLeave = { shell.section = AppSection.Home },
            onLogOut = {
                accountViewModel.logOut()
                shell.section = AppSection.Home
            },
            onOpenChannel = { channel -> scene.openChannel(channel, false) },
            onOpenVideo = scene::openProfileVideo,
            onShowCategories = scene::showExploreCategories,
        )
    }
}

@Composable
private fun ProfileSectionPage(scene: AppScene, channel: ChannelPreview) {
    val shell = scene.shell
    val account = scene.account
    ChannelAboutScreen(
        channel = channel,
        menu = channelProfileMenuItems(account?.login, channel.login),
        backEnabled = profileHandlesBack(scene.watching, shell.player.liveMinimized),
        onLeave = {
            when (val back = profileBack(shell.profileOpenedFrom, scene.watching, shell.player.liveMinimized)) {
                ProfileBack.ExpandPlayer -> {
                    shell.profileClosesUnderPlayer = true
                    shell.player = shell.player.withLiveMinimized(false)
                }
                is ProfileBack.Show -> shell.section = back.section
            }
            shell.profileOpenedFrom = null
        },
        onOpenChannel = { target -> scene.openChannel(target, false) },
        onOpenVideo = scene::openProfileVideo,
        onShowCategories = scene::showExploreCategories,
        firstTabRequest = shell.profileFirstTabRequest,
        alertsAccount = ProfileAlertsAccount(
            ownUserId = account?.userId,
            followedIds = scene.followedIds,
            readOwnFollow = scene::readOwnFollow,
            onFollowsChanged = { scene.homeViewModel.follows.reload(scene.accountViewModel.session::userAccess) },
            onOpenNotificationSettings = {
                shell.settingsScrollTarget = SettingsScrollTarget.Notifications
                shell.section = AppSection.Settings
            },
        ),
    )
}

internal const val SECTION_FADE_MS = 200
