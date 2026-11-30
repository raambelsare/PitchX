package com.pitchx.shared.data.repository

import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.local.serialization.*
import com.pitchx.shared.domain.engine.ScoringEngine
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.repository.EventStore
import com.pitchx.shared.domain.util.IdGenerator
import com.pitchx.shared.domain.util.TimeProvider
import kotlinx.coroutines.withContext

class EventStoreImpl(
    private val database: PitchXDatabase,
    private val idGenerator: IdGenerator,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatcherProvider
) : EventStore {

    private val queries = database.pitchXDatabaseQueries

    override suspend fun appendEvent(
        matchId: String,
        inningsNumber: Int,
        draft: MatchEventDraft
    ): ScoringResult<MatchEvent> = withContext(dispatchers.io) {
        try {
            var resultingEvent: MatchEvent? = null
            database.transaction {
                val currentMaxSeq = queries.selectMaxSequenceNumber(matchId, inningsNumber.toLong()).executeAsOne()
                val nextSeq = currentMaxSeq + 1L
                val eventId = idGenerator.generate()
                val timestamp = timeProvider.nowEpochMs()

                val payloadDto = MatchEventPayloadDto.fromDraft(draft)
                val payloadJson = scoringJson.encodeToString(MatchEventPayloadDto.serializer(), payloadDto)
                val eventType = draft::class.simpleName ?: "Unknown"

                queries.insertEvent(
                    id = eventId,
                    match_id = matchId,
                    innings_number = inningsNumber.toLong(),
                    sequence_number = nextSeq,
                    timestamp_epoch_ms = timestamp,
                    event_type = eventType,
                    event_payload_json = payloadJson,
                    is_voided = 0L,
                    voided_by_event_id = null
                )

                syncInningsSummaryInTransaction(matchId, inningsNumber)

                resultingEvent = draft.toEvent(
                    id = eventId,
                    sequenceNumber = nextSeq,
                    timestampEpochMs = timestamp
                )
            }
            resultingEvent?.let { ScoringResult.Success(it) }
                ?: ScoringResult.Failure(ScoringError.StorageError("Transaction failed to return resulting event"))
        } catch (e: Throwable) {
            ScoringResult.Failure(ScoringError.StorageError(e.message ?: "Failed to append event", e))
        }
    }

    override suspend fun getActiveEvents(
        matchId: String,
        inningsNumber: Int
    ): ScoringResult<List<MatchEvent>> = withContext(dispatchers.io) {
        try {
            val allEventsResult = getAllEvents(matchId, inningsNumber)
            if (allEventsResult is ScoringResult.Failure) {
                return@withContext allEventsResult
            }
            val allEvents = (allEventsResult as ScoringResult.Success).value
            val voidedIds = allEvents.filterIsInstance<MatchEvent.EventVoided>().map { it.targetEventId }.toSet()
            val activeEvents = allEvents.filterNot { it.id in voidedIds || it is MatchEvent.EventVoided }
            ScoringResult.Success(activeEvents)
        } catch (e: Throwable) {
            ScoringResult.Failure(ScoringError.StorageError(e.message ?: "Failed to read active events", e))
        }
    }

    override suspend fun getAllEvents(
        matchId: String,
        inningsNumber: Int
    ): ScoringResult<List<MatchEvent>> = withContext(dispatchers.io) {
        try {
            val records = queries.selectAllEventsForInnings(matchId, inningsNumber.toLong()).executeAsList()
            val events = mutableListOf<MatchEvent>()
            for (rec in records) {
                try {
                    val dto = scoringJson.decodeFromString(MatchEventPayloadDto.serializer(), rec.event_payload_json)
                    events.add(dto.toDomain(rec.id, rec.sequence_number, rec.timestamp_epoch_ms))
                } catch (e: Throwable) {
                    return@withContext ScoringResult.Failure(
                        ScoringError.ReplayCorruption(rec.sequence_number, "Failed to parse payload for event ${rec.id}: ${e.message}")
                    )
                }
            }
            ScoringResult.Success(events)
        } catch (e: Throwable) {
            ScoringResult.Failure(ScoringError.StorageError(e.message ?: "Failed to read all events", e))
        }
    }

    override suspend fun voidEvents(
        matchId: String,
        inningsNumber: Int,
        eventIdsToVoid: List<String>
    ): ScoringResult<List<MatchEvent.EventVoided>> = withContext(dispatchers.io) {
        try {
            val voidedEvents = mutableListOf<MatchEvent.EventVoided>()
            database.transaction {
                for (targetId in eventIdsToVoid) {
                    val currentMaxSeq = queries.selectMaxSequenceNumber(matchId, inningsNumber.toLong()).executeAsOne()
                    val nextSeq = currentMaxSeq + 1L
                    val voidEventId = idGenerator.generate()
                    val timestamp = timeProvider.nowEpochMs()

                    val voidDraft = MatchEventDraft.EventVoided(targetId)
                    val payloadDto = MatchEventPayloadDto.fromDraft(voidDraft)
                    val payloadJson = scoringJson.encodeToString(MatchEventPayloadDto.serializer(), payloadDto)

                    queries.insertEvent(
                        id = voidEventId,
                        match_id = matchId,
                        innings_number = inningsNumber.toLong(),
                        sequence_number = nextSeq,
                        timestamp_epoch_ms = timestamp,
                        event_type = "EventVoided",
                        event_payload_json = payloadJson,
                        is_voided = 0L,
                        voided_by_event_id = null
                    )

                    voidedEvents.add(
                        MatchEvent.EventVoided(
                            id = voidEventId,
                            sequenceNumber = nextSeq,
                            timestampEpochMs = timestamp,
                            targetEventId = targetId
                        )
                    )
                }

                syncInningsSummaryInTransaction(matchId, inningsNumber)
            }
            ScoringResult.Success(voidedEvents)
        } catch (e: Throwable) {
            ScoringResult.Failure(ScoringError.StorageError(e.message ?: "Failed to void events", e))
        }
    }

    private fun syncInningsSummaryInTransaction(matchId: String, inningsNumber: Int) {
        val matchRecord = queries.selectMatchById(matchId).executeAsOneOrNull() ?: return
        val rules = scoringJson.decodeFromString(MatchRulesDto.serializer(), matchRecord.rules_json).toDomain()
        val teamA = scoringJson.decodeFromString(TeamRosterDto.serializer(), matchRecord.team_a_json).toDomain()
        val teamB = scoringJson.decodeFromString(TeamRosterDto.serializer(), matchRecord.team_b_json).toDomain()

        val allRecords = queries.selectAllEventsForInnings(matchId, inningsNumber.toLong()).executeAsList()
        val allEvents = allRecords.map { rec ->
            scoringJson.decodeFromString(MatchEventPayloadDto.serializer(), rec.event_payload_json)
                .toDomain(rec.id, rec.sequence_number, rec.timestamp_epoch_ms)
        }
        val voidedIds = allEvents.filterIsInstance<MatchEvent.EventVoided>().map { it.targetEventId }.toSet()
        val activeEvents = allEvents.filterNot { it.id in voidedIds || it is MatchEvent.EventVoided }

        if (activeEvents.isEmpty()) {
            queries.deleteInningsByNumber(matchId, inningsNumber.toLong())
            if (inningsNumber == 3) {
                val resJson = scoringJson.encodeToString(MatchResultDto.serializer(), MatchResultDto.Tie)
                queries.updateMatchResultJson(resJson, MatchStatus.COMPLETED.name, matchId)
            } else {
                queries.updateMatchResultJson(null, MatchStatus.IN_PROGRESS.name, matchId)
            }
            return
        }

        val startEvent = activeEvents.filterIsInstance<MatchEvent.InningsStarted>().firstOrNull() ?: return
        val battingTeam = if (startEvent.battingTeamId == teamA.teamId) teamA else teamB
        val prevInningsNum = when (inningsNumber) {
            2 -> 1L
            4 -> 3L
            else -> null
        }
        val prevInningsRec = prevInningsNum?.let { queries.selectInningsByNumber(matchId, it).executeAsOneOrNull() }
        val prevRules = if (inningsNumber >= 3) rules.forSuperOver() else rules
        val prevInningsState = prevInningsRec?.let {
            InningsState(
                inningsNumber = it.innings_number.toInt(),
                battingTeamId = it.batting_team_id,
                bowlingTeamId = it.bowling_team_id,
                currentRuns = it.current_runs.toInt(),
                wicketsFallen = it.wickets_fallen.toInt(),
                currentStrikerId = "",
                currentNonStrikerId = "",
                overState = OverState(overNumber = 1, rules = prevRules),
                isInningsComplete = it.is_complete != 0L,
                completionReason = it.completion_reason?.let { r -> InningsEndReason.valueOf(r) }
            )
        }

        val derived = ScoringEngine.deriveInningsState(activeEvents, rules, battingTeam, prevInningsState)
        if (derived is ScoringResult.Success) {
            val state = derived.value
            queries.insertOrReplaceInnings(
                id = "${matchId}_inn_$inningsNumber",
                match_id = matchId,
                innings_number = inningsNumber.toLong(),
                batting_team_id = state.battingTeamId,
                bowling_team_id = state.bowlingTeamId,
                target_runs = state.targetRuns?.toLong(),
                current_runs = state.currentRuns.toLong(),
                wickets_fallen = state.wicketsFallen.toLong(),
                overs_bowled_legal = state.totalLegalDeliveries.toLong(),
                is_complete = if (state.isInningsComplete) 1L else 0L,
                completion_reason = state.completionReason?.name
            )

            if (inningsNumber == 3) {
                queries.updateMatchResultJson(null, MatchStatus.IN_PROGRESS.name, matchId)
            } else if ((inningsNumber == 2 || inningsNumber == 4) && prevInningsState != null) {
                val res = ScoringEngine.deriveMatchResult(teamA, teamB, prevInningsState, state)
                val resJson = res?.let { scoringJson.encodeToString(MatchResultDto.serializer(), MatchResultDto.fromDomain(it)) }
                val statusStr = if (res != null) MatchStatus.COMPLETED.name else MatchStatus.IN_PROGRESS.name
                queries.updateMatchResultJson(resJson, statusStr, matchId)
            }
        }
    }
}
