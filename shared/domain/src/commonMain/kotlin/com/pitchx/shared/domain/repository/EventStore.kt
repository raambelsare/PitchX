package com.pitchx.shared.domain.repository

import com.pitchx.shared.domain.model.scoring.MatchEvent
import com.pitchx.shared.domain.model.scoring.MatchEventDraft
import com.pitchx.shared.domain.model.scoring.ScoringResult

interface EventStore {
    suspend fun appendEvent(
        matchId: String,
        inningsNumber: Int,
        draft: MatchEventDraft
    ): ScoringResult<MatchEvent>

    suspend fun getActiveEvents(
        matchId: String,
        inningsNumber: Int
    ): ScoringResult<List<MatchEvent>>

    suspend fun getAllEvents(
        matchId: String,
        inningsNumber: Int
    ): ScoringResult<List<MatchEvent>>

    suspend fun voidEvents(
        matchId: String,
        inningsNumber: Int,
        eventIdsToVoid: List<String>
    ): ScoringResult<List<MatchEvent.EventVoided>>
}
