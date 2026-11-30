package com.pitchx.android

import androidx.lifecycle.SavedStateHandle
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.pitchx.android.matches.MatchListUiState
import com.pitchx.android.matches.MatchListViewModel
import com.pitchx.android.setup.MatchSetupIntent
import com.pitchx.android.setup.MatchSetupViewModel
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.repository.EventStoreImpl
import com.pitchx.shared.data.repository.MatchScoringRepositoryImpl
import com.pitchx.shared.data.repository.PlayerRepositoryImpl
import com.pitchx.shared.domain.engine.TossWinnerSide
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

class MatchListAndSetupViewModelTest {

    private lateinit var database: PitchXDatabase
    private lateinit var matchRepository: MatchScoringRepositoryImpl
    private lateinit var playerRepository: PlayerRepositoryImpl
    private lateinit var eventStore: EventStoreImpl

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
        matchRepository = MatchScoringRepositoryImpl(database, testDispatchers, testTimeProvider)
        playerRepository = PlayerRepositoryImpl(database, testIdGenerator, testTimeProvider, testDispatchers)
        eventStore = EventStoreImpl(database, testIdGenerator, testTimeProvider, testDispatchers)
    }

    @Test
    fun matchListViewModel_transitionsEmptyToContentAndSupportsDeleteConfirmation() = runTest {
        val vm = MatchListViewModel(matchRepository, backgroundScope)
        val emptyState = vm.uiState.first { it !is MatchListUiState.Loading }
        assertTrue(emptyState is MatchListUiState.Empty)

        val teamA = TeamRoster.fromPlayers("team_a", "India", listOf(Player("p1", "Rohit"), Player("p2", "Virat")))
        val teamB = TeamRoster.fromPlayers("team_b", "Australia", listOf(Player("p3", "Head"), Player("p4", "Cummins")))
        matchRepository.saveMatchState(
            MatchState("m1", MatchPreset.LEATHER.defaultRules, teamA, teamB, TossResult("team_a", true))
        )

        val content = vm.uiState.first { it is MatchListUiState.Content } as MatchListUiState.Content
        assertEquals(1, content.matches.size)
        assertEquals(MatchStatus.NOT_STARTED, content.matches[0].status)

        vm.requestDeleteMatch("m1", "India vs Australia")
        assertNotNull((vm.uiState.value as MatchListUiState.Content).pendingDelete)

        vm.confirmDeleteMatch()
        val afterDelete = vm.uiState.first { it is MatchListUiState.Empty }
        assertTrue(afterDelete is MatchListUiState.Empty)
    }

    @Test
    fun matchSetupViewModel_survivesSavedStateHandleRecreationAndCreatesMatchWithDeduplicatedPlayers() = runTest {
        val savedState = SavedStateHandle()
        val vm1 = MatchSetupViewModel(savedState, matchRepository, playerRepository, testIdGenerator, backgroundScope)

        vm1.onIntent(MatchSetupIntent.SelectPreset(MatchPreset.BOX))
        vm1.onIntent(MatchSetupIntent.UpdateTeamAName("Strikers"))
        vm1.onIntent(MatchSetupIntent.UpdateTeamBName("Titans"))
        vm1.onIntent(MatchSetupIntent.UpdatePlayerName(true, 0, "Alice"))
        vm1.onIntent(MatchSetupIntent.UpdatePlayerName(true, 1, "Bob"))
        vm1.onIntent(MatchSetupIntent.UpdatePlayerName(false, 0, "Charlie"))
        vm1.onIntent(MatchSetupIntent.UpdatePlayerName(false, 1, "Dave"))
        vm1.onIntent(MatchSetupIntent.SelectTossWinner(TossWinnerSide.TEAM_B))

        // Simulate process death / rotation by creating a new ViewModel with the same SavedStateHandle
        val vm2 = MatchSetupViewModel(savedState, matchRepository, playerRepository, testIdGenerator, backgroundScope)
        val restored = vm2.uiState.value.draft
        assertEquals(MatchPreset.BOX, restored.preset)
        assertEquals("5", restored.maxOvers)
        assertEquals("5", restored.ballsPerOver)
        assertEquals("Strikers", restored.teamAName)
        assertEquals(listOf("Alice", "Bob"), restored.teamAPlayers)

        // Submit match and verify creation
        vm2.onIntent(MatchSetupIntent.SubmitMatch)
        val createdId = vm2.createdMatchId.first()
        val savedMatch = (matchRepository.getMatchState(createdId) as ScoringResult.Success).value
        assertEquals("Strikers", savedMatch.teamA.teamName)
        assertEquals("Titans", savedMatch.teamB.teamName)
        assertEquals(5, savedMatch.rules.ballsPerOver)
        assertEquals(MatchStatus.NOT_STARTED, savedMatch.status)
    }

    @Test
    fun matchSetupViewModel_showsInlineValidationErrorsOnInvalidInput() = runTest {
        val vm = MatchSetupViewModel(SavedStateHandle(), matchRepository, playerRepository, testIdGenerator, backgroundScope)
        vm.onIntent(MatchSetupIntent.SubmitMatch)
        val errors = vm.uiState.value.errors
        assertFalse(errors.isValid)
        assertEquals("Team A name is required", errors.teamANameError)
        assertEquals("Team B name is required", errors.teamBNameError)
        assertNotNull(errors.teamASquadError)
        assertNotNull(errors.teamBSquadError)
    }
}
