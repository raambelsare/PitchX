package com.pitchx.shared.data.repository

import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.local.serialization.*
import com.pitchx.shared.domain.model.scoring.MatchEvent
import com.pitchx.shared.domain.model.scoring.MatchEventDraft
import com.pitchx.shared.domain.model.scoring.ScoringError
import com.pitchx.shared.domain.model.scoring.ScoringResult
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
            val records = queries.selectActiveEventsForInnings(matchId, inningsNumber.toLong()).executeAsList()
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

                    // Mark target row as voided
                    queries.markEventVoided(voided_by_event_id = voidEventId, id = targetId)

                    // Insert EventVoided record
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
            }
            ScoringResult.Success(voidedEvents)
        } catch (e: Throwable) {
            ScoringResult.Failure(ScoringError.StorageError(e.message ?: "Failed to void events", e))
        }
    }
}
