package com.pitchx.shared.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.local.Tournament_fixture_record
import com.pitchx.shared.data.local.Tournament_record
import com.pitchx.shared.data.local.serialization.scoringJson
import com.pitchx.shared.domain.engine.FixtureGenerator
import com.pitchx.shared.domain.engine.ScoringEngine
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.model.tournament.Tournament
import com.pitchx.shared.domain.model.tournament.TournamentFixture
import com.pitchx.shared.domain.model.tournament.TournamentFormat
import com.pitchx.shared.domain.repository.EventStore
import com.pitchx.shared.domain.repository.MatchScoringRepository
import com.pitchx.shared.domain.repository.TournamentRepository
import com.pitchx.shared.domain.util.IdGenerator
import com.pitchx.shared.domain.util.TimeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

class TournamentRepositoryImpl(
    private val database: PitchXDatabase,
    private val matchScoringRepository: MatchScoringRepository,
    private val eventStore: EventStore,
    private val idGenerator: IdGenerator,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatcherProvider
) : TournamentRepository {

    private val queries get() = database.pitchXDatabaseQueries

    override fun observeTournaments(): Flow<List<Tournament>> =
        queries.selectAllTournaments()
            .asFlow()
            .mapToList(dispatchers.io)
            .map { rows -> rows.map { it.toDomain() } }

    override suspend fun getTournament(id: String): ScoringResult<Tournament> = withContext(dispatchers.io) {
        val row = queries.selectTournamentById(id).executeAsOneOrNull()
            ?: return@withContext ScoringResult.Failure(ScoringError.MatchNotFound(id))
        ScoringResult.Success(row.toDomain())
    }

    override suspend fun createTournament(
        name: String,
        format: TournamentFormat,
        preset: MatchPreset,
        teams: List<String>
    ): ScoringResult<Tournament> = withContext(dispatchers.io) {
        try {
            val cleanTeams = teams.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            val tournament = Tournament(
                id = idGenerator.generate(),
                name = name.trim(),
                format = format,
                preset = preset,
                teams = cleanTeams,
                createdAt = timeProvider.nowEpochMs()
            )
            val fixtures = FixtureGenerator.generate(tournament.id, format, cleanTeams, idGenerator)
            val teamsJson = scoringJson.encodeToString(cleanTeams)
            database.transaction {
                queries.insertTournament(
                    id = tournament.id,
                    name = tournament.name,
                    format = tournament.format.name,
                    preset = tournament.preset.name,
                    teams_json = teamsJson,
                    created_at = tournament.createdAt
                )
                fixtures.forEach { f ->
                    queries.insertTournamentFixture(f.id, f.tournamentId, f.roundNumber.toLong(), f.teamAName, f.teamBName, null)
                }
            }
            ScoringResult.Success(tournament)
        } catch (e: Throwable) {
            ScoringResult.Failure(ScoringError.StorageError(e.message ?: "Failed to create tournament", e))
        }
    }

    override suspend fun deleteTournament(id: String): ScoringResult<Unit> = withContext(dispatchers.io) {
        runCatching {
            queries.deleteTournamentById(id)
            ScoringResult.Success(Unit)
        }.getOrElse { ScoringResult.Failure(ScoringError.StorageError(it.message ?: "Failed to delete tournament", it)) }
    }

    override fun observeFixtures(tournamentId: String): Flow<List<TournamentFixture>> =
        queries.selectFixturesForTournament(tournamentId)
            .asFlow()
            .mapToList(dispatchers.io)
            .map { rows -> rows.map { it.toDomain() } }

    override suspend fun linkFixtureToMatch(fixtureId: String, tournamentId: String, matchId: String): ScoringResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                database.transaction {
                    queries.linkFixtureToMatch(matchId, fixtureId)
                    queries.updateMatchTournamentId(tournamentId, matchId)
                }
                ScoringResult.Success(Unit)
            }.getOrElse { ScoringResult.Failure(ScoringError.StorageError(it.message ?: "Failed to link fixture", it)) }
        }

    override suspend fun getTournamentMatches(tournamentId: String): ScoringResult<List<MatchState>> =
        withContext(dispatchers.io) {
            val ids = queries.selectMatchIdsForTournament(tournamentId).executeAsList()
            ScoringResult.Success(ids.mapNotNull { loadFullMatch(it) })
        }

    override suspend fun getCompletedMatchStates(): ScoringResult<List<MatchState>> =
        withContext(dispatchers.io) {
            val ids = queries.selectCompletedMatchIds().executeAsList()
            ScoringResult.Success(ids.mapNotNull { loadFullMatch(it) })
        }

    private suspend fun loadFullMatch(matchId: String): MatchState? {
        val baseRes = matchScoringRepository.getMatchState(matchId)
        if (baseRes !is ScoringResult.Success) return null
        val match = baseRes.value
        val replayed = mutableListOf<InningsState>()
        for (innNum in 1..4) {
            val eventsRes = eventStore.getActiveEvents(matchId, innNum)
            if (eventsRes !is ScoringResult.Success || eventsRes.value.isEmpty()) break
            val batTeam = resolveBattingTeam(match, innNum)
            val prev = when (innNum) {
                2 -> replayed.firstOrNull { it.inningsNumber == 1 }
                4 -> replayed.firstOrNull { it.inningsNumber == 3 }
                else -> null
            }
            val derived = ScoringEngine.deriveInningsState(eventsRes.value, match.rules, batTeam, prev)
            if (derived is ScoringResult.Success) replayed.add(derived.value)
        }
        return match.copy(inningsList = replayed)
    }

    private fun resolveBattingTeam(match: MatchState, inningsNumber: Int): TeamRoster {
        val inn1Bat = if (match.tossResult.electedToBat) match.teamA else match.teamB
        val inn2Bat = if (match.tossResult.electedToBat) match.teamB else match.teamA
        return if (inningsNumber == 1 || inningsNumber == 4) inn1Bat else inn2Bat
    }

    private fun Tournament_record.toDomain(): Tournament = Tournament(
        id = id,
        name = name,
        format = runCatching { TournamentFormat.valueOf(format) }.getOrDefault(TournamentFormat.ROUND_ROBIN),
        preset = runCatching { MatchPreset.valueOf(preset) }.getOrDefault(MatchPreset.LEATHER),
        teams = runCatching { scoringJson.decodeFromString<List<String>>(teams_json) }.getOrDefault(emptyList()),
        createdAt = created_at
    )

    private fun Tournament_fixture_record.toDomain(): TournamentFixture = TournamentFixture(
        id = id,
        tournamentId = tournament_id,
        roundNumber = round_number.toInt(),
        teamAName = team_a_name,
        teamBName = team_b_name,
        matchId = match_id
    )
}
