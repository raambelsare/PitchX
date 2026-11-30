package com.pitchx.android.tournament

import com.pitchx.android.players.PlayerProfileUiState
import com.pitchx.android.players.PlayerProfileViewModel
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.model.tournament.Tournament
import com.pitchx.shared.domain.model.tournament.TournamentFixture
import com.pitchx.shared.domain.model.tournament.TournamentFormat
import com.pitchx.shared.domain.repository.PlayerRepository
import com.pitchx.shared.domain.repository.TournamentRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TournamentViewModelsTest {

    private class FakeTournamentRepository : TournamentRepository {
        val tournaments = MutableStateFlow<List<Tournament>>(emptyList())
        val fixtures = MutableStateFlow<List<TournamentFixture>>(emptyList())
        var completedMatches: List<MatchState> = emptyList()

        override fun observeTournaments(): Flow<List<Tournament>> = tournaments.asStateFlow()
        override suspend fun getTournament(id: String): ScoringResult<Tournament> =
            tournaments.value.firstOrNull { it.id == id }?.let { ScoringResult.Success(it) }
                ?: ScoringResult.Failure(ScoringError.MatchNotFound(id))

        override suspend fun createTournament(
            name: String,
            format: TournamentFormat,
            preset: MatchPreset,
            teams: List<String>
        ): ScoringResult<Tournament> {
            val t = Tournament("t1", name, format, preset, teams, 1000L)
            tournaments.value = listOf(t)
            fixtures.value = listOf(TournamentFixture("f1", "t1", 1, teams[0], teams[1]))
            return ScoringResult.Success(t)
        }

        override suspend fun deleteTournament(id: String): ScoringResult<Unit> {
            tournaments.value = tournaments.value.filterNot { it.id == id }
            return ScoringResult.Success(Unit)
        }

        override fun observeFixtures(tournamentId: String): Flow<List<TournamentFixture>> = fixtures.asStateFlow()
        override suspend fun linkFixtureToMatch(fixtureId: String, tournamentId: String, matchId: String): ScoringResult<Unit> =
            ScoringResult.Success(Unit)

        override suspend fun getTournamentMatches(tournamentId: String): ScoringResult<List<MatchState>> =
            ScoringResult.Success(completedMatches)

        override suspend fun getCompletedMatchStates(): ScoringResult<List<MatchState>> =
            ScoringResult.Success(completedMatches)
    }

    private class FakePlayerRepository : PlayerRepository {
        override suspend fun getAllPlayers(): ScoringResult<List<Player>> =
            ScoringResult.Success(listOf(Player("p1", "Virat")))

        override suspend fun findByNameIgnoreCase(name: String): ScoringResult<Player?> =
            ScoringResult.Success(null)

        override suspend fun resolveOrCreatePlayers(names: List<String>): ScoringResult<List<Player>> =
            ScoringResult.Success(names.map { Player(it, it) })
    }

    @Test
    fun createTournamentAndLoadDetail() = runTest(UnconfinedTestDispatcher()) {
        val repo = FakeTournamentRepository()
        val createVm = CreateTournamentViewModel(repo, backgroundScope)
        createVm.updateName("Summer Cup")
        createVm.selectFormat(TournamentFormat.ROUND_ROBIN)
        createVm.submit()

        val detailVm = TournamentDetailViewModel(repo, backgroundScope)
        detailVm.loadTournament("t1")
        val state = detailVm.uiState.value
        assertTrue(state is TournamentDetailUiState.Content)
        val content = state as TournamentDetailUiState.Content
        assertEquals("Summer Cup", content.tournament.name)
        assertEquals(1, content.fixtures.size)
        assertEquals(4, content.pointsTable.size)
    }

    @Test
    fun playerProfileLoadsAndFiltersByPreset() = runTest(UnconfinedTestDispatcher()) {
        val repo = FakeTournamentRepository()
        val playerRepo = FakePlayerRepository()
        val vm = PlayerProfileViewModel(playerRepo, repo, backgroundScope)
        vm.loadPlayer("p1")

        val state = vm.uiState.value as PlayerProfileUiState.Content
        assertEquals("Virat", state.stats.playerName)
        vm.selectPreset(MatchPreset.BOX)
        assertEquals(MatchPreset.BOX, (vm.uiState.value as PlayerProfileUiState.Content).stats.filterPreset)
    }
}
