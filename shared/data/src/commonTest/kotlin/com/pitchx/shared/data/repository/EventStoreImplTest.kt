package com.pitchx.shared.data.repository

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.domain.engine.ScoringEngine
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.util.IdGenerator
import com.pitchx.shared.domain.util.TimeProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class EventStoreImplTest {

    private lateinit var database: PitchXDatabase
    private lateinit var eventStore: EventStoreImpl
    private lateinit var matchRepository: MatchScoringRepositoryImpl

    private var idCounter = 0
    private var timeCounter = 1000L

    private val testIdGenerator = object : IdGenerator {
        override fun generate(): String = "evt_${++idCounter}"
    }

    private val testTimeProvider = object : TimeProvider {
        override fun nowEpochMs(): Long {
            timeCounter += 10L
            return timeCounter
        }
    }

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val io: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val default: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val unconfined: CoroutineDispatcher get() = Dispatchers.Unconfined
    }

    private val testRules = MatchRules.STANDARD_LEATHER_BALL
    private val testTeamA = TeamRoster(
        teamId = "team_a",
        teamName = "Team Alpha",
        squad = (1..11).map { "player_$it" },
        battingOrder = (1..11).map { "player_$it" }
    )
    private val testTeamB = TeamRoster(
        teamId = "team_b",
        teamName = "Team Beta",
        squad = (12..22).map { "player_$it" },
        battingOrder = (12..22).map { "player_$it" }
    )
    private val testToss = TossResult(wonByTeamId = "team_a", electedToBat = true)

    @BeforeTest
    fun setUp() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PitchXDatabase.Schema.create(driver)
        database = PitchXDatabase(driver)

        eventStore = EventStoreImpl(database, testIdGenerator, testTimeProvider, testDispatchers)
        matchRepository = MatchScoringRepositoryImpl(database, testDispatchers)

        // Seed match record
        runTest {
            val matchState = MatchState(
                matchId = "match_100",
                rules = testRules,
                teamA = testTeamA,
                teamB = testTeamB,
                tossResult = testToss
            )
            matchRepository.saveMatchState(matchState)
        }
    }

    @Test
    fun singleTransactionAppendAssignsMonotonicSequenceNumberAndId() = runTest {
        val draft1 = MatchEventDraft.InningsStarted(
            inningsNumber = 1,
            battingTeamId = "team_a",
            bowlingTeamId = "team_b",
            strikerId = "player_1",
            nonStrikerId = "player_2"
        )
        val res1 = eventStore.appendEvent("match_100", 1, draft1)
        assertTrue(res1 is ScoringResult.Success)
        val evt1 = res1.value
        assertEquals("evt_1", evt1.id)
        assertEquals(1L, evt1.sequenceNumber)
        assertEquals(1010L, evt1.timestampEpochMs)
        assertTrue(evt1 is MatchEvent.InningsStarted)

        val draft2 = MatchEventDraft.BowlerSelected("player_12")
        val res2 = eventStore.appendEvent("match_100", 1, draft2)
        assertTrue(res2 is ScoringResult.Success)
        val evt2 = res2.value
        assertEquals("evt_2", evt2.id)
        assertEquals(2L, evt2.sequenceNumber)
        assertEquals(1020L, evt2.timestampEpochMs)
        assertTrue(evt2 is MatchEvent.BowlerSelected)

        val draft3 = MatchEventDraft.Delivery(DeliveryOutcome.Runs(1), runsRan = 1)
        val res3 = eventStore.appendEvent("match_100", 1, draft3)
        assertTrue(res3 is ScoringResult.Success)
        val evt3 = res3.value
        assertEquals("evt_3", evt3.id)
        assertEquals(3L, evt3.sequenceNumber)
        assertEquals(1030L, evt3.timestampEpochMs)
        assertTrue(evt3 is MatchEvent.Delivery)

        // Verify active events list
        val activeRes = eventStore.getActiveEvents("match_100", 1)
        assertTrue(activeRes is ScoringResult.Success)
        val activeList = activeRes.value
        assertEquals(3, activeList.size)
        assertEquals(listOf(1L, 2L, 3L), activeList.map { it.sequenceNumber })
    }

    @Test
    fun undoVoidingAndReplayRoundTripReconstructsCleanState() = runTest {
        // 1. Start Innings
        eventStore.appendEvent("match_100", 1, MatchEventDraft.InningsStarted(
            inningsNumber = 1,
            battingTeamId = "team_a",
            bowlingTeamId = "team_b",
            strikerId = "player_1",
            nonStrikerId = "player_2"
        ))
        // 2. Select Bowler
        eventStore.appendEvent("match_100", 1, MatchEventDraft.BowlerSelected("player_12"))
        // 3. Ball 1: Four runs
        val ball1 = eventStore.appendEvent("match_100", 1, MatchEventDraft.Delivery(DeliveryOutcome.Runs(4), runsRan = 0))
        assertTrue(ball1 is ScoringResult.Success)
        // 4. Ball 2 (erroneous delivery to undo): Six runs
        val ball2 = eventStore.appendEvent("match_100", 1, MatchEventDraft.Delivery(DeliveryOutcome.Runs(6), runsRan = 0))
        assertTrue(ball2 is ScoringResult.Success)

        // Fetch active events and derive state before undo
        val eventsBeforeUndo = (eventStore.getActiveEvents("match_100", 1) as ScoringResult.Success).value
        val stateBeforeUndo = (ScoringEngine.deriveInningsState(eventsBeforeUndo, testRules, testTeamA) as ScoringResult.Success).value
        assertEquals(10, stateBeforeUndo.currentRuns)
        assertEquals(2, stateBeforeUndo.overState.legalBallCount)

        // Compute events to void for undo
        val toVoid = ScoringEngine.computeEventsToVoidForUndo(eventsBeforeUndo)
        assertEquals(listOf(ball2.value.id), toVoid)

        // Void the delivery
        val voidRes = eventStore.voidEvents("match_100", 1, toVoid)
        assertTrue(voidRes is ScoringResult.Success)
        val voidedList = voidRes.value
        assertEquals(1, voidedList.size)
        assertEquals(ball2.value.id, voidedList.first().targetEventId)

        // Replay active events (which filters is_voided = 0 in SQL)
        val activeAfterUndo = (eventStore.getActiveEvents("match_100", 1) as ScoringResult.Success).value
        assertEquals(3, activeAfterUndo.size)
        assertEquals(listOf(1L, 2L, 3L), activeAfterUndo.map { it.sequenceNumber })

        val stateAfterUndo = (ScoringEngine.deriveInningsState(activeAfterUndo, testRules, testTeamA) as ScoringResult.Success).value
        assertEquals(4, stateAfterUndo.currentRuns)
        assertEquals(1, stateAfterUndo.overState.legalBallCount)

        // Replay all events (including EventVoided records) through deriveInningsState
        // and ensure EventVoided cleanly skips the voided delivery!
        val allEventsAfterUndo = (eventStore.getAllEvents("match_100", 1) as ScoringResult.Success).value
        assertEquals(5, allEventsAfterUndo.size) // 1, 2, 3, 4(voided), 5(EventVoided)
        val stateFromAll = (ScoringEngine.deriveInningsState(allEventsAfterUndo, testRules, testTeamA) as ScoringResult.Success).value
        assertEquals(4, stateFromAll.currentRuns)
        assertEquals(1, stateFromAll.overState.legalBallCount)
        assertEquals(stateAfterUndo.currentRuns, stateFromAll.currentRuns)
        assertEquals(stateAfterUndo.overState.legalBallCount, stateFromAll.overState.legalBallCount)
    }

    @Test
    fun corruptedPayloadReturnsReplayCorruptionFailure() = runTest {
        // Append valid event
        eventStore.appendEvent("match_100", 1, MatchEventDraft.InningsStarted(
            inningsNumber = 1,
            battingTeamId = "team_a",
            bowlingTeamId = "team_b",
            strikerId = "player_1",
            nonStrikerId = "player_2"
        ))

        // Directly insert corrupt payload into database
        database.pitchXDatabaseQueries.insertEvent(
            id = "evt_corrupted",
            match_id = "match_100",
            innings_number = 1L,
            sequence_number = 2L,
            timestamp_epoch_ms = 1050L,
            event_type = "CorruptedType",
            event_payload_json = "INVALID_JSON_CORRUPTED_STREAM",
            is_voided = 0L,
            voided_by_event_id = null
        )

        val activeRes = eventStore.getActiveEvents("match_100", 1)
        assertTrue(activeRes is ScoringResult.Failure)
        val err = activeRes.error
        assertTrue(err is ScoringError.ReplayCorruption)
        assertEquals(2L, (err as ScoringError.ReplayCorruption).sequenceNumber)
    }

    @Test
    fun matchScoringRepositoryPersistsAndReconstructsMatchStateCleanly() = runTest {
        val customRules = MatchRules(
            maxOvers = 10,
            ballsPerOver = 6,
            playersPerSide = 11,
            allOutWickets = 10,
            fourBoundaryRuns = 4,
            sixBoundaryRuns = 6
        )
        val originalMatch = MatchState(
            matchId = "match_200",
            rules = customRules,
            teamA = testTeamA,
            teamB = testTeamB,
            tossResult = testToss,
            matchResult = MatchResult.WinByRuns(winningTeamId = "team_a", runMargin = 25)
        )

        val saveRes = matchRepository.saveMatchState(originalMatch)
        assertTrue(saveRes is ScoringResult.Success)

        val getRes = matchRepository.getMatchState("match_200")
        assertTrue(getRes is ScoringResult.Success)
        val loaded = getRes.value

        assertEquals("match_200", loaded.matchId)
        assertEquals(10, loaded.rules.maxOvers)
        assertEquals("team_a", loaded.teamA.teamId)
        assertEquals(testTeamA.squad, loaded.teamA.squad)
        assertEquals(testTeamA.battingOrder, loaded.teamA.battingOrder)
        assertEquals("team_b", loaded.teamB.teamId)
        assertEquals(testTeamB.squad, loaded.teamB.squad)
        assertEquals(testTeamB.battingOrder, loaded.teamB.battingOrder)
        assertEquals("team_a", loaded.tossResult.wonByTeamId)
        assertTrue(loaded.tossResult.electedToBat)
        assertEquals(MatchResult.WinByRuns(winningTeamId = "team_a", runMargin = 25), loaded.matchResult)
    }
}
