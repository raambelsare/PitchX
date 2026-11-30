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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class CrossBoundaryUndoPersistenceTest {

    private lateinit var database: PitchXDatabase
    private lateinit var eventStore: EventStoreImpl
    private lateinit var matchRepository: MatchScoringRepositoryImpl

    private var idCounter = 0
    private var timeCounter = 1000L

    private val testIdGenerator = object : IdGenerator {
        override fun generate(): String = "id_${++idCounter}"
    }
    private val testTimeProvider = object : TimeProvider {
        override fun nowEpochMs(): Long = ++timeCounter
    }
    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val io: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val default: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val unconfined: CoroutineDispatcher get() = Dispatchers.Unconfined
    }

    private val shortRules = MatchRules(maxOvers = 1, ballsPerOver = 6, playersPerSide = 2, allOutWickets = 1)
    private val teamA = TeamRoster.fromPlayers("tA", "India", listOf(Player("p1", "Rohit"), Player("p2", "Virat")))
    private val teamB = TeamRoster.fromPlayers("tB", "Australia", listOf(Player("b1", "Head"), Player("b2", "Warner")))

    @Before
    fun setUp() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PitchXDatabase.Schema.create(driver)
        database = PitchXDatabase(driver)
        eventStore = EventStoreImpl(database, testIdGenerator, testTimeProvider, testDispatchers)
        matchRepository = MatchScoringRepositoryImpl(database, testDispatchers, testTimeProvider)
    }

    @Test
    fun undoMatchWinningBall_clearsMatchResultAndRevertsSummaryToInProgress() = runTest {
        val match = MatchState("m_win_undo", shortRules, teamA, teamB, TossResult("tA", true))
        matchRepository.saveMatchState(match)

        // Innings 1: 1 over, 4 runs
        eventStore.appendEvent("m_win_undo", 1, MatchEventDraft.InningsStarted(1, "tA", "tB", "p1", "p2"))
        eventStore.appendEvent("m_win_undo", 1, MatchEventDraft.BowlerSelected("b1"))
        eventStore.appendEvent("m_win_undo", 1, MatchEventDraft.Delivery(DeliveryOutcome.Runs(4), 4))
        repeat(5) {
            eventStore.appendEvent("m_win_undo", 1, MatchEventDraft.Delivery(DeliveryOutcome.Dot(), 0))
        }

        // Innings 2: Chase 5 -> hit a 6 on ball 1 to win!
        eventStore.appendEvent("m_win_undo", 2, MatchEventDraft.InningsStarted(2, "tB", "tA", "b1", "b2"))
        eventStore.appendEvent("m_win_undo", 2, MatchEventDraft.BowlerSelected("p1"))
        val winningBall = (eventStore.appendEvent("m_win_undo", 2, MatchEventDraft.Delivery(DeliveryOutcome.Runs(6), 6)) as ScoringResult.Success).value

        var summary = matchRepository.observeMatchSummaries().first().first()
        assertEquals(MatchStatus.COMPLETED, summary.status)
        assertNotNull(summary.matchResult)

        // Undo match-winning ball
        eventStore.voidEvents("m_win_undo", 2, listOf(winningBall.id))

        summary = matchRepository.observeMatchSummaries().first().first()
        assertEquals(MatchStatus.IN_PROGRESS, summary.status)
        assertNull(summary.matchResult)
        assertEquals(0, summary.currentRuns)
    }

    @Test
    fun undoSecondInningsStart_deletesSecondInningsRecordAndKeepsFirstInnings() = runTest {
        val match = MatchState("m_inn_undo", shortRules, teamA, teamB, TossResult("tA", true))
        matchRepository.saveMatchState(match)

        eventStore.appendEvent("m_inn_undo", 1, MatchEventDraft.InningsStarted(1, "tA", "tB", "p1", "p2"))
        eventStore.appendEvent("m_inn_undo", 1, MatchEventDraft.BowlerSelected("b1"))
        repeat(6) { eventStore.appendEvent("m_inn_undo", 1, MatchEventDraft.Delivery(DeliveryOutcome.Runs(1), 1)) }

        val inn2Start = (eventStore.appendEvent("m_inn_undo", 2, MatchEventDraft.InningsStarted(2, "tB", "tA", "b1", "b2")) as ScoringResult.Success).value
        assertEquals(2, (matchRepository.getMatchState("m_inn_undo") as ScoringResult.Success).value.inningsList.size)

        val toVoid = ScoringEngine.computeEventsToVoidForUndo(listOf(inn2Start))
        assertEquals(listOf(inn2Start.id), toVoid)
        eventStore.voidEvents("m_inn_undo", 2, toVoid)

        val loaded = (matchRepository.getMatchState("m_inn_undo") as ScoringResult.Success).value
        assertEquals(1, loaded.inningsList.size)
        assertEquals(1, loaded.inningsList.first().inningsNumber)
        assertEquals(MatchStatus.IN_PROGRESS, loaded.status)
    }
}
