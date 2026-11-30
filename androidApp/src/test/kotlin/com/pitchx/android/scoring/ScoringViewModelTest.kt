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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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

    private val testRules = MatchRules(
        maxOvers = 20,
        ballsPerOver = 6,
        playersPerSide = 11,
        allOutWickets = 10,
        maxOversPerBowler = 4,
        fourBoundaryRuns = 4,
        sixBoundaryRuns = 6
    )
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

    private fun createViewModel(
        scope: kotlinx.coroutines.CoroutineScope,
        rules: MatchRules = testRules,
        inningsList: List<InningsState> = emptyList()
    ): ScoringViewModel {
        val matchState = MatchState(
            matchId = "match_t20_1",
            rules = rules,
            teamA = testTeamA,
            teamB = testTeamB,
            tossResult = testToss,
            inningsList = inningsList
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
        assertEquals("player_ind_2", state.striker?.playerId)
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

        vm.processIntent(ScoringIntent.RecordRuns(6))
        testScheduler.advanceUntilIdle()

        var state = vm.uiState.value
        assertEquals(6, state.totalRuns)
        assertEquals("0.1", state.oversFormatted)
        assertTrue(state.canUndo)

        vm.processIntent(ScoringIntent.UndoLastAction)
        testScheduler.advanceUntilIdle()

        state = vm.uiState.value
        assertEquals(0, state.totalRuns)
        assertEquals("0.0", state.oversFormatted)
        assertEquals(0, state.currentOverBalls.size)
    }

    @Test
    fun overCompletionLeadsToBowlerDialogWithPreviousBowlerDisabled() = runTest {
        val vm = createViewModel(this)
        vm.processIntent(ScoringIntent.LoadMatch("match_t20_1"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitOpeners("player_ind_1", "player_ind_2"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitBowlerSelection("player_aus_1"))
        testScheduler.advanceUntilIdle()

        // Bowl 6 dots to complete over 1
        repeat(6) {
            vm.processIntent(ScoringIntent.RecordRuns(0))
            testScheduler.advanceUntilIdle()
        }

        val state = vm.uiState.value
        assertEquals("1.0", state.oversFormatted)
        assertTrue(state.pendingDialog is ScoringDialogState.SelectBowler)
        val bowlerDialog = state.pendingDialog as ScoringDialogState.SelectBowler
        val prevBowlerOption = bowlerDialog.availableBowlers.first { it.playerId == "player_aus_1" }
        assertFalse("Previous bowler must be disabled for next over", prevBowlerOption.isEnabled)
        assertEquals("Cannot bowl consecutive overs", prevBowlerOption.subtitle)

        val otherBowlerOption = bowlerDialog.availableBowlers.first { it.playerId == "player_aus_2" }
        assertTrue(otherBowlerOption.isEnabled)
    }

    @Test
    fun completedChaseShowsCorrectResultTextWithTeamNamesAndBallsRemaining() = runTest {
        // Target: 10 runs in 5 overs (30 balls)
        val shortRules = MatchRules(maxOvers = 5, ballsPerOver = 6, playersPerSide = 11, allOutWickets = 10)
        val inn1State = InningsState(
            inningsNumber = 1,
            battingTeamId = testTeamA.teamId,
            bowlingTeamId = testTeamB.teamId,
            currentStrikerId = "player_ind_1",
            currentNonStrikerId = "player_ind_2",
            overState = OverState(overNumber = 5, rules = shortRules),
            currentRuns = 9,
            isInningsComplete = true,
            completionReason = InningsEndReason.MAX_OVERS_REACHED
        )
        val vm = createViewModel(this, rules = shortRules, inningsList = listOf(inn1State))
        vm.processIntent(ScoringIntent.LoadMatch("match_t20_1"))
        testScheduler.advanceUntilIdle()

        // Start 2nd innings (Australia chases 10)
        vm.processIntent(ScoringIntent.StartSecondInnings)
        testScheduler.advanceUntilIdle()

        vm.processIntent(ScoringIntent.SubmitOpeners("player_aus_1", "player_aus_2"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitBowlerSelection("player_ind_1"))
        testScheduler.advanceUntilIdle()

        // Ball 1: six (score = 6)
        vm.processIntent(ScoringIntent.RecordRuns(6))
        testScheduler.advanceUntilIdle()

        // Ball 2: four (score = 10, chase completed! balls bowled = 2, balls remaining = 30 - 2 = 28)
        vm.processIntent(ScoringIntent.RecordRuns(4))
        testScheduler.advanceUntilIdle()

        val state = vm.uiState.value
        val summary = state.completionSummary
        assertNotNull(summary)
        assertEquals("MATCH FINISHED", summary?.title)
        assertEquals("Australia won by 10 wickets (28 balls remaining)", summary?.resultDescription)
    }

    @Test
    fun secondInningsFlowTransitionsCorrectly() = runTest {
        // Innings 1 completes on max overs (1 over match)
        val oneOverRules = MatchRules(maxOvers = 1, ballsPerOver = 6, playersPerSide = 11, allOutWickets = 10)
        val vm = createViewModel(this, rules = oneOverRules)
        vm.processIntent(ScoringIntent.LoadMatch("match_t20_1"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitOpeners("player_ind_1", "player_ind_2"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitBowlerSelection("player_aus_1"))
        testScheduler.advanceUntilIdle()

        repeat(6) {
            vm.processIntent(ScoringIntent.RecordRuns(1))
            testScheduler.advanceUntilIdle()
        }

        var state = vm.uiState.value
        assertEquals(6, state.totalRuns)
        assertEquals("1.0", state.oversFormatted)
        assertEquals("1st Innings Complete", state.completionSummary?.resultDescription)

        // Trigger start 2nd innings
        vm.processIntent(ScoringIntent.StartSecondInnings)
        testScheduler.advanceUntilIdle()

        state = vm.uiState.value
        assertEquals(2, state.inningsNumber)
        assertEquals("Australia", state.battingTeamName)
        assertEquals("India", state.bowlingTeamName)
        assertTrue(state.pendingDialog is ScoringDialogState.SelectOpeners)
    }

    @Test
    fun undoFromInsideSelectBowlerAndSelectNewBatterDialogs() = runTest {
        val vm = createViewModel(this)
        vm.processIntent(ScoringIntent.LoadMatch("match_t20_1"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitOpeners("player_ind_1", "player_ind_2"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitBowlerSelection("player_aus_1"))
        testScheduler.advanceUntilIdle()

        // 1. Wicket leads to SelectNewBatter dialog
        vm.processIntent(
            ScoringIntent.SubmitDismissal(
                type = WicketType.BOWLED,
                dismissedBatterId = "player_ind_1",
                dismissedAtEnd = PitchEnd.STRIKER_END,
                runsRan = 0
            )
        )
        testScheduler.advanceUntilIdle()

        var state = vm.uiState.value
        assertTrue(state.pendingDialog is ScoringDialogState.SelectNewBatter)

        // Undo directly from inside SelectNewBatter dialog
        vm.processIntent(ScoringIntent.UndoLastAction)
        testScheduler.advanceUntilIdle()

        state = vm.uiState.value
        assertEquals(0, state.wicketsFallen)
        assertTrue(state.pendingDialog is ScoringDialogState.None)
        assertTrue(state.isKeypadEnabled)

        // 2. Bowl 6 balls to reach SelectBowler dialog
        repeat(6) {
            vm.processIntent(ScoringIntent.RecordRuns(1))
            testScheduler.advanceUntilIdle()
        }

        state = vm.uiState.value
        assertTrue(state.pendingDialog is ScoringDialogState.SelectBowler)

        // Undo directly from inside SelectBowler dialog
        vm.processIntent(ScoringIntent.UndoLastAction)
        testScheduler.advanceUntilIdle()

        state = vm.uiState.value
        assertEquals("0.5", state.oversFormatted)
        assertEquals(5, state.totalRuns)
        assertTrue(state.pendingDialog is ScoringDialogState.None)
        assertTrue(state.isKeypadEnabled)
    }

    @Test
    fun twoRapidTapsProduceTwoSequentialEventsViaMutex() = runTest {
        val vm = createViewModel(this)
        vm.processIntent(ScoringIntent.LoadMatch("match_t20_1"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitOpeners("player_ind_1", "player_ind_2"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitBowlerSelection("player_aus_1"))
        testScheduler.advanceUntilIdle()

        // Dispatch 2 concurrent rapid taps simultaneously
        val deferred1 = async { vm.processIntent(ScoringIntent.RecordRuns(2)) }
        val deferred2 = async { vm.processIntent(ScoringIntent.RecordRuns(1)) }
        awaitAll(deferred1, deferred2)
        testScheduler.advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(3, state.totalRuns)
        assertEquals("0.2", state.oversFormatted)
        assertEquals(2, state.currentOverBalls.size)

        val activeEvents = (eventStore.getActiveEvents("match_t20_1", 1) as ScoringResult.Success).value
        // InningsStarted (1) + BowlerSelected (2) + Delivery 1 (3) + Delivery 2 (4)
        assertEquals(4, activeEvents.size)
        assertEquals(listOf(1L, 2L, 3L, 4L), activeEvents.map { it.sequenceNumber })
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

    @Test
    fun undoAcrossInningsBoundaryRevertsToEndOfFirstInnings() = runTest {
        val oneOverRules = MatchRules(maxOvers = 1, ballsPerOver = 6, playersPerSide = 11, allOutWickets = 10)
        val vm = createViewModel(this, rules = oneOverRules)
        vm.processIntent(ScoringIntent.LoadMatch("match_t20_1"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitOpeners("player_ind_1", "player_ind_2"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitBowlerSelection("player_aus_1"))
        testScheduler.advanceUntilIdle()

        repeat(6) {
            vm.processIntent(ScoringIntent.RecordRuns(1))
            testScheduler.advanceUntilIdle()
        }

        // Start 2nd innings and submit openers (0 deliveries bowled)
        vm.processIntent(ScoringIntent.StartSecondInnings)
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitOpeners("player_aus_1", "player_aus_2"))
        testScheduler.advanceUntilIdle()

        assertEquals(2, vm.uiState.value.inningsNumber)
        assertTrue(vm.uiState.value.canUndo)

        // Undo across innings boundary -> reverts to end of 1st innings
        vm.processIntent(ScoringIntent.UndoLastAction)
        testScheduler.advanceUntilIdle()

        val reverted = vm.uiState.value
        assertEquals(1, reverted.inningsNumber)
        assertEquals(6, reverted.totalRuns)
        assertEquals("1.0", reverted.oversFormatted)
        assertEquals("1st Innings Complete", reverted.completionSummary?.resultDescription)
    }

    @Test
    fun undoMatchWinningBallClearsResultAndRestoresKeypad() = runTest {
        val shortRules = MatchRules(maxOvers = 5, ballsPerOver = 6, playersPerSide = 11, allOutWickets = 10)
        val inn1State = InningsState(
            inningsNumber = 1,
            battingTeamId = testTeamA.teamId,
            bowlingTeamId = testTeamB.teamId,
            currentStrikerId = "player_ind_1",
            currentNonStrikerId = "player_ind_2",
            overState = OverState(overNumber = 5, rules = shortRules),
            currentRuns = 5,
            isInningsComplete = true,
            completionReason = InningsEndReason.MAX_OVERS_REACHED
        )
        val vm = createViewModel(this, rules = shortRules, inningsList = listOf(inn1State))
        vm.processIntent(ScoringIntent.LoadMatch("match_t20_1"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.StartSecondInnings)
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitOpeners("player_aus_1", "player_aus_2"))
        testScheduler.advanceUntilIdle()
        vm.processIntent(ScoringIntent.SubmitBowlerSelection("player_ind_1"))
        testScheduler.advanceUntilIdle()

        // Hit a 6 to win the match!
        vm.processIntent(ScoringIntent.RecordRuns(6))
        testScheduler.advanceUntilIdle()

        var state = vm.uiState.value
        assertNotNull(state.completionSummary)
        assertEquals("MATCH FINISHED", state.completionSummary?.title)
        assertFalse(state.isKeypadEnabled)
        assertTrue(state.canUndo)

        // Undo match-winning ball
        vm.processIntent(ScoringIntent.UndoLastAction)
        testScheduler.advanceUntilIdle()

        state = vm.uiState.value
        assertNull(state.completionSummary)
        assertEquals(0, state.totalRuns)
        assertTrue(state.isKeypadEnabled)
    }
}
