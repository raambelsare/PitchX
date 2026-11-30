package com.pitchx.shared.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.local.serialization.*
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.repository.MatchScoringRepository
import com.pitchx.shared.domain.util.TimeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class MatchScoringRepositoryImpl(
    private val database: PitchXDatabase,
    private val dispatchers: DispatcherProvider,
    private val timeProvider: TimeProvider? = null
) : MatchScoringRepository {

    private val queries = database.pitchXDatabaseQueries

    override suspend fun saveMatchState(matchState: MatchState): ScoringResult<Unit> = withContext(dispatchers.io) {
        try {
            database.transaction {
                val existing = queries.selectMatchById(matchState.matchId).executeAsOneOrNull()
                val createdAt = existing?.created_at ?: (timeProvider?.nowEpochMs() ?: 0L)
                val rulesJsonStr = scoringJson.encodeToString(MatchRulesDto.serializer(), MatchRulesDto.fromDomain(matchState.rules))
                val teamAJsonStr = scoringJson.encodeToString(TeamRosterDto.serializer(), TeamRosterDto.fromDomain(matchState.teamA))
                val teamBJsonStr = scoringJson.encodeToString(TeamRosterDto.serializer(), TeamRosterDto.fromDomain(matchState.teamB))
                val matchResultJsonStr = matchState.matchResult?.let {
                    scoringJson.encodeToString(MatchResultDto.serializer(), MatchResultDto.fromDomain(it))
                }

                queries.insertFullMatch(
                    id = matchState.matchId,
                    title = "${matchState.teamA.teamName} vs ${matchState.teamB.teamName}",
                    match_format = "${matchState.rules.maxOvers}ov",
                    overs = matchState.rules.maxOvers.toLong(),
                    created_at = createdAt,
                    synced = existing?.synced ?: 0L,
                    rules_json = rulesJsonStr,
                    team_a_json = teamAJsonStr,
                    team_b_json = teamBJsonStr,
                    toss_winner_team_id = matchState.tossResult.wonByTeamId,
                    toss_elected_to_bat = if (matchState.tossResult.electedToBat) 1L else 0L,
                    match_status = matchState.status.name,
                    match_result_json = matchResultJsonStr
                )

                for (innings in matchState.inningsList) {
                    queries.insertOrReplaceInnings(
                        id = "${matchState.matchId}_inn_${innings.inningsNumber}",
                        match_id = matchState.matchId,
                        innings_number = innings.inningsNumber.toLong(),
                        batting_team_id = innings.battingTeamId,
                        bowling_team_id = innings.bowlingTeamId,
                        target_runs = innings.targetRuns?.toLong(),
                        current_runs = innings.currentRuns.toLong(),
                        wickets_fallen = innings.wicketsFallen.toLong(),
                        overs_bowled_legal = innings.totalLegalDeliveries.toLong(),
                        is_complete = if (innings.isInningsComplete) 1L else 0L,
                        completion_reason = innings.completionReason?.name
                    )
                }
            }
            ScoringResult.Success(Unit)
        } catch (e: Throwable) {
            ScoringResult.Failure(ScoringError.StorageError(e.message ?: "Failed to save match state", e))
        }
    }

    override suspend fun getMatchState(matchId: String): ScoringResult<MatchState> = withContext(dispatchers.io) {
        try {
            val matchRecord = queries.selectMatchById(matchId).executeAsOneOrNull()
                ?: return@withContext ScoringResult.Failure(ScoringError.MatchNotFound(matchId))

            val rules = scoringJson.decodeFromString(MatchRulesDto.serializer(), matchRecord.rules_json).toDomain()
            val teamA = scoringJson.decodeFromString(TeamRosterDto.serializer(), matchRecord.team_a_json).toDomain()
            val teamB = scoringJson.decodeFromString(TeamRosterDto.serializer(), matchRecord.team_b_json).toDomain()
            val toss = TossResult(
                wonByTeamId = matchRecord.toss_winner_team_id ?: teamA.teamId,
                electedToBat = matchRecord.toss_elected_to_bat != 0L
            )
            val matchResult = matchRecord.match_result_json?.let {
                scoringJson.decodeFromString(MatchResultDto.serializer(), it).toDomain()
            }

            val inningsRecords = queries.selectInningsForMatch(matchId).executeAsList()
            val inningsList = inningsRecords.map { rec ->
                InningsState(
                    inningsNumber = rec.innings_number.toInt(),
                    battingTeamId = rec.batting_team_id,
                    bowlingTeamId = rec.bowling_team_id,
                    targetRuns = rec.target_runs?.toInt(),
                    currentRuns = rec.current_runs.toInt(),
                    wicketsFallen = rec.wickets_fallen.toInt(),
                    currentStrikerId = "",
                    currentNonStrikerId = "",
                    overState = OverState(
                        overNumber = (rec.overs_bowled_legal.toInt() / rules.ballsPerOver) + 1,
                        rules = rules
                    ),
                    isInningsComplete = rec.is_complete != 0L,
                    completionReason = rec.completion_reason?.let { InningsEndReason.valueOf(it) }
                )
            }

            ScoringResult.Success(
                MatchState(
                    matchId = matchRecord.id,
                    rules = rules,
                    teamA = teamA,
                    teamB = teamB,
                    tossResult = toss,
                    inningsList = inningsList,
                    matchResult = matchResult
                )
            )
        } catch (e: Throwable) {
            ScoringResult.Failure(ScoringError.StorageError(e.message ?: "Failed to get match state", e))
        }
    }

    override suspend fun updateMatchResult(
        matchId: String,
        matchResult: MatchResult
    ): ScoringResult<Unit> = withContext(dispatchers.io) {
        try {
            val matchRecord = queries.selectMatchById(matchId).executeAsOneOrNull()
                ?: return@withContext ScoringResult.Failure(ScoringError.MatchNotFound(matchId))

            val matchResultJsonStr = scoringJson.encodeToString(MatchResultDto.serializer(), MatchResultDto.fromDomain(matchResult))

            queries.updateMatchScoringState(
                rules_json = matchRecord.rules_json,
                team_a_json = matchRecord.team_a_json,
                team_b_json = matchRecord.team_b_json,
                toss_winner_team_id = matchRecord.toss_winner_team_id,
                toss_elected_to_bat = matchRecord.toss_elected_to_bat,
                match_status = MatchStatus.COMPLETED.name,
                match_result_json = matchResultJsonStr,
                id = matchId
            )
            ScoringResult.Success(Unit)
        } catch (e: Throwable) {
            ScoringResult.Failure(ScoringError.StorageError(e.message ?: "Failed to update match result", e))
        }
    }

    override fun observeMatchSummaries(): Flow<List<MatchSummary>> {
        return queries.selectAllMatches()
            .asFlow()
            .mapToList(dispatchers.io)
            .map { records ->
                records.mapNotNull { rec ->
                    runCatching {
                        val rules = scoringJson.decodeFromString(MatchRulesDto.serializer(), rec.rules_json).toDomain()
                        val teamA = scoringJson.decodeFromString(TeamRosterDto.serializer(), rec.team_a_json).toDomain()
                        val teamB = scoringJson.decodeFromString(TeamRosterDto.serializer(), rec.team_b_json).toDomain()
                        val matchResult = rec.match_result_json?.let {
                            scoringJson.decodeFromString(MatchResultDto.serializer(), it).toDomain()
                        }
                        val inningsRecords = queries.selectInningsForMatch(rec.id).executeAsList()
                        val latestInnings = inningsRecords.lastOrNull()

                        val status = when {
                            matchResult != null -> MatchStatus.COMPLETED
                            inningsRecords.isEmpty() -> MatchStatus.NOT_STARTED
                            else -> MatchStatus.IN_PROGRESS
                        }

                        val battingTeamName = latestInnings?.let { inn ->
                            if (inn.batting_team_id == teamA.teamId) teamA.teamName else teamB.teamName
                        }
                        val oversStr = latestInnings?.let { inn ->
                            val legal = inn.overs_bowled_legal.toInt()
                            "${legal / rules.ballsPerOver}.${legal % rules.ballsPerOver}"
                        }

                        MatchSummary(
                            matchId = rec.id,
                            title = rec.title,
                            teamAName = teamA.teamName,
                            teamBName = teamB.teamName,
                            maxOvers = rules.maxOvers,
                            ballsPerOver = rules.ballsPerOver,
                            createdAtEpochMs = rec.created_at,
                            status = status,
                            currentInningsNumber = latestInnings?.innings_number?.toInt(),
                            battingTeamName = battingTeamName,
                            currentRuns = latestInnings?.current_runs?.toInt(),
                            wicketsFallen = latestInnings?.wickets_fallen?.toInt(),
                            oversFormatted = oversStr,
                            targetRuns = latestInnings?.target_runs?.toInt(),
                            matchResult = matchResult
                        )
                    }.getOrNull()
                }
            }
    }

    override suspend fun deleteMatch(matchId: String): ScoringResult<Unit> = withContext(dispatchers.io) {
        try {
            database.transaction {
                queries.deleteEventsForMatch(matchId)
                queries.deleteInningsForMatch(matchId)
                queries.deleteMatchById(matchId)
            }
            ScoringResult.Success(Unit)
        } catch (e: Throwable) {
            ScoringResult.Failure(ScoringError.StorageError(e.message ?: "Failed to delete match", e))
        }
    }
}
