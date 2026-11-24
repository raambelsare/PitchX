package com.pitchx.android.scoring

import com.pitchx.shared.domain.engine.ScoringEngine
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.repository.EventStore

internal object ScoringDeliveryHandler {

    suspend fun recordDelivery(
        match: MatchState,
        innings: InningsState,
        eventStore: EventStore,
        outcome: DeliveryOutcome,
        runsRan: Int = 0
    ): ScoringResult<Unit> {
        val battingTeam = if (innings.battingTeamId == match.teamA.teamId) match.teamA else match.teamB
        val draft = MatchEventDraft.Delivery(outcome = outcome, runsRan = runsRan)
        val candidate = draft.toEvent("cand", 999L, 0L)
        val validation = ScoringEngine.applyEvent(innings, candidate, match.rules, battingTeam)
        if (validation is ScoringResult.Failure) {
            return ScoringResult.Failure(validation.error)
        }

        val appendRes = eventStore.appendEvent(match.matchId, innings.inningsNumber, draft)
        return when (appendRes) {
            is ScoringResult.Failure -> ScoringResult.Failure(appendRes.error)
            is ScoringResult.Success -> ScoringResult.Success(Unit)
        }
    }

    suspend fun submitDismissal(
        match: MatchState,
        innings: InningsState,
        eventStore: EventStore,
        type: WicketType,
        dismissedBatterId: String,
        dismissedAtEnd: PitchEnd,
        runsRan: Int,
        assistedById: String?
    ): ScoringResult<Unit> {
        val battingTeam = if (innings.battingTeamId == match.teamA.teamId) match.teamA else match.teamB
        val dismissal = DismissalDetails(
            dismissedBatterId = dismissedBatterId,
            type = type,
            assistedById = assistedById,
            dismissedAtEnd = dismissedAtEnd
        )
        val draft = MatchEventDraft.Delivery(
            outcome = DeliveryOutcome.Wicket(type),
            runsRan = runsRan,
            dismissal = dismissal
        )

        val candidate = draft.toEvent("cand", 999L, 0L)
        val validation = ScoringEngine.applyEvent(innings, candidate, match.rules, battingTeam)
        if (validation is ScoringResult.Failure) {
            return ScoringResult.Failure(validation.error)
        }

        val appendRes = eventStore.appendEvent(match.matchId, innings.inningsNumber, draft)
        return when (appendRes) {
            is ScoringResult.Failure -> ScoringResult.Failure(appendRes.error)
            is ScoringResult.Success -> ScoringResult.Success(Unit)
        }
    }
}
