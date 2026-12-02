package name.alexwayfer.customtv.ui

import name.alexwayfer.customtv.ui.account.ProfileVideoPlayback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSessionTest {
    private val video = ProfileVideoPlayback(
        id = "1",
        channel = "channel",
        title = "Title",
        thumbnailUrl = null,
        startedAtMillis = null,
        durationSeconds = 60L,
        viewCount = 0L,
    )

    @Test
    fun openingAStreamClosesAMinimizedRecording() {
        val watchingRecording = PlayerSession(video = video, videoMinimized = true)

        val opened = watchingRecording.liveOpened()

        assertNull(opened.video)
        assertFalse(opened.videoMinimized)
    }

    @Test
    fun openingAStreamShowsItFullScreenAfterAClosedPip() {
        val opened = PlayerSession(liveMinimized = true, liveClosedWithPip = true).liveOpened()

        assertFalse(opened.liveMinimized)
        assertFalse(opened.liveClosedWithPip)
    }

    @Test
    fun openingARecordingShowsItFullScreenAndTakesTheStreamStateFromTheDecision() {
        val opened = PlayerSession(videoMinimized = true).videoOpened(video, liveMinimized = true)

        assertEquals(video, opened.video)
        assertFalse(opened.videoMinimized)
        assertTrue(opened.liveMinimized)
    }

    @Test
    fun closingARecordingForgetsItsMiniPlayer() {
        val closed = PlayerSession(video = video, videoMinimized = true).videoClosed()

        assertNull(closed.video)
        assertFalse(closed.videoMinimized)
    }

    @Test
    fun closingPipStopsTheStreamAndExpandsItForTheReturn() {
        val closed = PlayerSession(liveMinimized = true).livePipClosed()

        assertTrue(closed.liveClosedWithPip)
        assertFalse(closed.liveMinimized)
        assertFalse(closed.livePipResumed().liveClosedWithPip)
    }

    @Test
    fun expandingPipShowsTheRecordingFullScreen() {
        val expanded = PlayerSession(video = video, videoMinimized = true)
            .pipExpanded(watching = false, section = AppSection.Home)

        assertFalse(expanded.videoMinimized)
        assertEquals(video, expanded.video)
    }

    @Test
    fun expandingPipShowsTheStreamFullScreen() {
        assertFalse(
            PlayerSession(liveMinimized = true).pipExpanded(watching = true, section = AppSection.Home).liveMinimized,
        )
    }

    @Test
    fun expandingPipWithoutAStreamKeepsItsState() {
        assertTrue(
            PlayerSession(liveMinimized = true).pipExpanded(watching = false, section = AppSection.Home).liveMinimized,
        )
    }

    @Test
    fun expandingPipFromAMiniStreamOverSettingsExpandsTheStream() {
        val session = PlayerSession(liveMinimized = true)

        assertFalse(session.pipReturnsToSection(watching = true, section = AppSection.Settings))
        assertFalse(session.pipExpanded(watching = true, section = AppSection.Settings).liveMinimized)
    }

    @Test
    fun expandingPipFromAMiniRecordingOverSettingsExpandsTheRecording() {
        val session = PlayerSession(video = video, videoMinimized = true)

        assertFalse(session.pipReturnsToSection(watching = false, section = AppSection.Settings))
        assertFalse(session.pipExpanded(watching = false, section = AppSection.Settings).videoMinimized)
    }

    @Test
    fun expandingPipFromAMiniRecordingOverWhispersReturnsToWhispers() {
        val session = PlayerSession(video = video, videoMinimized = true)

        assertTrue(session.pipExpanded(watching = false, section = AppSection.Whispers).videoMinimized)
    }

    @Test
    fun expandingPipFromAFullStreamOverAProfileShowsItFullScreen() {
        val session = PlayerSession()

        assertFalse(session.pipReturnsToSection(watching = true, section = AppSection.ChannelProfile))
        assertFalse(session.pipExpanded(watching = true, section = AppSection.ChannelProfile).liveMinimized)
    }

    @Test
    fun theSectionAMiniStreamReturnsToStaysComposedInPip() {
        val session = PlayerSession(liveMinimized = true)

        assertTrue(session.sectionKeptInPip(inPictureInPicture = true, watching = true, AppSection.Whispers))
        assertFalse(session.sectionKeptInPip(inPictureInPicture = false, watching = true, AppSection.Whispers))
        assertFalse(session.sectionKeptInPip(inPictureInPicture = true, watching = true, AppSection.Settings))
        assertFalse(session.sectionKeptInPip(inPictureInPicture = true, watching = true, AppSection.Home))
    }

    @Test
    fun theSectionUnderAFullPlayerStaysComposedInPip() {
        val live = PlayerSession(liveMinimized = false)
        val recording = PlayerSession(video = video, videoMinimized = false)

        assertTrue(live.sectionKeptInPip(inPictureInPicture = true, watching = true, AppSection.Explore))
        assertTrue(live.sectionKeptInPip(inPictureInPicture = true, watching = true, AppSection.ChannelProfile))
        assertTrue(recording.sectionKeptInPip(inPictureInPicture = true, watching = false, AppSection.Account))
        assertFalse(live.sectionKeptInPip(inPictureInPicture = true, watching = true, AppSection.Whispers))
        assertFalse(live.sectionKeptInPip(inPictureInPicture = true, watching = true, AppSection.Settings))
        assertFalse(live.sectionKeptInPip(inPictureInPicture = true, watching = true, AppSection.Home))
    }

    @Test
    fun minimizingOnePlayerLeavesTheOtherAlone() {
        val session = PlayerSession(video = video)

        assertEquals(video, session.withLiveMinimized(true).video)
        assertFalse(session.withVideoMinimized(true).liveMinimized)
    }

    @Test
    fun openingWhispersMinimizesTheStream() {
        assertTrue(PlayerSession().whispersOpened(watching = true).liveMinimized)
    }

    @Test
    fun openingWhispersMinimizesTheRecording() {
        val opened = PlayerSession(video = video).whispersOpened(watching = false)

        assertTrue(opened.videoMinimized)
        assertEquals(video, opened.video)
    }

    @Test
    fun returningFromWhispersExpandsTheStream() {
        assertFalse(PlayerSession(liveMinimized = true).returnedFromWhispers(watching = true).liveMinimized)
    }

    @Test
    fun returningFromWhispersExpandsTheRecording() {
        val returned = PlayerSession(video = video, videoMinimized = true).returnedFromWhispers(watching = false)

        assertFalse(returned.videoMinimized)
        assertEquals(video, returned.video)
    }

    @Test
    fun aSectionOpenedFromANotificationMinimizesTheStreamAndTheRecording() {
        assertTrue(PlayerSession().coveringPlayerMinimized(watching = true).liveMinimized)
        assertTrue(PlayerSession(video = video).coveringPlayerMinimized(watching = false).videoMinimized)
        assertEquals(PlayerSession(), PlayerSession().coveringPlayerMinimized(watching = false))
    }

    @Test
    fun openingWhispersWithoutAPlayerKeepsItsState() {
        assertEquals(PlayerSession(), PlayerSession().whispersOpened(watching = false))
    }

    @Test
    fun aFullScreenStreamIsExpandedAgainAfterTheWhispersSection() {
        assertTrue(PlayerSession().fullScreenBeforeWhispers(watching = true))
    }

    @Test
    fun aFullScreenRecordingIsExpandedAgainAfterTheWhispersSection() {
        assertTrue(PlayerSession(video = video).fullScreenBeforeWhispers(watching = false))
    }

    @Test
    fun aMiniPlayerStaysMinimizedAfterTheWhispersSection() {
        assertFalse(PlayerSession(liveMinimized = true).fullScreenBeforeWhispers(watching = true))
        assertFalse(PlayerSession(video = video, videoMinimized = true).fullScreenBeforeWhispers(watching = false))
    }

    @Test
    fun theSleepTimerClosesAMinimizedRecording() {
        val fired = PlayerSession(video = video, videoMinimized = true).sleepTimerFired()

        assertNull(fired.video)
        assertFalse(fired.videoMinimized)
    }

    @Test
    fun theSleepTimerLeavesNoMinimizedStreamBehind() {
        assertFalse(PlayerSession(liveMinimized = true).sleepTimerFired().liveMinimized)
    }

    @Test
    fun backOnAFullRecordingOpenedOverAStreamReturnsToIt() {
        val opened = PlayerSession().videoOpened(video, liveMinimized = false, returnChannel = "praden")

        assertEquals("praden", opened.videoBackReturnChannel)
    }

    @Test
    fun backOnAMinimizedRecordingKeepsTheReturnForWhenItExpands() {
        val opened = PlayerSession().videoOpened(video, liveMinimized = false, returnChannel = "praden")

        assertNull(opened.withVideoMinimized(true).videoBackReturnChannel)
        assertEquals("praden", opened.withVideoMinimized(true).withVideoMinimized(false).videoBackReturnChannel)
    }

    @Test
    fun aRecordingOpenedAnotherWayReturnsNowhere() {
        val linked = PlayerSession().videoOpened(video, liveMinimized = false, returnChannel = "praden")

        assertNull(linked.videoOpened(video, liveMinimized = false).videoBackReturnChannel)
    }

    @Test
    fun closingTheRecordingOrOpeningAStreamForgetsTheReturn() {
        val opened = PlayerSession().videoOpened(video, liveMinimized = false, returnChannel = "praden")

        assertNull(opened.videoClosed().videoReturnChannel)
        assertNull(opened.liveOpened().videoReturnChannel)
        assertNull(opened.sleepTimerFired().videoReturnChannel)
    }

    @Test
    fun withoutAPlayerNothingIsExpandedAfterTheWhispersSection() {
        assertFalse(PlayerSession().fullScreenBeforeWhispers(watching = false))
    }
}
