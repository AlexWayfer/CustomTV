package name.alexwayfer.customtv

import android.app.Application
import android.content.ComponentName
import name.alexwayfer.customtv.player.PlayerPlayback
import name.alexwayfer.customtv.player.StreamPlayback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class PipActionsTest {
    @Test
    fun liveStreamShowsPauseAndAudioOnlyWhileStartingOrPlaying() {
        assertEquals(
            listOf(
                PipAction(PipActionKind.Pause, enabled = true),
                PipAction(PipActionKind.AudioOnly, enabled = true),
            ),
            pipActions(PlayerPlayback.Starting, playbackConfirmed = false, seekable = false),
        )
        assertEquals(
            listOf(
                PipAction(PipActionKind.Pause, enabled = true),
                PipAction(PipActionKind.AudioOnly, enabled = true),
            ),
            pipActions(PlayerPlayback.Playing, playbackConfirmed = true, seekable = false),
        )
    }

    @Test
    fun liveStreamShowsPlayAndAudioOnlyWhilePausedAndDisablesBothWhileOffline() {
        assertEquals(
            listOf(
                PipAction(PipActionKind.Play, enabled = true),
                PipAction(PipActionKind.AudioOnly, enabled = true),
            ),
            pipActions(PlayerPlayback.Paused, playbackConfirmed = true, seekable = false),
        )
        assertEquals(
            listOf(
                PipAction(PipActionKind.Play, enabled = false),
                PipAction(PipActionKind.AudioOnly, enabled = false),
            ),
            pipActions(PlayerPlayback.Offline, playbackConfirmed = false, seekable = false),
        )
    }

    @Test
    fun recordingKeepsSeekButtonsDisabledUntilPlaybackIsConfirmed() {
        assertEquals(
            listOf(
                PipAction(PipActionKind.SeekBack, enabled = false),
                PipAction(PipActionKind.Pause, enabled = true),
                PipAction(PipActionKind.SeekForward, enabled = false),
            ),
            pipActions(PlayerPlayback.Starting, playbackConfirmed = false, seekable = true),
        )
        assertEquals(
            listOf(
                PipAction(PipActionKind.SeekBack, enabled = false),
                PipAction(PipActionKind.Play, enabled = true),
                PipAction(PipActionKind.SeekForward, enabled = false),
            ),
            pipActions(PlayerPlayback.Paused, playbackConfirmed = false, seekable = true),
        )
    }

    @Test
    fun recordingEnablesSeekButtonsAroundPlayOrPauseOnceConfirmed() {
        assertEquals(
            listOf(
                PipAction(PipActionKind.SeekBack, enabled = true),
                PipAction(PipActionKind.Pause, enabled = true),
                PipAction(PipActionKind.SeekForward, enabled = true),
            ),
            pipActions(PlayerPlayback.Playing, playbackConfirmed = true, seekable = true),
        )
        assertEquals(
            listOf(
                PipAction(PipActionKind.SeekBack, enabled = true),
                PipAction(PipActionKind.Play, enabled = true),
                PipAction(PipActionKind.SeekForward, enabled = true),
            ),
            pipActions(PlayerPlayback.Paused, playbackConfirmed = true, seekable = true),
        )
        assertEquals(
            listOf(
                PipAction(PipActionKind.SeekBack, enabled = true),
                PipAction(PipActionKind.Pause, enabled = true),
                PipAction(PipActionKind.SeekForward, enabled = true),
            ),
            pipActions(PlayerPlayback.Starting, playbackConfirmed = true, seekable = true),
        )
    }

    @Test
    fun seekPositionMovesTenSecondsAndStaysWithinKnownBounds() {
        assertEquals(110_000L, pipSeekPositionMs(positionMs = 100_000L, deltaSeconds = 10, durationSeconds = 600))
        assertEquals(90_000L, pipSeekPositionMs(positionMs = 100_000L, deltaSeconds = -10, durationSeconds = 600))
        assertEquals(0L, pipSeekPositionMs(positionMs = 7_000L, deltaSeconds = -10, durationSeconds = 600))
        assertEquals(600_000L, pipSeekPositionMs(positionMs = 595_000L, deltaSeconds = 10, durationSeconds = 600))
        assertEquals(110_000L, pipSeekPositionMs(positionMs = 100_000L, deltaSeconds = 10, durationSeconds = 0))
        assertEquals(630_000L, pipSeekPositionMs(positionMs = 620_000L, deltaSeconds = 10, durationSeconds = 600))
    }

    @Test
    fun receiverPlaysPausesAndSeeksConfirmedPlaybackByTenSeconds() {
        val context = RuntimeEnvironment.getApplication()
        var playCalls = 0
        var pauseCalls = 0
        val soughtSeconds = mutableListOf<Double>()
        val commands = StreamPlayback.Commands(
            play = { playCalls++ },
            pause = { onRun ->
                pauseCalls++
                onRun()
            },
            seek = { seconds -> soughtSeconds += seconds },
            close = {},
        )
        StreamPlayback.bind(commands, context)
        try {
            StreamPlayback.reportActualState(playing = true)
            val playingActions = pipRemoteActions(
                context = context,
                actions = pipActions(PlayerPlayback.Playing, playbackConfirmed = true, seekable = true),
                durationSeconds = 30,
            )
            assertEquals(3, playingActions.size)

            val receiver = PipActionReceiver()
            receiver.onReceive(context, shadowOf(playingActions[1].actionIntent).savedIntent)
            assertEquals(1, pauseCalls)
            assertTrue(StreamPlayback.userPaused)

            val pausedActions = pipRemoteActions(
                context = context,
                actions = pipActions(PlayerPlayback.Paused, playbackConfirmed = true, seekable = true),
                durationSeconds = 30,
            )
            assertNotEquals(playingActions[1].actionIntent, pausedActions[1].actionIntent)
            receiver.onReceive(context, shadowOf(pausedActions[1].actionIntent).savedIntent)
            assertEquals(1, playCalls)
            assertFalse(StreamPlayback.userPaused)

            StreamPlayback.reportActualState(playing = true)
            StreamPlayback.reportPosition(15.0)
            receiver.onReceive(context, shadowOf(playingActions[2].actionIntent).savedIntent)
            assertEquals(listOf(25.0), soughtSeconds)

            receiver.onReceive(context, shadowOf(playingActions[2].actionIntent).savedIntent)
            assertEquals(listOf(25.0, 30.0), soughtSeconds)

            StreamPlayback.reportPosition(6.0)
            receiver.onReceive(context, shadowOf(playingActions[0].actionIntent).savedIntent)
            assertEquals(listOf(25.0, 30.0, 0.0), soughtSeconds)

            StreamPlayback.prepareForChannel()
            receiver.onReceive(context, shadowOf(playingActions[2].actionIntent).savedIntent)
            assertEquals(listOf(25.0, 30.0, 0.0), soughtSeconds)
        } finally {
            StreamPlayback.unbind(commands)
            StreamPlayback.prepareForChannel()
        }
    }

    @Test
    fun manifestRegistersNonExportedReceiverAndPipParamsSetsCustomActions() {
        val context = RuntimeEnvironment.getApplication()
        val info = context.packageManager.getReceiverInfo(ComponentName(context, PipActionReceiver::class.java), 0)
        assertFalse(info.exported)

        val controller = Robolectric.buildActivity(MainActivity::class.java).create()
        try {
            val activity = controller.get()
            activity.updatePip(enabled = true, target = PipPlaybackTarget(seekable = false))
            val liveActions = activity.pipParams(autoEnter = true).actions
            assertEquals(2, liveActions.size)
            assertEquals(context.getString(R.string.player_pause), liveActions[0].title.toString())
            assertEquals(context.getString(R.string.player_audio_only), liveActions[1].title.toString())

            StreamPlayback.pause()
            val pausedLiveActions = activity.pipParams(autoEnter = true).actions
            assertEquals(2, pausedLiveActions.size)
            assertEquals(context.getString(R.string.player_play), pausedLiveActions[0].title.toString())
            assertEquals(context.getString(R.string.player_audio_only), pausedLiveActions[1].title.toString())

            activity.updatePip(enabled = true, target = PipPlaybackTarget(seekable = true, durationSeconds = 120))
            val recordingActions = activity.pipParams(autoEnter = true).actions
            assertEquals(3, recordingActions.size)
        } finally {
            StreamPlayback.prepareForChannel()
            controller.destroy()
        }
    }
}
