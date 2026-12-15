package name.alexwayfer.customtv.ui.account

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import name.alexwayfer.customtv.auth.TwitchAccount
import name.alexwayfer.customtv.auth.TwitchProfileLink
import name.alexwayfer.customtv.data.ProfileDetailsRepository
import name.alexwayfer.customtv.data.TwitchCategory
import name.alexwayfer.customtv.ui.components.ChannelPreview
import name.alexwayfer.customtv.ui.components.rememberChannelProfile
import name.alexwayfer.customtv.ui.theme.appColors
import java.text.NumberFormat
import java.util.Locale

private data class ChannelAbout(
    val login: String,
    val displayName: String,
    val avatarUrl: String?,
    val bannerUrl: String?,
    val description: String?,
    val followerCount: Int?,
    val links: List<TwitchProfileLink>,
    val lastLiveMillis: Long?,
    val userId: String? = null,
)

@Composable
internal fun ChannelAboutScreen(
    channel: ChannelPreview,
    backEnabled: Boolean,
    onLeave: () -> Unit,
    onOpenChannel: (ChannelPreview) -> Unit,
    onOpenVideo: (ProfileVideoPlayback) -> Unit,
    onShowCategories: () -> Unit,
    firstTabRequest: Int,
    menu: ChannelProfileMenuItems,
    alertsAccount: ProfileAlertsAccount,
) {
    val profile = rememberChannelProfile(channel.login, preview = channel)
    val details by produceState(initialValue = ProfileDetailsRepository.cached(channel.login), channel.login) {
        // A failed load keeps what the profile already shows.
        ProfileDetailsRepository.load(channel.login)?.let { value = it }
    }
    ChannelAboutContent(
        about = ChannelAbout(
            login = profile.login,
            displayName = profile.displayName,
            avatarUrl = profile.avatarUrl,
            bannerUrl = details?.bannerUrl,
            description = details?.description,
            followerCount = details?.followerCount,
            links = details?.links.orEmpty(),
            lastLiveMillis = details?.lastLiveMillis,
            userId = details?.userId ?: profile.id,
        ),
        backEnabled = backEnabled,
        onLeave = onLeave,
        onOpenChannel = onOpenChannel,
        onOpenVideo = onOpenVideo,
        onShowCategories = onShowCategories,
        firstTabRequest = firstTabRequest,
        menu = menu,
        alertsAccount = alertsAccount,
    )
}

@Composable
internal fun AccountAboutScreen(
    account: TwitchAccount,
    onLeave: () -> Unit,
    onLogOut: () -> Unit,
    onOpenChannel: (ChannelPreview) -> Unit,
    onOpenVideo: (ProfileVideoPlayback) -> Unit,
    onShowCategories: () -> Unit,
) {
    val details by produceState(initialValue = ProfileDetailsRepository.cached(account.login), account.login) {
        ProfileDetailsRepository.load(account.login)?.let { value = it }
    }
    ChannelAboutContent(
        about = ChannelAbout(
            login = account.login,
            displayName = account.displayName,
            avatarUrl = account.avatarUrl,
            bannerUrl = details?.bannerUrl ?: account.bannerUrl,
            description = details?.description ?: account.description,
            followerCount = details?.followerCount ?: account.followerCount,
            links = details?.links ?: account.links,
            lastLiveMillis = details?.lastLiveMillis,
            userId = details?.userId ?: account.userId,
        ),
        onLeave = onLeave,
        onLogOut = onLogOut,
        onOpenChannel = onOpenChannel,
        onOpenVideo = onOpenVideo,
        onShowCategories = onShowCategories,
    )
}

/**
 * The profile, and a recent category opened over it, which leaves the profile as it was under it: closing the
 * category shows the same place again.
 */
@Composable
private fun ChannelAboutContent(
    about: ChannelAbout,
    onLeave: () -> Unit,
    onOpenChannel: (ChannelPreview) -> Unit,
    onOpenVideo: (ProfileVideoPlayback) -> Unit,
    onShowCategories: () -> Unit,
    backEnabled: Boolean = true,
    onLogOut: (() -> Unit)? = null,
    firstTabRequest: Int = 0,
    menu: ChannelProfileMenuItems? = null,
    alertsAccount: ProfileAlertsAccount? = null,
) {
    var openCategory by remember { mutableStateOf<TwitchCategory?>(null) }
    Box(Modifier.fillMaxSize()) {
        ChannelAboutPage(
            about = about,
            onLeave = onLeave,
            onOpenChannel = onOpenChannel,
            onOpenVideo = onOpenVideo,
            onOpenCategory = { openCategory = it },
            backEnabled = backEnabled,
            onLogOut = onLogOut,
            firstTabRequest = firstTabRequest,
            menu = menu,
            alertsAccount = alertsAccount,
        )
        ProfileCategoryOverlay(
            category = openCategory,
            backEnabled = backEnabled,
            onClose = { openCategory = null },
            onOpenChannel = onOpenChannel,
            onShowCategories = onShowCategories,
        )
    }
}

@Composable
private fun ChannelAboutPage(
    about: ChannelAbout,
    onLeave: () -> Unit,
    onOpenChannel: (ChannelPreview) -> Unit,
    onOpenVideo: (ProfileVideoPlayback) -> Unit,
    onOpenCategory: (TwitchCategory) -> Unit,
    backEnabled: Boolean,
    onLogOut: (() -> Unit)?,
    firstTabRequest: Int,
    menu: ChannelProfileMenuItems?,
    alertsAccount: ProfileAlertsAccount?,
) {
    BackHandler(enabled = backEnabled, onBack = onLeave)
    var viewportPx by remember { mutableIntStateOf(0) }
    var contentPx by remember { mutableIntStateOf(0) }
    var tabsPx by remember { mutableIntStateOf(0) }
    var stickyHeaderPx by remember { mutableIntStateOf(0) }
    var detailsPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val tabsMinHeight = with(density) { profileTabsMinHeightPx(viewportPx, contentPx, tabsPx).toDp() }
    val barPx = with(density) { ProfileBarHeight.roundToPx() }
    // The details start where the avatar overlaps the banner, and the tabs end above their bottom padding.
    val headerTopPx = with(density) { (BannerHeight - AvatarOverlap).roundToPx() }
    val tabRowTopPx = headerTopPx + detailsPx - with(density) { DetailsBottomPadding.roundToPx() } - tabsPx
    val scrollState = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .onSizeChanged { viewportPx = it.height },
    ) {
        Column(
            Modifier
                .verticalScroll(scrollState)
                .onSizeChanged { contentPx = it.height },
        ) {
            ProfileBanner(about.bannerUrl)
            Column(
                modifier = Modifier
                    .onSizeChanged { detailsPx = it.height }
                    .padding(horizontal = ProfileSideMargin)
                    .padding(bottom = DetailsBottomPadding)
                    .offset(y = -AvatarOverlap),
            ) {
                // The sticky header lies over this room while it is open.
                Spacer(Modifier.height(with(density) { (stickyHeaderPx - headerTopPx).coerceAtLeast(0).toDp() }))
                ProfileChatterLabels(about.userId, about.login, about.displayName)
                ProfileDescription(about.description, about.links)
                ChannelProfileTabs(
                    channelLogin = about.login,
                    backEnabled = backEnabled,
                    onOpenChannel = onOpenChannel,
                    onOpenVideo = onOpenVideo,
                    firstTabRequest = firstTabRequest,
                    aboutContent = { ChannelAboutTab(about) },
                    minHeight = tabsMinHeight,
                    tabRowPin = { profileTabRowPinPx(scrollState.value, barPx, tabRowTopPx) },
                    onOpenCategory = onOpenCategory,
                    modifier = Modifier.padding(top = 16.dp).onSizeChanged { tabsPx = it.height },
                )
            }
        }
        ProfileOverlay(
            about = about,
            onLogOut = onLogOut,
            menu = menu,
            alertsAccount = alertsAccount,
            scroll = { scrollState.value },
            onStickyHeaderHeight = { stickyHeaderPx = it },
        )
    }
}

/** The About tab: Twitch's panels of the channel, and its About page on twitch.tv. */
@Composable
private fun ChannelAboutTab(about: ChannelAbout) {
    val context = LocalContext.current
    val aboutBrowserHeightPx = aboutBrowserSheetHeightPx(LocalWindowInfo.current.containerSize.height)
    ChannelAboutPanels(
        userId = about.userId,
        onOpenOnTwitch = { openTwitchAboutInBrowser(context, about.login, aboutBrowserHeightPx) },
    )
}

/** The gray fill holds the banner's place, so the profile does not jump when the image arrives. */
@Composable
private fun ProfileBanner(url: String?) {
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(PROFILE_IMAGE_FADE_MS).build(),
        contentDescription = null,
        modifier = Modifier.fillMaxWidth().height(BannerHeight).background(appColors.surfaceAlt),
        contentScale = ContentScale.Crop,
    )
}

/** The channel's own description and links. */
@Composable
private fun ProfileDescription(description: String?, links: List<TwitchProfileLink>) {
    val context = LocalContext.current
    description?.let {
        Text(
            text = it,
            modifier = Modifier.padding(top = 16.dp),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    if (links.isNotEmpty()) {
        FlowRow(
            modifier = Modifier.padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            links.forEach { link -> ProfileLink(link) { openProfileLink(context, link.url) } }
        }
    }
}

/** What stays over the scrolled profile: the header that sticks once scrolled, and the actions at the top end. */
@Composable
private fun BoxScope.ProfileOverlay(
    about: ChannelAbout,
    onLogOut: (() -> Unit)?,
    menu: ChannelProfileMenuItems?,
    alertsAccount: ProfileAlertsAccount?,
    scroll: () -> Int,
    onStickyHeaderHeight: (Int) -> Unit,
) {
    val alerts = rememberProfileAlerts(about.userId, alertsAccount)
    val typography = MaterialTheme.typography
    ProfileStickyHeader(
        headerTop = BannerHeight - AvatarOverlap,
        barNameScale = typography.titleLarge.fontSize.value / typography.headlineSmall.fontSize.value,
        endButtons = profileEndButtons(
            hasAccountMenu = onLogOut != null,
            hasChannelMenu = menu != null,
            hasAlertsBell = alerts.visible,
        ),
        scroll = scroll,
        avatar = { ProfileHeaderAvatar(about.login, about.displayName, about.avatarUrl) },
        name = { ProfileHeaderName(about.displayName) },
        details = {
            ProfileHeaderDetails(about.login, about.displayName, about.followerCount, about.lastLiveMillis)
        },
        modifier = Modifier.onSizeChanged { onStickyHeaderHeight(it.height) },
    )
    Row(
        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (alertsAccount != null) {
            ProfileAlertsButton(
                alerts = alerts,
                channelId = about.userId,
                onOpenSettings = alertsAccount.onOpenNotificationSettings,
            )
        }
        onLogOut?.let { logOut ->
            AccountMenu(login = about.login, onLogOut = logOut)
        }
        menu?.let { items ->
            ChannelProfileMenu(
                login = about.login,
                displayName = about.displayName,
                userId = about.userId,
                items = items,
            )
        }
    }
}

private val BannerHeight = 120.dp

/** The room on each side of the profile's text; the tab row reaches past it to the screen's edges. */
internal val ProfileSideMargin = 24.dp

/** How far the avatar row reaches up over the banner. */
private val AvatarOverlap = 48.dp

private val DetailsBottomPadding = 24.dp

internal fun formatFollowerCount(count: Int, locale: Locale): String =
    NumberFormat.getIntegerInstance(locale).format(count)
