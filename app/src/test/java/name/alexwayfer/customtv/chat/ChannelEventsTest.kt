package name.alexwayfer.customtv.chat

import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelEventsTest {
    @Test
    fun pollUpdateFrameCountsVotesAndTheTimeLeftFromNow() {
        val poll = ChannelPollParser.parseFrame(pollFrame("POLL_UPDATE", "ACTIVE", votes = listOf(0, 1, 0, 1)), NOW)

        assertEquals("5fc45bdd", poll?.id)
        assertEquals("Тест", poll?.title)
        assertEquals(ChannelPollStatus.Active, poll?.status)
        assertEquals(listOf(0, 1, 0, 1), poll?.choices?.map { it.votes })
        assertEquals(2, poll?.totalVotes)
        assertEquals(600_000L, poll?.durationMillis)
        assertEquals(NOW + 222_502L, poll?.endsAtMillis)
    }

    @Test
    fun completedPollShowsItsResultsAndAnArchivedOneIsHidden() {
        assertEquals(
            ChannelPollStatus.Ended,
            ChannelPollParser.parseFrame(pollFrame("POLL_COMPLETE", "COMPLETED"), NOW)?.status,
        )
        assertEquals(
            ChannelPollStatus.Hidden,
            ChannelPollParser.parseFrame(pollFrame("POLL_ARCHIVE", "COMPLETED"), NOW)?.status,
        )
    }

    @Test
    fun pollSharesRoundToPercentAndAnEmptyPollHasNoLeader() {
        assertEquals(33, pollChoicePercent(1, 3))
        assertEquals(0, pollChoicePercent(0, 0))
        val empty = ChannelPollParser.parseFrame(pollFrame("POLL_CREATE", "ACTIVE"), NOW)!!
        assertEquals(emptySet<String>(), pollLeaderIds(empty))
        val tied = ChannelPollParser.parseFrame(pollFrame("POLL_UPDATE", "ACTIVE", votes = listOf(0, 1, 0, 1)), NOW)!!
        assertEquals(setOf("c2", "c4"), pollLeaderIds(tied))
    }

    @Test
    fun predictionWindowCountsFromTheServerTimeOfTheFrame() {
        val server = Instant.parse("2026-09-29T15:28:43Z").toEpochMilli()
        val phoneAhead = server + 5_000L
        val prediction = ChannelPredictionParser.parseFrame(predictionFrame("ACTIVE"), phoneAhead)

        assertEquals(ChannelPredictionStatus.Active, prediction?.status)
        assertEquals(listOf(0L, 0L, 10L), prediction?.outcomes?.map { it.points })
        assertEquals(1_800_000L, prediction?.windowMillis)
        val created = Instant.parse("2026-09-29T15:28:33Z").toEpochMilli()
        assertEquals(created + 1_800_000L + 5_000L, prediction?.endsAtMillis)
    }

    @Test
    fun closedPredictionsStayDeletedOnesAreHiddenAndAResolvedOneNamesItsWinner() {
        listOf("LOCKED", "RESOLVE_PENDING").forEach { status ->
            assertEquals(
                ChannelPredictionStatus.Locked,
                ChannelPredictionParser.parseFrame(predictionFrame(status), NOW)?.status,
            )
        }
        listOf("CANCEL_PENDING", "CANCELED").forEach { status ->
            assertEquals(
                ChannelPredictionStatus.Hidden,
                ChannelPredictionParser.parseFrame(predictionFrame(status), NOW)?.status,
            )
        }
        val resolved = ChannelPredictionParser.parseFrame(predictionFrame("RESOLVED", winner = "o3"), NOW)
        assertEquals(ChannelPredictionStatus.Resolved, resolved?.status)
        assertEquals("o3", resolved?.winningOutcomeId)
    }

    @Test
    fun aHiddenUpdateRemovesOnlyTheSamePollOrPrediction() {
        val poll = ChannelPollParser.parseFrame(pollFrame("POLL_UPDATE", "ACTIVE"), NOW)!!
        val archived = poll.copy(status = ChannelPollStatus.Hidden)
        assertNull(applyPollUpdate(poll, archived))
        assertEquals(poll, applyPollUpdate(poll, archived.copy(id = "older")))

        val prediction = ChannelPredictionParser.parseFrame(predictionFrame("ACTIVE"), NOW)!!
        val canceled = prediction.copy(status = ChannelPredictionStatus.Hidden)
        assertNull(applyPredictionUpdate(prediction, canceled))
        val resolved = canceled.copy(status = ChannelPredictionStatus.Resolved)
        assertEquals(resolved, applyPredictionUpdate(null, resolved))
    }

    @Test
    fun aClosedPredictionStaysInTheEvents() {
        val prediction = ChannelPredictionParser.parseFrame(predictionFrame("ACTIVE"), NOW)!!
        val locked = prediction.copy(status = ChannelPredictionStatus.Locked)
        assertEquals(locked, applyPredictionUpdate(prediction, locked))
    }

    @Test
    fun aClosedPredictionComesWithTheLoadWhenNoneIsOpen() {
        val events = parseChannelEventsGql(
            """
            {"data":{"user":{"viewablePoll":null,"channel":{"activePredictionEvents":[],
             "lockedPredictionEvents":[{"id":"e1","title":"Тест","status":"LOCKED",
              "createdAt":"2026-09-29T15:28:33Z","predictionWindowSeconds":60,"winningOutcome":null,
              "outcomes":[{"id":"o1","title":"Да","totalPoints":10,"totalUsers":1}]}]}}}}
            """.trimIndent(),
            NOW,
        )

        assertEquals(ChannelPredictionStatus.Locked, events?.prediction?.status)
    }

    @Test
    fun aClosedPredictionLeavesTheChatCardAtOnce() {
        val prediction = ChannelPredictionParser.parseFrame(predictionFrame("ACTIVE"), NOW)!!
        val locked = ChannelEvents(prediction = prediction.copy(status = ChannelPredictionStatus.Locked))
        assertNull(chatCardEvents(locked).prediction)
    }

    @Test
    fun anOpenPredictionAndAResultStayOnTheChatCard() {
        val open = ChannelEvents(prediction = ChannelPredictionParser.parseFrame(predictionFrame("ACTIVE"), NOW))
        assertEquals(open, chatCardEvents(open))
        val resolved = ChannelEvents(prediction = open.prediction?.copy(status = ChannelPredictionStatus.Resolved))
        assertEquals(resolved, chatCardEvents(resolved))
    }

    @Test
    fun gqlAnswerBringsTheRunningPollAndPrediction() {
        val votes = parseChannelEventsGql(
            """
            {"data":{"user":{"viewablePoll":{"id":"p1","title":"Да?","status":"ACTIVE","durationSeconds":600,
              "remainingDurationMilliseconds":502824,"choices":[{"id":"c1","title":"1","votes":{"total":2}}],
              "votes":{"total":2}},
             "channel":{"activePredictionEvents":[{"id":"e1","title":"Тест","status":"ACTIVE",
              "createdAt":"2026-09-29T15:28:33Z","predictionWindowSeconds":1800,"winningOutcome":null,
              "outcomes":[{"id":"o1","title":"Да","totalPoints":10,"totalUsers":1}]}]}}}}
            """.trimIndent(),
            NOW,
        )

        assertEquals(NOW + 502_824L, votes?.poll?.endsAtMillis)
        assertEquals(listOf(10L), votes?.prediction?.outcomes?.map { it.points })
        assertEquals(ChannelEvents(), parseChannelEventsGql("""{"data":{"user":{"viewablePoll":null}}}""", NOW))
        assertNull(parseChannelEventsGql("""{"errors":[{"message":"x"}]}""", NOW))
    }

    @Test
    fun aLoadThatFinishesAfterAPubSubChangeDoesNotBringBackTheOlderState() {
        val answer = CompletableDeferred<ChannelEvents?>()
        val controller = ChannelEventsController(CoroutineScope(Dispatchers.Unconfined), fetch = { answer.await() })
        val running = ChannelPredictionParser.parseFrame(predictionFrame("ACTIVE"), NOW)!!
        val poll = ChannelPollParser.parseFrame(pollFrame("POLL_UPDATE", "ACTIVE"), NOW)!!

        controller.load("117474239")
        controller.onPrediction(running.copy(status = ChannelPredictionStatus.Hidden))
        answer.complete(ChannelEvents(poll = poll, prediction = running))

        assertEquals(poll, controller.events.value.poll)
        assertNull(controller.events.value.prediction)
    }

    @Test
    fun aHiddenPollStaysHiddenUntilANewPollStarts() {
        val controller = ChannelEventsController(CoroutineScope(Dispatchers.Unconfined), fetch = { null })
        val poll = ChannelPollParser.parseFrame(pollFrame("POLL_UPDATE", "ACTIVE"), NOW)!!

        controller.onPoll(poll)
        controller.hide(poll.id)
        controller.onPoll(poll.copy(totalVotes = 5))
        assertNull(controller.events.value.poll)

        controller.onPoll(poll.copy(id = "next"))
        assertEquals("next", controller.events.value.poll?.id)
    }

    @Test
    fun aPredictionResultHidesOnceItsMinuteIsUpAndARepeatDoesNotRestartIt() {
        val waits = mutableListOf<CompletableDeferred<Unit>>()
        val controller = ChannelEventsController(
            scope = CoroutineScope(Dispatchers.Unconfined),
            fetch = { null },
            wait = { CompletableDeferred<Unit>().also(waits::add).await() },
        )
        val resolved = ChannelPredictionParser.parseFrame(predictionFrame("RESOLVED", winner = "o3"), NOW)!!

        controller.onPrediction(resolved)
        controller.onPrediction(resolved)
        assertEquals(1, waits.size)
        assertEquals(resolved, controller.events.value.prediction)

        waits.single().complete(Unit)
        assertNull(controller.events.value.prediction)
    }

    @Test
    fun aNewPredictionCancelsThePreviousResultTimer() {
        val waits = mutableListOf<CompletableDeferred<Unit>>()
        val controller = ChannelEventsController(
            scope = CoroutineScope(Dispatchers.Unconfined),
            fetch = { null },
            wait = { CompletableDeferred<Unit>().also(waits::add).await() },
        )
        val resolved = ChannelPredictionParser.parseFrame(predictionFrame("RESOLVED", winner = "o3"), NOW)!!
        val next = ChannelPredictionParser.parseFrame(predictionFrame("ACTIVE"), NOW)!!.copy(id = "next")

        controller.onPrediction(resolved)
        controller.onPrediction(next)
        waits.single().complete(Unit)

        assertEquals("next", controller.events.value.prediction?.id)
    }

    @Test
    fun onlyWhatPubSubBringsCountsAsLiveNotWhatTheLoadFound() {
        val answer = CompletableDeferred<ChannelEvents?>()
        val controller = ChannelEventsController(CoroutineScope(Dispatchers.Unconfined), fetch = { answer.await() })
        val poll = ChannelPollParser.parseFrame(pollFrame("POLL_UPDATE", "ACTIVE"), NOW)!!
        val prediction = ChannelPredictionParser.parseFrame(predictionFrame("ACTIVE"), NOW)!!

        controller.load("117474239")
        answer.complete(ChannelEvents(poll = poll))
        controller.onPrediction(prediction)

        assertEquals(setOf(prediction.id), controller.events.value.liveIds)
    }

    @Test
    fun anApproachingHypeTrainFromTheInitialLoadHidesWhenItsTimeRunsOut() {
        val timeout = CompletableDeferred<Unit>()
        val train = applyHypeTrainEvent(null, HypeTrainEvent.Approaching(1, NOW + 30_000L, emptyList()))
        val controller = ChannelEventsController(
            scope = CoroutineScope(Dispatchers.Unconfined),
            fetch = { ChannelEvents(hypeTrain = train) },
            wait = {
                assertEquals(30.seconds, it)
                timeout.await()
            },
            now = { NOW },
        )

        controller.load("117474239")
        assertEquals(train, controller.events.value.hypeTrain)

        timeout.complete(Unit)
        assertNull(controller.events.value.hypeTrain)
    }

    @Test
    fun anApproachingHypeTrainWithANewDeadlineReplacesItsTimer() {
        val waits = mutableListOf<CompletableDeferred<Unit>>()
        val controller = ChannelEventsController(
            scope = CoroutineScope(Dispatchers.Unconfined),
            fetch = { null },
            wait = { CompletableDeferred<Unit>().also(waits::add).await() },
            now = { NOW },
        )
        val approach = HypeTrainEvent.Approaching(1, NOW + 30_000L, emptyList())
        controller.onHypeTrain(approach)
        controller.onHypeTrain(approach.copy(endsAtMillis = NOW + 60_000L))

        waits.first().complete(Unit)
        assertEquals(NOW + 60_000L, controller.events.value.hypeTrain?.endsAtMillis)

        waits.last().complete(Unit)
        assertNull(controller.events.value.hypeTrain)
    }

    @Test
    fun anEndedHypeTrainHidesOnItsOwnTimerNotTheApproachOne() {
        val waits = mutableListOf<CompletableDeferred<Unit>>()
        val controller = ChannelEventsController(
            scope = CoroutineScope(Dispatchers.Unconfined),
            fetch = { null },
            wait = { CompletableDeferred<Unit>().also(waits::add).await() },
            now = { NOW },
        )
        val train =
            ChannelHypeTrain("t1", HypeTrainPhase.Active, 2, 900, 1800, NOW + 60_000L, null, emptyList(), emptyList())

        controller.onHypeTrain(HypeTrainEvent.Approaching(1, NOW + 30_000L, emptyList()))
        controller.onHypeTrain(HypeTrainEvent.Execution(train))
        assertEquals(train, controller.events.value.hypeTrain)
        waits.first().complete(Unit)
        assertEquals(train, controller.events.value.hypeTrain)

        controller.onHypeTrain(HypeTrainEvent.End("t1"))
        waits.last().complete(Unit)
        assertNull(controller.events.value.hypeTrain)
    }

    private fun pollFrame(type: String, status: String, votes: List<Int> = listOf(0, 0, 0, 0)): String {
        val choices = votes.mapIndexed { index, count ->
            """{"choice_id":"c${index + 1}","title":"${index + 1}","votes":{"total":$count}}"""
        }.joinToString(",")
        val message = """{"type":"$type","data":{"poll":{"poll_id":"5fc45bdd","title":"Тест","duration_seconds":600,
            "status":"$status","choices":[$choices],"votes":{"total":${votes.sum()}},
            "remaining_duration_milliseconds":222502}}}"""
        return frame("polls.117474239", message)
    }

    private fun predictionFrame(status: String, winner: String? = null): String {
        val winning = winner?.let { "\"$it\"" } ?: "null"
        val message = """{"type":"event-updated","data":{"timestamp":"2026-09-29T15:28:43Z","event":{
            "id":"a79cb891","created_at":"2026-09-29T15:28:33Z","prediction_window_seconds":1800,
            "status":"$status","title":"Тест","winning_outcome_id":$winning,"outcomes":[
            {"id":"o1","title":"Да","total_points":0,"total_users":0},
            {"id":"o2","title":"Нет","total_points":0,"total_users":0},
            {"id":"o3","title":"Другое","total_points":10,"total_users":1}]}}}"""
        return frame("predictions-channel-v1.117474239", message)
    }

    private fun frame(topic: String, message: String): String = JSONObject()
        .put("type", "MESSAGE")
        .put("data", JSONObject().put("topic", topic).put("message", message))
        .toString()

    @Test
    fun aLiveTrainTakesOnlyItsThemeFromTheLoadAndKeepsItAcrossUpdates() {
        val answer = CompletableDeferred<ChannelEvents?>()
        var calls = 0
        val controller = ChannelEventsController(CoroutineScope(Dispatchers.Unconfined), fetch = {
            calls++
            answer.await()
        })
        val train = ChannelHypeTrain("t1", HypeTrainPhase.Active, 1, 25, 100, NOW, null, emptyList(), emptyList())
        controller.load("123")
        controller.onHypeTrain(HypeTrainEvent.Execution(train))
        answer.complete(ChannelEvents(hypeTrain = train.copy(progress = 5, theme = HypeTrainTheme.Heist)))
        assertEquals(train.copy(theme = HypeTrainTheme.Heist), controller.events.value.hypeTrain)
        controller.onHypeTrain(HypeTrainEvent.Execution(train.copy(level = 2)))
        assertEquals(HypeTrainTheme.Heist, controller.events.value.hypeTrain?.theme)
        assertEquals(1, calls)
    }

    @Test
    fun aTrainStartingAfterChatOpensLooksUpItsOwnThemeOnce() {
        val train = ChannelHypeTrain("t1", HypeTrainPhase.Active, 1, 25, 100, NOW, null, emptyList(), emptyList())
        val answer = CompletableDeferred<ChannelEvents?>()
        var calls = 0
        val controller = ChannelEventsController(CoroutineScope(Dispatchers.Unconfined), fetch = {
            if (++calls == 1) ChannelEvents() else answer.await()
        })
        controller.load("123")
        controller.onHypeTrain(HypeTrainEvent.Execution(train))
        controller.onHypeTrain(HypeTrainEvent.Execution(train.copy(level = 2)))
        answer.complete(ChannelEvents(hypeTrain = train.copy(theme = HypeTrainTheme.SharedHeist)))
        assertEquals(2, calls)
        assertEquals(2, controller.events.value.hypeTrain?.level)
        assertEquals(HypeTrainTheme.SharedHeist, controller.events.value.hypeTrain?.theme)
    }

    @Test
    fun gqlIgnoresAnExpiredOrInactiveHypeTrainExecutionWithoutEndedAt() {
        val expired = parseChannelEventsGql(
            """
            {"data":{"user":{"id":"1","viewablePoll":null,"channel":{"hypeTrain":{"execution":{
              "id":"t1","updatedAt":"2026-09-29T18:02:09Z","expiresAt":"2026-09-29T18:07:09Z","endedAt":null,
              "progress":{"goal":5000,"progression":4000,"total":4000,"remainingSeconds":0,
                "level":{"value":1,"goal":5000,"rewards":[]}},"conductors":[]},"approaching":null}}}}}
            """.trimIndent(),
            NOW,
        )
        val inactive = parseChannelEventsGql(
            """
            {"data":{"user":{"id":"1","viewablePoll":null,"channel":{"hypeTrain":{"execution":{
              "id":"t1","isActive":false,"updatedAt":"2026-09-29T18:02:09Z","expiresAt":"2026-09-29T18:07:09Z",
              "endedAt":null,"progress":{"goal":5000,"progression":4000,"total":4000,"remainingSeconds":45,
                "level":{"value":1,"goal":5000,"rewards":[]}},"conductors":[]},"approaching":null}}}}}
            """.trimIndent(),
            NOW,
        )

        assertNull(expired?.hypeTrain)
        assertNull(inactive?.hypeTrain)
    }

    @Test
    fun anActiveHypeTrainWithoutAnEndFrameRechecksGqlAfterGraceAndEndsThenHides() {
        val waits = mutableListOf<Pair<Duration, CompletableDeferred<Unit>>>()
        var currentNow = NOW
        var fetchCalls = 0
        val controller = ChannelEventsController(
            scope = CoroutineScope(Dispatchers.Unconfined),
            fetch = {
                fetchCalls++
                ChannelEvents()
            },
            wait = { duration -> CompletableDeferred<Unit>().also { waits += duration to it }.await() },
            now = { currentNow },
        )
        val train =
            ChannelHypeTrain("t1", HypeTrainPhase.Active, 2, 900, 1800, NOW + 60_000L, null, emptyList(), emptyList())

        controller.load("117474239")
        assertEquals(1, fetchCalls)
        controller.onHypeTrain(HypeTrainEvent.Execution(train))
        assertEquals(2, fetchCalls)
        assertEquals(75.seconds, waits.single().first)

        currentNow = NOW + 75_000L
        waits.single().second.complete(Unit)
        assertEquals(3, fetchCalls)
        assertEquals(HypeTrainPhase.Ended, controller.events.value.hypeTrain?.phase)
        assertEquals(1.minutes, waits.last().first)

        waits.last().second.complete(Unit)
        assertNull(controller.events.value.hypeTrain)
    }

    @Test
    fun anOverdueActiveHypeTrainAlreadyPastItsEndedMinuteHidesAtOnceEvenOffline() {
        val waits = mutableListOf<CompletableDeferred<Unit>>()
        var currentNow = NOW
        val controller = ChannelEventsController(
            scope = CoroutineScope(Dispatchers.Unconfined),
            fetch = { null },
            wait = { CompletableDeferred<Unit>().also(waits::add).await() },
            now = { currentNow },
        )
        val train =
            ChannelHypeTrain("t1", HypeTrainPhase.Active, 2, 900, 1800, NOW + 30_000L, null, emptyList(), emptyList())

        controller.onHypeTrain(HypeTrainEvent.Execution(train))
        currentNow = NOW + 120_000L
        waits.single().complete(Unit)

        assertNull(controller.events.value.hypeTrain)
    }

    @Test
    fun anOverdueActiveHypeTrainExtendedInGqlContinuesRunning() {
        val waits = mutableListOf<Pair<Duration, CompletableDeferred<Unit>>>()
        var currentNow = NOW
        val extended = ChannelHypeTrain(
            "t1",
            HypeTrainPhase.Active,
            3,
            400,
            2400,
            NOW + 255_000L,
            null,
            emptyList(),
            emptyList(),
            theme = HypeTrainTheme.Heist,
        )
        var gqlEvents = ChannelEvents()
        val controller = ChannelEventsController(
            scope = CoroutineScope(Dispatchers.Unconfined),
            fetch = { gqlEvents },
            wait = { duration -> CompletableDeferred<Unit>().also { waits += duration to it }.await() },
            now = { currentNow },
        )
        val train =
            ChannelHypeTrain("t1", HypeTrainPhase.Active, 2, 900, 1800, NOW + 60_000L, null, emptyList(), emptyList())

        controller.load("117474239")
        controller.onHypeTrain(HypeTrainEvent.Execution(train))
        gqlEvents = ChannelEvents(hypeTrain = extended)
        currentNow = NOW + 75_000L
        waits.single().second.complete(Unit)

        assertEquals(extended, controller.events.value.hypeTrain)
        assertEquals(195.seconds, waits.last().first)
    }

    @Test
    fun anotherChannelLeavingASharedTrainReloadsFromGql() {
        val gqlEvents = ChannelEvents()
        val controller = ChannelEventsController(
            scope = CoroutineScope(Dispatchers.Unconfined),
            fetch = { gqlEvents },
            wait = { CompletableDeferred<Unit>().await() },
            now = { NOW },
        )
        val train = ChannelHypeTrain(
            "t1",
            HypeTrainPhase.Active,
            2,
            900,
            1800,
            NOW + 120_000L,
            null,
            emptyList(),
            emptyList(),
            theme = HypeTrainTheme.SharedHeist,
        )

        controller.load("viewer-channel")
        controller.onHypeTrain(HypeTrainEvent.Execution(train))
        controller.onHypeTrain(HypeTrainEvent.ChannelLeft("t1", "initiator-channel"))

        assertNull(controller.events.value.hypeTrain)
    }

    @Test
    fun reloadingOnReconnectClearsAStaleActiveTrainButKeepsAnEndedTrainOnItsTimer() {
        val waits = mutableListOf<CompletableDeferred<Unit>>()
        val controller = ChannelEventsController(
            scope = CoroutineScope(Dispatchers.Unconfined),
            fetch = { ChannelEvents() },
            wait = { CompletableDeferred<Unit>().also(waits::add).await() },
            now = { NOW },
        )
        val train =
            ChannelHypeTrain("t1", HypeTrainPhase.Active, 2, 900, 1800, NOW + 60_000L, null, emptyList(), emptyList())

        controller.load("117474239")
        controller.onHypeTrain(HypeTrainEvent.Execution(train))
        controller.load("117474239", keepEnded = true)
        assertNull(controller.events.value.hypeTrain)

        controller.onHypeTrain(HypeTrainEvent.Execution(train))
        controller.onHypeTrain(HypeTrainEvent.End("t1"))
        val endedTimer = waits.last()
        controller.load("117474239", keepEnded = true)
        assertEquals(HypeTrainPhase.Ended, controller.events.value.hypeTrain?.phase)

        endedTimer.complete(Unit)
        assertNull(controller.events.value.hypeTrain)
    }

    private companion object {
        const val NOW = 1_000_000L
    }
}
