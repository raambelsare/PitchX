package com.pitchx.android.scoring

import com.pitchx.shared.domain.engine.ScoringEngine
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.repository.EventStore
import com.pitchx.shared.domain.repository.MatchScoringRepository

internal object ScoringLifecycleHandler {

    suspend fun resolveActiveEvents(
        eventStore: EventStore,
        matchId: String,
        inningsNumber: Int
    ): ScoringResult<List<MatchEvent>> =
        eventStore.getActiveEvents(matchId, inningsNumber)

    fun resolveBattingTeam(match: MatchState, inningsNumber: Int): TeamRoster =
        if (inningsNumber == 1) {
            if (match.tossResult.electedToBat) match.teamA else match.teamB
        } else {
            if (match.tossResult.electedToBat) match.teamB else match.teamA
        }

    fun resolveBowlingTeam(match: MatchState, battingTeam: TeamRoster): TeamRoster =
        if (battingTeam.teamId == match.teamA.teamId) match.teamB else match.teamA

    suspend fun submitOpeners(
        match: MatchState,
        inningsNumber: Int,
        eventStore: EventStore,
        strikerId: String,
        nonStrikerId: String
    ): ScoringResult<Unit> {
        val battingTeam = resolveBattingTeam(match, inningsNumber)
        val bowlingTeam = resolveBowlingTeam(match, battingTeam)
        val draft = MatchEventDraft.InningsStarted(
            inningsNumber = inningsNumber,
            battingTeamId = battingTeam.teamId,
            bowlingTeamId = bowlingTeam.teamId,
            strikerId = strikerId,
            nonStrikerId = nonStrikerId
        )
        val res = eventStore.appendEvent(match.matchId, inningsNumber, draft)
        return when (res) {
            is ScoringResult.Failure -> ScoringResult.Failure(res.error)
            is ScoringResult.Success -> ScoringResult.Success(Unit)
        }
    }

    suspend fun submitBowler(
        match: MatchState,
        inningsNumber: Int,
        eventStore: EventStore,
        bowlerId: String
    ): ScoringResult<Unit> {
        val draft = MatchEventDraft.BowlerSelected(bowlerId)
        val res = eventStore.appendEvent(match.matchId, inningsNumber, draft)
        return when (res) {
            is ScoringResult.Failure -> ScoringResult.Failure(res.error)
            is ScoringResult.Success -> ScoringResult.Success(Unit)
        }
    }

    suspend fun submitNewBatter(
        match: MatchState,
        inningsNumber: Int,
        eventStore: EventStore,
        batterId: String
    ): ScoringResult<Unit> {
        val draft = MatchEventDraft.NewBatter(batterId)
        val res = eventStore.appendEvent(match.matchId, inningsNumber, draft)
        return when (res) {
            is ScoringResult.Failure -> ScoringResult.Failure(res.error)
            is ScoringResult.Success -> ScoringResult.Success(Unit)
        }
    }

    suspend fun undoLastAction(
        match: MatchState,
        inningsNumber: Int,
        eventStore: EventStore,
        activeEvents: List<MatchEvent>
    ): ScoringResult<Unit> {
        val toVoid = ScoringEngine.computeEventsToVoidForUndo(activeEvents)
        if (toVoid.isEmpty()) {
            return ScoringResult.Failure(ScoringError.StorageError("Nothing to undo"))
        }
        val res = eventStore.voidEvents(match.matchId, inningsNumber, toVoid)
        return when (res) {
            is ScoringResult.Failure -> ScoringResult.Failure(res.error)
            is ScoringResult.Success -> ScoringResult.Success(Unit)
        }
    }
}
