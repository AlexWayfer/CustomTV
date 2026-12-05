package name.alexwayfer.customtv.ui

/**
 * A profile, a channel's or the account's own, and Explore stay under a stream opened from them, and the stream
 * minimizes onto them, so the list or the profile is where it was.
 */
internal fun sectionStaysUnderPlayer(section: AppSection): Boolean =
    section == AppSection.ChannelProfile || section == AppSection.Account || section == AppSection.Explore

/** A covering player leaves Home behind it, except over a profile, which it returns to. */
internal fun sectionBehindOpenPlayer(section: AppSection, playerCovering: Boolean): AppSection =
    if (playerCovering && !sectionStaysUnderPlayer(section)) AppSection.Home else section

internal fun showAppShell(
    inPictureInPicture: Boolean,
    watching: Boolean,
    minimized: Boolean,
    section: AppSection,
    settingsOverPlayer: Boolean = false,
): Boolean {
    val yields = !watching || minimized || sectionStaysUnderPlayer(section)
    return !inPictureInPicture && (yields || settingsOverPlayer)
}

/**
 * A full stream stays over the channel profile it was opened from, and the profile stays composed
 * under it. Back then minimizes the stream; the profile handles Back again once the stream is minimized.
 */
internal fun profileHandlesBack(watching: Boolean, liveMinimized: Boolean): Boolean = !watching || liveMinimized

internal fun profileBackExpandsPlayer(watching: Boolean, minimized: Boolean): Boolean =
    watching && minimized

internal sealed interface ProfileBack {
    data object ExpandPlayer : ProfileBack
    data class Show(val section: AppSection) : ProfileBack
}

/**
 * Back from a channel profile returns where it was opened: a section it was opened from comes
 * first, a profile opened from the stream expands it, and anything else goes Home.
 */
internal fun profileBack(openedFrom: AppSection?, watching: Boolean, minimized: Boolean): ProfileBack = when {
    openedFrom != null -> ProfileBack.Show(openedFrom)
    profileBackExpandsPlayer(watching, minimized) -> ProfileBack.ExpandPlayer
    else -> ProfileBack.Show(AppSection.Home)
}

/**
 * Back from a profile expands the stream over it, and the profile closes once the stream covers
 * the screen, so the stream's next Back minimizes it onto Home. A stream expanded any other way
 * keeps the section under it.
 */
internal fun sectionAfterPlayerExpands(section: AppSection, profileClosing: Boolean): AppSection =
    if (profileClosing && section == AppSection.ChannelProfile) AppSection.Home else section

internal data class ProfileVideoOpenDecision(
    val section: AppSection,
    val minimized: Boolean,
    val closeLivePlayer: Boolean,
)

/**
 * The stream a recording or a clip opened from a link returns to on Back: the [channel] watched full screen as the
 * link came, such as from its own chat. A minimized stream, or none, leaves nothing to return to, and Back minimizes
 * the player.
 */
internal fun linkedVideoReturnChannel(watching: Boolean, liveMinimized: Boolean, channel: String?): String? =
    channel?.takeIf { watching && !liveMinimized }

internal fun profileVideoOpenDecision(
    section: AppSection,
    minimized: Boolean,
    watching: Boolean,
): ProfileVideoOpenDecision = ProfileVideoOpenDecision(
    section = section,
    minimized = minimized,
    closeLivePlayer = watching,
)

/**
 * Whether an entry of the stream's `NavHost` leaves composition without waiting for the host's transition frames:
 * while no frames are drawn, `SeekableTransitionState` cannot advance, so a displaced channel would stay alive beside
 * the new one, and stay retired once frames return until it becomes current again.
 */
internal fun watchRouteRetired(
    isCurrent: Boolean,
    previouslyRetired: Boolean,
    drawingFrames: Boolean,
): Boolean = !isCurrent && (previouslyRetired || !drawingFrames)

/** Whether opening a channel from the stream slides the new player in; unseen transitions skip the animation. */
internal fun openChannelAnimatesFromStream(fullPlayerCovering: Boolean, drawingFrames: Boolean): Boolean =
    fullPlayerCovering && drawingFrames
