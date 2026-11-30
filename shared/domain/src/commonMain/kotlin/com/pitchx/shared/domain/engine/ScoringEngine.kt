package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.engine.internal.DeliveryProcessor
import com.pitchx.shared.domain.engine.internal.DismissalProcessor
import com.pitchx.shared.domain.engine.internal.RosterLifecycleProcessor
import com.pitchx.shared.domain.model.scoring.*

object ScoringEngine {

    /**
     * Sourced from ICC Men's T20I Playing Conditions (May 2023), Clauses 21.18, 21.19.2, 22.1.2, 32-39
     * https://resources.pulse.icc-cricket.com/ICC/document/2023/11/02/b2d07572-c2e3-4638-b7eb-ba12a81878d6/ICC-Men-s-T20I-Playing-Conditions-May-2023.pdf
     */
    fun isDismissalCreditedToBowler(type: WicketType): Boolean =
        DismissalProcessor.isDismissalCreditedToBowler(type)

    fun validateDismissalLegality(
        type: WicketType,
        outcome: DeliveryOutcome,
        isFreeHit: Boolean
    ): ScoringResult<Unit> =
        DismissalProcessor.validateDismissalLegality(type, outcome, isFreeHit)

    fun applyEvent(
        state: InningsState,
        event: MatchEvent,
        rules: MatchRules,
        battingTeamRoster: TeamRoster
    ): ScoringResult<InningsState> {
        if (state.isInningsComplete) {
            return ScoringResult.Failure(ScoringError.InningsAlreadyComplete(state.completionReason ?: InningsEndReason.MAX_OVERS_REACHED))
        }

        return when (event) {
            is MatchEvent.InningsStarted -> {
                ScoringResult.Success(
                    initializeInnings(event, rules)
                )
            }
            is MatchEvent.BowlerSelected -> RosterLifecycleProcessor.applyBowlerSelected(state, event, rules)
            is MatchEvent.NewBatter -> RosterLifecycleProcessor.applyNewBatter(state, event, rules, battingTeamRoster)
            is MatchEvent.BatterRetired -> RosterLifecycleProcessor.applyBatterRetired(state, event, rules, battingTeamRoster)
            is MatchEvent.Delivery -> DeliveryProcessor.applyDelivery(state, event, rules, battingTeamRoster)
            is MatchEvent.RulesAdjusted -> RosterLifecycleProcessor.applyRulesAdjusted(state, event)
            is MatchEvent.EventVoided -> ScoringResult.Failure(ScoringError.ReplayCorruption(event.sequenceNumber, "EventVoided cannot be applied directly in applyEvent"))
        }
    }

    fun initializeInnings(
        event: MatchEvent.InningsStarted,
        rules: MatchRules,
        previousInnings: InningsState? = null
    ): InningsState {
        val effectiveRules = if (event.inningsNumber >= 3) rules.forSuperOver() else rules
        val strikerCard = BatterScorecard(playerId = event.strikerId)
        val nonStrikerCard = BatterScorecard(playerId = event.nonStrikerId)
        val isChaseInnings = event.inningsNumber == 2 || event.inningsNumber >= 4
        val target = if (isChaseInnings && previousInnings != null) previousInnings.currentRuns + 1 else null
        return InningsState(
            inningsNumber = event.inningsNumber,
            battingTeamId = event.battingTeamId,
            bowlingTeamId = event.bowlingTeamId,
            overState = OverState(overNumber = 1, rules = effectiveRules),
            currentStrikerId = event.strikerId,
            currentNonStrikerId = event.nonStrikerId,
            targetRuns = target,
            pendingAction = PendingAction.BowlerSelectionRequired,
            batterScorecards = mapOf(
                event.strikerId to strikerCard,
                event.nonStrikerId to nonStrikerCard
            ),
            currentPartnership = Partnership(event.strikerId, event.nonStrikerId, 0, 0)
        )
    }

    fun deriveInningsState(
        events: List<MatchEvent>,
        rules: MatchRules,
        battingTeamRoster: TeamRoster,
        previousInnings: InningsState? = null
    ): ScoringResult<InningsState> {
        val voidedIds = events.filterIsInstance<MatchEvent.EventVoided>().map { it.targetEventId }.toSet()
        val activeEvents = events.filterNot { it.id in voidedIds || it is MatchEvent.EventVoided }

        val startEvent = activeEvents.filterIsInstance<MatchEvent.InningsStarted>().firstOrNull()
            ?: return ScoringResult.Failure(ScoringError.ReplayCorruption(0L, "No InningsStarted event found"))

        val initial = initializeInnings(startEvent, rules, previousInnings)

        return activeEvents.drop(1).fold(ScoringResult.Success(initial) as ScoringResult<InningsState>) { acc, ev ->
            when (acc) {
                is ScoringResult.Failure -> acc
                is ScoringResult.Success -> applyEvent(acc.value, ev, rules, battingTeamRoster)
            }
        }
    }

    fun computeEventsToVoidForUndo(events: List<MatchEvent>): List<String> {
        val voidedIds = events.filterIsInstance<MatchEvent.EventVoided>().map { it.targetEventId }.toSet()
        val activeEvents = events.filterNot { it.id in voidedIds || it is MatchEvent.EventVoided }

        val lastEvent = activeEvents.lastOrNull() ?: return emptyList()

        return when (lastEvent) {
            is MatchEvent.InningsStarted -> if (lastEvent.inningsNumber > 1) listOf(lastEvent.id) else emptyList()
            is MatchEvent.BowlerSelected -> listOf(lastEvent.id)
            is MatchEvent.NewBatter -> listOf(lastEvent.id)
            is MatchEvent.BatterRetired -> listOf(lastEvent.id)
            is MatchEvent.Delivery -> listOf(lastEvent.id)
            is MatchEvent.RulesAdjusted -> listOf(lastEvent.id)
            is MatchEvent.EventVoided -> emptyList()
        }
    }

    fun deriveMatchResult(matchState: MatchState): MatchResult? {
        if (matchState.inningsList.size >= 3) {
            val superInn1 = matchState.inningsList.getOrNull(2) ?: return null
            val superInn2 = matchState.inningsList.getOrNull(3) ?: return null
            return deriveMatchResult(matchState.teamA, matchState.teamB, superInn1, superInn2)
        }
        val innings1 = matchState.inningsList.getOrNull(0) ?: return null
        val innings2 = matchState.inningsList.getOrNull(1)
        return deriveMatchResult(matchState.teamA, matchState.teamB, innings1, innings2)
    }

    fun deriveMatchResult(
        teamA: TeamRoster,
        teamB: TeamRoster,
        innings1: InningsState,
        innings2: InningsState?
    ): MatchResult? {
        if (innings2 == null || !innings2.isInningsComplete) return null

        val chasingTeamId = innings2.battingTeamId
        val defendingTeamId = innings2.bowlingTeamId
        val target = innings2.targetRuns ?: (innings1.currentRuns + 1)
        return when {
            innings2.currentRuns >= target -> {
                val totalWicketsAvailable = if (innings2.inningsNumber >= 3) {
                    innings2.overState.rules.allOutWickets
                } else {
                    innings2.batterScorecards.size.coerceAtLeast(11) - 1
                }
                val wicketsRemaining = totalWicketsAvailable - innings2.wicketsFallen
                val ballsBowled = (innings2.overState.overNumber - 1) * innings2.overState.rules.ballsPerOver + innings2.overState.legalBallCount
                val ballsRemaining = (innings2.overState.rules.maxOvers * innings2.overState.rules.ballsPerOver) - ballsBowled
                MatchResult.WinByWickets(
                    winningTeamId = chasingTeamId,
                    wicketsMargin = wicketsRemaining.coerceAtLeast(1),
                    ballsRemaining = ballsRemaining.coerceAtLeast(0)
                )
            }
            innings2.currentRuns == target - 1 -> {
                MatchResult.Tie
            }
            else -> {
                val margin = (target - 1) - innings2.currentRuns
                MatchResult.WinByRuns(
                    winningTeamId = defendingTeamId,
                    runMargin = margin
                )
            }
        }
    }
}
