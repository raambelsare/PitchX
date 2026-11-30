package com.pitchx.shared.domain.engine.internal

import com.pitchx.shared.domain.model.scoring.*

internal object RosterLifecycleProcessor {

    fun applyBowlerSelected(
        state: InningsState,
        event: MatchEvent.BowlerSelected,
        rules: MatchRules
    ): ScoringResult<InningsState> {
        if (state.pendingAction !is PendingAction.BowlerSelectionRequired) {
            if (state.overState.legalBallCount > 0 && !state.overState.isOverComplete) {
                return ScoringResult.Failure(ScoringError.InvalidRunCount("Mid-over bowler changes are not supported"))
            }
        }
        if (event.bowlerId == state.previousBowlerId) {
            return ScoringResult.Failure(ScoringError.ConsecutiveOverBySameBowler(event.bowlerId))
        }

        val bowlerFigs = state.bowlerFigures[event.bowlerId] ?: BowlerFigures(playerId = event.bowlerId)
        val maxOversAllowed = rules.maxOversPerBowler
        if (maxOversAllowed != null) {
            val completedOvers = bowlerFigs.legalDeliveriesBowled / rules.ballsPerOver
            if (completedOvers >= maxOversAllowed) {
                return ScoringResult.Failure(ScoringError.BowlerOverLimitExceeded(event.bowlerId, maxOversAllowed))
            }
        }

        val updatedOver = if (state.overState.isOverComplete) {
            OverState(
                overNumber = state.overState.overNumber + 1,
                rules = rules,
                isNextBallFreeHit = false
            )
        } else {
            state.overState
        }

        return ScoringResult.Success(
            state.copy(
                currentBowlerId = event.bowlerId,
                overState = updatedOver,
                pendingAction = PendingAction.None,
                bowlerFigures = state.bowlerFigures + (event.bowlerId to bowlerFigs),
                currentOverRunsConceded = 0
            )
        )
    }

    fun applyNewBatter(
        state: InningsState,
        event: MatchEvent.NewBatter,
        rules: MatchRules,
        roster: TeamRoster
    ): ScoringResult<InningsState> {
        val pending = state.pendingAction
        if (pending !is PendingAction.NewBatterRequired) {
            return ScoringResult.Failure(ScoringError.BatterAlreadyBatting("No new batter required at this time"))
        }

        if (event.batterId !in roster.squad) {
            return ScoringResult.Failure(ScoringError.BatterNotInBattingTeam(event.batterId, roster.teamId))
        }
        val existingCard = state.batterScorecards[event.batterId]
        if (existingCard != null && !existingCard.isNotOut) {
            return ScoringResult.Failure(ScoringError.BatterAlreadyDismissed(event.batterId))
        }
        if (event.batterId == state.currentStrikerId || event.batterId == state.currentNonStrikerId) {
            return ScoringResult.Failure(ScoringError.BatterAlreadyBatting(event.batterId))
        }

        val existingToRestore = existingCard?.copy(isRetired = false) ?: BatterScorecard(playerId = event.batterId)
        val updatedCards = state.batterScorecards + (event.batterId to existingToRestore)

        val (newStriker, newNonStriker) = when (pending.vacantEnd) {
            PitchEnd.STRIKER_END -> {
                val survivor = if (state.currentNonStrikerId.isNotEmpty()) state.currentNonStrikerId else state.currentStrikerId
                event.batterId to survivor
            }
            PitchEnd.NON_STRIKER_END -> {
                val survivor = if (state.currentStrikerId.isNotEmpty()) state.currentStrikerId else state.currentNonStrikerId
                survivor to event.batterId
            }
        }

        val newPartnership = Partnership(newStriker, newNonStriker, 0, 0)

        val (finalStriker, finalNonStriker, finalPending) = if (state.overState.isOverComplete) {
            Triple(newNonStriker, newStriker, PendingAction.BowlerSelectionRequired)
        } else {
            Triple(newStriker, newNonStriker, PendingAction.None)
        }

        return ScoringResult.Success(
            state.copy(
                currentStrikerId = finalStriker,
                currentNonStrikerId = finalNonStriker,
                batterScorecards = updatedCards,
                pendingAction = finalPending,
                currentPartnership = newPartnership
            )
        )
    }

    fun applyBatterRetired(
        state: InningsState,
        event: MatchEvent.BatterRetired,
        rules: MatchRules,
        roster: TeamRoster
    ): ScoringResult<InningsState> {
        if (state.pendingAction != PendingAction.None) {
            return ScoringResult.Failure(ScoringError.NewBatterRequired)
        }
        val isStriker = event.batterId == state.currentStrikerId
        val isNonStriker = event.batterId == state.currentNonStrikerId
        if (!isStriker && !isNonStriker) {
            return ScoringResult.Failure(ScoringError.BatterNotInBattingTeam(event.batterId, state.battingTeamId))
        }

        val effectiveRules = state.overState.rules
        val card = state.batterScorecards[event.batterId] ?: BatterScorecard(playerId = event.batterId)
        val updatedCard = card.copy(isNotOut = !event.isOut, isRetired = true)
        val updatedCards = state.batterScorecards + (event.batterId to updatedCard)

        val nextWickets = if (event.isOut) state.wicketsFallen + 1 else state.wicketsFallen
        val runsAfterDeduction = if (event.isOut) state.currentRuns - effectiveRules.runsDeductedOnWicket else state.currentRuns
        val survivorId = if (isStriker) state.currentNonStrikerId else state.currentStrikerId
        val unavailableIds = updatedCards.filterValues { !it.isNotOut || !it.isRetired }.keys +
            setOf(state.currentStrikerId, state.currentNonStrikerId).filter { it.isNotEmpty() }
        val eligibleRemaining = roster.squad.filter { it !in unavailableIds }
        val effectiveAllOutWickets = if (effectiveRules.allowLastManStanding) effectiveRules.playersPerSide else effectiveRules.allOutWickets

        if (nextWickets >= effectiveAllOutWickets || (survivorId.isEmpty() && eligibleRemaining.isEmpty())) {
            return ScoringResult.Success(
                state.copy(
                    currentRuns = runsAfterDeduction,
                    wicketsFallen = nextWickets,
                    batterScorecards = updatedCards,
                    isInningsComplete = true,
                    completionReason = InningsEndReason.ALL_OUT,
                    pendingAction = PendingAction.None,
                    completedPartnerships = state.completedPartnerships + state.currentPartnership
                )
            )
        }

        if (eligibleRemaining.isEmpty()) {
            if (effectiveRules.allowLastManStanding && survivorId.isNotEmpty()) {
                return ScoringResult.Success(
                    state.copy(
                        currentRuns = runsAfterDeduction,
                        wicketsFallen = nextWickets,
                        currentStrikerId = survivorId,
                        currentNonStrikerId = "",
                        batterScorecards = updatedCards,
                        pendingAction = PendingAction.None
                    )
                )
            }
            return ScoringResult.Success(
                state.copy(
                    currentRuns = runsAfterDeduction,
                    wicketsFallen = nextWickets,
                    batterScorecards = updatedCards,
                    isInningsComplete = true,
                    completionReason = InningsEndReason.NO_ELIGIBLE_BATTER_REMAINING,
                    pendingAction = PendingAction.None,
                    completedPartnerships = state.completedPartnerships + state.currentPartnership
                )
            )
        }

        val vacantEnd = if (isStriker) PitchEnd.STRIKER_END else PitchEnd.NON_STRIKER_END
        return ScoringResult.Success(
            state.copy(
                currentRuns = runsAfterDeduction,
                wicketsFallen = nextWickets,
                batterScorecards = updatedCards,
                pendingAction = PendingAction.NewBatterRequired(vacantEnd)
            )
        )
    }

    fun applyRulesAdjusted(
        state: InningsState,
        event: MatchEvent.RulesAdjusted
    ): ScoringResult<InningsState> {
        val currentRules = state.overState.rules
        val newMaxOvers = event.newMaxOvers ?: currentRules.maxOvers
        if (newMaxOvers <= 0) {
            return ScoringResult.Failure(ScoringError.InvalidRunCount("maxOvers must be positive"))
        }
        val updatedRules = currentRules.copy(maxOvers = newMaxOvers)
        val updatedOver = state.overState.copy(rules = updatedRules)
        val updatedTarget = event.newTargetRuns ?: state.targetRuns

        val targetAchieved = updatedTarget != null && state.currentRuns >= updatedTarget
        val completedOvers = (updatedOver.overNumber - 1) + if (updatedOver.isOverComplete) 1 else 0
        val oversExhausted = completedOvers >= newMaxOvers && (updatedOver.isOverComplete || updatedOver.legalBallCount == 0 && updatedOver.overNumber > newMaxOvers)

        val (isComplete, reason) = when {
            targetAchieved -> true to InningsEndReason.TARGET_ACHIEVED
            oversExhausted -> true to InningsEndReason.MAX_OVERS_REACHED
            else -> false to null
        }

        return ScoringResult.Success(
            state.copy(
                overState = updatedOver,
                targetRuns = updatedTarget,
                isInningsComplete = isComplete,
                completionReason = reason,
                pendingAction = if (isComplete) PendingAction.None else state.pendingAction
            )
        )
    }
}
