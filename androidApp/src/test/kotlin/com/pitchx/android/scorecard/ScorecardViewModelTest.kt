package com.pitchx.android.scorecard

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.repository.EventStoreImpl
import com.pitchx.shared.data.repository.MatchScoringRepositoryImpl
import com.pitchx.shared.domain.engine.BatterStatus
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.util.IdGenerator
import com.pitchx.shared.domain.util.TimeProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ScorecardViewModelTest {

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

    @Before
    fun setUp() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PitchXDatabase.Schema.create(driver)
        database = PitchXDatabase(driver)
        eventStore = EventStoreImpl(database, testIdGenerator, testTimeProvider, testDispatchers)
        matchRepository = MatchScoringRepositoryImpl(database, testDispatchers, testTimeProvider)
    }

    @Test
    fun loadScorecard_replaysInningsAndResolvesPlayerNamesAndTabs() = runTest {
        val teamA = TeamRoster.fromPlayers("tA", "India", listOf(Player("p1", "Rohit"), Player("p2", "Virat"), Player("p3", "Surya")))
        val teamB = TeamRoster.fromPlayers("tB", "Australia", listOf(Player("b1", "Cummins"), Player("b2", "Head")))
        val rules = MatchRules(maxOvers = 5, ballsPerOver = 6, playersPerSide = 2, allOutWickets = 1)

        matchRepository.saveMatchState(MatchState("m_sc", rules, teamA, teamB, TossResult("tA", true)))

        eventStore.appendEvent("m_sc", 1, MatchEventDraft.InningsStarted(1, "tA", "tB", "p1", "p2"))
        eventStore.appendEvent("m_sc", 1, MatchEventDraft.BowlerSelected("b1"))
        eventStore.appendEvent("m_sc", 1, MatchEventDraft.Delivery(DeliveryOutcome.Runs(4), 4))
        eventStore.appendEvent(
            "m_sc", 1,
            MatchEventDraft.Delivery(DeliveryOutcome.Wicket(WicketType.BOWLED), 0, DismissalDetails("p1", WicketType.BOWLED, null, PitchEnd.STRIKER_END))
        )

        eventStore.appendEvent("m_sc", 2, MatchEventDraft.InningsStarted(2, "tB", "tA", "b1", "b2"))
        eventStore.appendEvent("m_sc", 2, MatchEventDraft.BowlerSelected("p3"))
        eventStore.appendEvent("m_sc", 2, MatchEventDraft.Delivery(DeliveryOutcome.Runs(6), 6))

        val vm = ScorecardViewModel(matchRepository, eventStore, this)
        vm.loadScorecard("m_sc")
        testScheduler.advanceUntilIdle()

        val rawState = vm.uiState.value
        assertTrue("Expected Content but was $rawState", rawState is ScorecardUiState.Content)
        val state = rawState as ScorecardUiState.Content
        assertEquals(2, state.scorecard.innings.size)
        val inn1 = state.scorecard.innings[0]
        assertEquals("b Cummins", inn1.batters.first { it.playerId == "p1" }.statusLabel)
        assertEquals(BatterStatus.NOT_OUT, inn1.batters.first { it.playerId == "p2" }.status)
        assertEquals(listOf("Surya"), inn1.didNotBatNames)

        vm.selectInningsTab(1)
        assertEquals(1, (vm.uiState.value as ScorecardUiState.Content).selectedInningsIndex)
        assertFalse((vm.uiState.value as ScorecardUiState.Content).isChartsSelected)

        // Verify analytics projection (FoW, Partnerships, Manhattan, Worm, MVP) and Charts tab selection
        val inn1An = state.analytics.inningsAnalytics[0]
        assertEquals(1, inn1An.fallOfWickets.size)
        assertEquals("Rohit", inn1An.fallOfWickets[0].dismissedBatterName)
        assertEquals(1, inn1An.partnerships.size)
        assertEquals(4, inn1An.partnerships[0].totalRuns)
        assertEquals(1, inn1An.manhattan.size)
        assertEquals(1, inn1An.worm.size)
        assertNotNull(state.analytics.mvp)

        vm.selectInningsTab(2) // Charts tab (index == scorecard.innings.size)
        assertTrue((vm.uiState.value as ScorecardUiState.Content).isChartsSelected)
    }
}
