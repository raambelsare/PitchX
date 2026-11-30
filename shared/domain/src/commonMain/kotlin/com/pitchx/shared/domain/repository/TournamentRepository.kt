package com.pitchx.shared.domain.repository

import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.MatchState
import com.pitchx.shared.domain.model.scoring.ScoringResult
import com.pitchx.shared.domain.model.tournament.Tournament
import com.pitchx.shared.domain.model.tournament.TournamentFixture
import com.pitchx.shared.domain.model.tournament.TournamentFormat
import kotlinx.coroutines.flow.Flow

interface TournamentRepository {
    fun observeTournaments(): Flow<List<Tournament>>
    suspend fun getTournament(id: String): ScoringResult<Tournament>
    suspend fun createTournament(
        name: String,
        format: TournamentFormat,
        preset: MatchPreset,
        teams: List<String>
    ): ScoringResult<Tournament>
    suspend fun deleteTournament(id: String): ScoringResult<Unit>
    fun observeFixtures(tournamentId: String): Flow<List<TournamentFixture>>
    suspend fun linkFixtureToMatch(fixtureId: String, tournamentId: String, matchId: String): ScoringResult<Unit>
    suspend fun getTournamentMatches(tournamentId: String): ScoringResult<List<MatchState>>
    suspend fun getCompletedMatchStates(): ScoringResult<List<MatchState>>
}
