package com.pitchx.android.scoring

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.repository.EventStoreImpl
import com.pitchx.shared.data.repository.MatchScoringRepositoryImpl
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.util.IdGenerator
import com.pitchx.shared.domain.util.TimeProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ScoringViewModelTest {

    private lateinit var database: PitchXDatabase
    private lateinit var eventStore: EventStoreImpl
    private lateinit var matchRepository: MatchScoringRepositoryImpl
    private lateinit var viewModel: ScoringViewModel

    private var idCounter = 0
    private var timeCounter = 1000L

    private val testIdGenerator = object : IdGenerator {
        override fun generate(): String = "id_${++idCounter}"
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
        teamId = "team_ind",
        teamName = "India",
        squad = (1..11).map { "player_ind_$it" },
        battingOrder = (1..11).map { "player_ind_$it" }
    )
    private val testTeamB = TeamRoster(
        teamId = "team_aus",
        teamName = "Australia",
        squad = (1..11).map { "player_aus_$it" },
        battingOrder = (1..11).map { "player_aus_$it" }
    )
    private val testToss = TossResult(wonByTeamId = "team_ind", electedToBat = true)

    @Before
    fun setUp() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PitchXDatabase.Schema.create(driver)
        database = PitchXDatabase(driver)

        eventStore = EventStoreImpl(database, testIdGenerator, testTimeProvider, testDispatchers)
        matchRepository = MatchScoringRepositoryImpl(database, testDispatchers)
    }

    private fun createViewModel(scope: kotlinx.coroutines.CoroutineScope): ScoringViewModel {
        val matchState = MatchState(
            matchId = "match_t20_1",
            rules = testRules,
            teamA = testTeamA,
            teamB = testTeamB,
            tossResult = testToss
        )
        kotlinx.coroutines.runBlocking {
            matchRepository.saveMatchState(matchState)
        }
        return ScoringViewModel(matchRepository, eventStore, scope)
    }

    @Test
    fun loadMatchWithoutEventsPromptsSelectOpeners() = runTest {
        val vm = createViewModel(this)
        vm.processIntent(ScoringIntent.LoadMatch("match_t20_1"))
        testScheduler.advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse("State was still loading, error: ${state.errorMessage}", state.isLoading)
        assertEquals("India", state.battingTeamName)
        assertEquals("Australia", state.bowlingTeamName)
        assertTrue(state.pendingDialog is ScoringDialogState.SelectOpeners)
        assertFalse(state.isKeypadEnabled)
    }

    @Test
    fun submitOpenersPromptsSelectBowler() = runTest {
        val vm = createViewModel(this)
        vm.processIntent(ScoringIntent.LoadMatch("match_t20_1"))
        testScheduler.advanceUntilIdle()

        vm.processIntent(ScoringIntent.SubmitOpeners("player_ind_1", "player_ind_2"))
        testScheduler.advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.pendingDialog is ScoringDialogState.SelectBowler)
        assertFalse(state.isKeypadEnabled)
    }

    @Test
    fun keypadBallRecordingUpdatesScoreAndStrike() = runTest {
        val vm = createViewModel(this)
        vm.processIntent(ScoringIntent.LoadMatch("match_t20_1"))
        testScheduler.advanceUntilIdle()

        vm.processIntent(ScoringIntent.SubmitOpeners("player_ind_1", "player_ind_2"))
        testScheduler.advanceUntilIdle()

        vm.processIntent(ScoringIntent.SubmitBowlerSelection("player_aus_1"))
        testScheduler.advanceUntilIdle()

        var state = vm.uiState.value
        assertTrue(state.pendingDialog is ScoringDialogState.None)
        assertTrue(state.isKeypadEnabled)
        assertEquals("player_ind_1", state.striker?.playerId)
        assertEquals("player_ind_2", state.nonStriker?.playerId)

        // Ball 1: 1 run (rotates strike)
        vm.processIntent(ScoringIntent.RecordRuns(1))
        testScheduler.advanceUntilIdle()

        state = vm.uiState.value
        assertEquals(1, state.totalRuns)
        assertEquals("0.1", state.oversFormatted)
        assertEquals("player_ind_2", state.striker?.playerId) // Striker swapped
        assertEquals("player_ind_1", state.nonStriker?.playerId)
        assertEquals(1, state.currentOverBalls.size)
        assertEquals("1", state.currentOverBalls.first().displayLabel)

        // Ball 2: 4 runs (boundary, strike remains)
        vm.processIntent(ScoringIntent.RecordRuns(4))
        testScheduler.advanceUntilIdle()

        state = vm.uiState.value
        assertEquals(5, state.totalRuns)
        assertEquals("0.2", state.oversFormatted)
        assertEquals("player_ind_2", state.striker?.playerId)
    }

    @Test
    fun undoLastActionRestoresScoreAndStrike() = runTest {
        val vm = createViewModel(this)
        vm.processIntent(ScoringIntent.LoadMatch("match_t20_1"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitOpeners("player_ind_1", "player_ind_2"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitBowlerSelection("player_aus_1"))
        testScheduler.advanceUntilIdle()

        // Score a six
        vm.processIntent(ScoringIntent.RecordRuns(6))
        testScheduler.advanceUntilIdle()

        var state = vm.uiState.value
        assertEquals(6, state.totalRuns)
        assertEquals("0.1", state.oversFormatted)
        assertTrue(state.canUndo)

        // Undo
        vm.processIntent(ScoringIntent.UndoLastAction)
        testScheduler.advanceUntilIdle()

        state = vm.uiState.value
        assertEquals(0, state.totalRuns)
        assertEquals("0.0", state.oversFormatted)
        assertEquals(0, state.currentOverBalls.size)
    }

    @Test
    fun wicketPromptsSelectNewBatterWithCorrectVacantSlotLabel() = runTest {
        val vm = createViewModel(this)
        vm.processIntent(ScoringIntent.LoadMatch("match_t20_1"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitOpeners("player_ind_1", "player_ind_2"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitBowlerSelection("player_aus_1"))
        testScheduler.advanceUntilIdle()

        // Ball 1: Wicket (Bowled)
        vm.processIntent(
            ScoringIntent.SubmitDismissal(
                type = WicketType.BOWLED,
                dismissedBatterId = "player_ind_1",
                dismissedAtEnd = PitchEnd.STRIKER_END,
                runsRan = 0
            )
        )
        testScheduler.advanceUntilIdle()

        val state = vm.uiState.value
        assertNull("Unexpected error: ${state.errorMessage}", state.errorMessage)
        assertEquals(1, state.wicketsFallen)
        assertTrue(state.pendingDialog is ScoringDialogState.SelectNewBatter)
        val nbDialog = state.pendingDialog as ScoringDialogState.SelectNewBatter
        assertEquals("Striker End", nbDialog.targetEndLabel)
        assertTrue(nbDialog.canUndoLastBall)
    }
}
