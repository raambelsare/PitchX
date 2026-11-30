package com.pitchx.android.scoring

import com.pitchx.shared.domain.engine.ScoringEngine
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.repository.EventStore

internal object ScoringLifecycleHandler {

    suspend fun resolveActiveEvents(
        eventStore: EventStore,
        matchId: String,
        inningsNumber: Int
    ): ScoringResult<List<MatchEvent>> =
        eventStore.getActiveEvents(matchId, inningsNumber)

    fun resolveBattingTeam(match: MatchState, inningsNumber: Int): TeamRoster {
        val inn1Batting = if (match.tossResult.electedToBat) match.teamA else match.teamB
        val inn2Batting = if (match.tossResult.electedToBat) match.teamB else match.teamA
        return when (inningsNumber) {
            1, 4 -> inn1Batting
            else -> inn2Batting // innings 2 and Super Over innings 3
        }
    }

    fun resolveBowlingTeam(match: MatchState, battingTeam: TeamRoster): TeamRoster =
        if (battingTeam.teamId == match.teamA.teamId) match.teamB else match.teamA

    fun resolvePreviousInnings(match: MatchState, inningsNumber: Int): InningsState? = when (inningsNumber) {
        2 -> match.inningsList.firstOrNull { it.inningsNumber == 1 }
        4 -> match.inningsList.firstOrNull { it.inningsNumber == 3 }
        else -> null
    }

    suspend fun submitOpeners(
        match: MatchState,
        inningsNumber: Int,
        eventStore: EventStore,
        strikerId: String,
        nonStrikerId: String
    ): ScoringResult<Unit> {
        val battingTeam = resolveBattingTeam(match, inningsNumber)
        val bowlingTeam = resolveBowlingTeam(match, battingTeam)
        val draft = MatchEventDraft.InningsStarted(inningsNumber, battingTeam.teamId, bowlingTeam.teamId, strikerId, nonStrikerId)
        val res = eventStore.appendEvent(match.matchId, inningsNumber, draft)
        return if (res is ScoringResult.Failure) ScoringResult.Failure(res.error) else ScoringResult.Success(Unit)
    }

    suspend fun submitBowler(match: MatchState, inningsNumber: Int, eventStore: EventStore, bowlerId: String): ScoringResult<Unit> {
        val res = eventStore.appendEvent(match.matchId, inningsNumber, MatchEventDraft.BowlerSelected(bowlerId))
        return if (res is ScoringResult.Failure) ScoringResult.Failure(res.error) else ScoringResult.Success(Unit)
    }

    suspend fun submitNewBatter(match: MatchState, inningsNumber: Int, eventStore: EventStore, batterId: String): ScoringResult<Unit> {
        val res = eventStore.appendEvent(match.matchId, inningsNumber, MatchEventDraft.NewBatter(batterId))
        return if (res is ScoringResult.Failure) ScoringResult.Failure(res.error) else ScoringResult.Success(Unit)
    }

    suspend fun submitRetireBatter(
        match: MatchState,
        innings: InningsState,
        eventStore: EventStore,
        batterId: String,
        isOut: Boolean
    ): ScoringResult<Unit> {
        val battingTeam = resolveBattingTeam(match, innings.inningsNumber)
        val draft = MatchEventDraft.BatterRetired(batterId, isOut)
        val validation = ScoringEngine.applyEvent(innings, draft.toEvent("cand", 999L, 0L), match.rules, battingTeam)
        if (validation is ScoringResult.Failure) return ScoringResult.Failure(validation.error)
        val res = eventStore.appendEvent(match.matchId, innings.inningsNumber, draft)
        return if (res is ScoringResult.Failure) ScoringResult.Failure(res.error) else ScoringResult.Success(Unit)
    }

    suspend fun submitAdjustRules(
        match: MatchState,
        innings: InningsState,
        eventStore: EventStore,
        newMaxOvers: Int?,
        newTargetRuns: Int?,
        reason: String
    ): ScoringResult<Unit> {
        val battingTeam = resolveBattingTeam(match, innings.inningsNumber)
        val draft = MatchEventDraft.RulesAdjusted(newMaxOvers, newTargetRuns, reason)
        val validation = ScoringEngine.applyEvent(innings, draft.toEvent("cand", 999L, 0L), match.rules, battingTeam)
        if (validation is ScoringResult.Failure) return ScoringResult.Failure(validation.error)
        val res = eventStore.appendEvent(match.matchId, innings.inningsNumber, draft)
        return if (res is ScoringResult.Failure) ScoringResult.Failure(res.error) else ScoringResult.Success(Unit)
    }

    suspend fun undoLastAction(
        match: MatchState,
        inningsNumber: Int,
        eventStore: EventStore,
        activeEvents: List<MatchEvent>
    ): ScoringResult<Unit> {
        val toVoid = ScoringEngine.computeEventsToVoidForUndo(activeEvents)
        if (toVoid.isEmpty()) return ScoringResult.Failure(ScoringError.StorageError("Nothing to undo"))
        val res = eventStore.voidEvents(match.matchId, inningsNumber, toVoid)
        return if (res is ScoringResult.Failure) ScoringResult.Failure(res.error) else ScoringResult.Success(Unit)
    }
}
