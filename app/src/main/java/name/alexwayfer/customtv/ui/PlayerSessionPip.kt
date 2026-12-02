package name.alexwayfer.customtv.ui

/** Closing picture-in-picture stops the stream; returning to the app shows it again full screen. */
internal fun PlayerSession.livePipClosed(): PlayerSession =
    copy(liveClosedWithPip = true, liveMinimized = false)

internal fun PlayerSession.livePipResumed(): PlayerSession = copy(liveClosedWithPip = false)

/**
 * The player in picture-in-picture was minimized over [section], a section other than Home or Settings, so expanding
 * it brings that section back with the mini player, as it was left. Settings hides the mini player and is left behind
 * when expanding the player from picture-in-picture.
 */
internal fun PlayerSession.pipReturnsToSection(watching: Boolean, section: AppSection): Boolean =
    section != AppSection.Home &&
        section != AppSection.Settings &&
        if (video != null) videoMinimized else watching && liveMinimized

private fun PlayerSession.playerCoversSection(watching: Boolean, section: AppSection): Boolean =
    (watching || video != null) && sectionStaysUnderPlayer(section)

/**
 * While picture-in-picture shows only the player, the section it returns to or covers stays composed out of sight,
 * so its open page and layout are still there when picture-in-picture expands.
 */
internal fun PlayerSession.sectionKeptInPip(
    inPictureInPicture: Boolean,
    watching: Boolean,
    section: AppSection,
): Boolean = inPictureInPicture &&
    (pipReturnsToSection(watching, section) || playerCoversSection(watching, section))

/** Keeps the last full-screen value for hidden background layers while picture-in-picture resizes the window. */
internal fun <T> retainedInPip(inPictureInPicture: Boolean, current: T, remembered: T?): T =
    if (inPictureInPicture && remembered != null) remembered else current

/**
 * Expanding picture-in-picture back into the app shows the player that was in it full screen, unless it was
 * minimized over a section it returns to.
 */
internal fun PlayerSession.pipExpanded(watching: Boolean, section: AppSection): PlayerSession =
    if (pipReturnsToSection(watching, section)) {
        this
    } else {
        copy(
            liveMinimized = !watching && liveMinimized,
            videoMinimized = video == null && videoMinimized,
        )
    }
