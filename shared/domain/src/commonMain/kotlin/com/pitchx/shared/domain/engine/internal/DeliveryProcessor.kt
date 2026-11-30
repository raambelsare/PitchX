package com.pitchx.shared.domain.engine.internal

import com.pitchx.shared.domain.model.scoring.*

internal object DeliveryProcessor {

    fun applyDelivery(
        state: InningsState,
        event: MatchEvent.Delivery,
        rules: MatchRules,
        roster: TeamRoster
    ): ScoringResult<InningsState> {
        when (state.pendingAction) {
            is PendingAction.BowlerSelectionRequired -> return ScoringResult.Failure(ScoringError.BowlerSelectionRequired)
            is PendingAction.NewBatterRequired -> return ScoringResult.Failure(ScoringError.NewBatterRequired)
            is PendingAction.None -> Unit
        }

        val bowlerId = state.currentBowlerId ?: return ScoringResult.Failure(ScoringError.BowlerSelectionRequired)
        val outcome = event.outcome
        val runsRan = event.runsRan

        if (runsRan < 0) return ScoringResult.Failure(ScoringError.InvalidRunCount("runsRan cannot be negative"))

        if (event.dismissal != null) {
            val d = event.dismissal
            val legalityCheck = DismissalProcessor.validateDismissalLegality(d.type, outcome, state.isFreeHitActive)
            if (legalityCheck is ScoringResult.Failure) return ScoringResult.Failure(legalityCheck.error)

            val isStrikerDismissed = d.dismissedBatterId == state.currentStrikerId
            val isNonStrikerDismissed = d.dismissedBatterId == state.currentNonStrikerId
            if (!isStrikerDismissed && !isNonStrikerDismissed) {
                return ScoringResult.Failure(ScoringError.BatterNotInBattingTeam(d.dismissedBatterId, state.battingTeamId))
            }
        }

        val effectiveRules = state.overState.rules
        val attr = DeliveryRunsProcessor.calculateAttribution(outcome, effectiveRules)
        val wicketDeduction = if (event.dismissal != null) effectiveRules.runsDeductedOnWicket else 0
        val newCurrentRuns = state.currentRuns + attr.teamRunsAdded - wicketDeduction

        val nextFreeHitState = when {
            effectiveRules.hasFreeHitOnNoBall && outcome is DeliveryOutcome.NoBall -> true
            state.isFreeHitActive && !outcome.isLegalFor(effectiveRules) -> true
            state.isFreeHitActive && outcome.isLegalFor(effectiveRules) -> false
            else -> false
        }

        val updatedOver = state.overState.recordDelivery(outcome)

        // Target reached check mid-over
        if (state.targetRuns != null && newCurrentRuns >= state.targetRuns) {
            val updatedStrikerCard = EngineStateUpdaters.updateBatterScorecard(
                state.batterScorecards[state.currentStrikerId] ?: BatterScorecard(state.currentStrikerId),
                attr.batterRunsAdded,
                attr.isBallFaced,
                effectiveRules
            )
            val updatedBowlerFig = EngineStateUpdaters.updateBowlerFigure(
                state.bowlerFigures[bowlerId] ?: BowlerFigures(bowlerId),
                attr.bowlerRunsAdded,
                attr.isLegalBall,
                false,
                outcome
            )
            return ScoringResult.Success(
                state.copy(
                    currentRuns = newCurrentRuns,
                    overState = updatedOver,
                    isInningsComplete = true,
                    completionReason = InningsEndReason.TARGET_ACHIEVED,
                    isFreeHitActive = false,
                    pendingAction = PendingAction.None,
                    batterScorecards = state.batterScorecards + (state.currentStrikerId to updatedStrikerCard),
                    bowlerFigures = state.bowlerFigures + (bowlerId to updatedBowlerFig),
                    extras = state.extras.copy(
                        wides = state.extras.wides + attr.widesAdded,
                        noBalls = state.extras.noBalls + attr.noBallsAdded,
                        byes = state.extras.byes + attr.byesAdded,
                        legByes = state.extras.legByes + attr.legByesAdded
                    )
                )
            )
        }

        var newWickets = state.wicketsFallen
        var pendingAfterDelivery: PendingAction = PendingAction.None
        val updatedCards = state.batterScorecards.toMutableMap()
        var updatedBowler = state.bowlerFigures[bowlerId] ?: BowlerFigures(bowlerId)
        val updatedFow = state.fallOfWickets.toMutableList()

        var currentStriker = state.currentStrikerId
        var currentNonStriker = state.currentNonStrikerId

        var updatedPartnership = state.currentPartnership.copy(
            runs = state.currentPartnership.runs + attr.teamRunsAdded,
            balls = state.currentPartnership.balls + (if (attr.isLegalBall) 1 else 0)
        )
        var updatedCompletedPartnerships = state.completedPartnerships

        if (event.dismissal != null) {
            val dismissalRes = DismissalProcessor.processDismissal(
                state = state,
                dismissal = event.dismissal,
                outcome = outcome,
                rules = effectiveRules,
                roster = roster,
                attribution = attr,
                newCurrentRuns = newCurrentRuns,
                updatedOver = updatedOver,
                currentBowler = updatedBowler
            )

            if (dismissalRes.isInningsComplete) {
                return ScoringResult.Success(
                    state.copy(
                        currentRuns = newCurrentRuns,
                        wicketsFallen = dismissalRes.newWickets,
                        overState = updatedOver,
                        isInningsComplete = true,
                        completionReason = dismissalRes.completionReason,
                        pendingAction = PendingAction.None,
                        batterScorecards = dismissalRes.updatedCards,
                        bowlerFigures = state.bowlerFigures + (bowlerId to dismissalRes.updatedBowler),
                        extras = state.extras.copy(
                            wides = state.extras.wides + attr.widesAdded,
                            noBalls = state.extras.noBalls + attr.noBallsAdded,
                            byes = state.extras.byes + attr.byesAdded,
                            legByes = state.extras.legByes + attr.legByesAdded
                        ),
                        fallOfWickets = dismissalRes.updatedFow,
                        completedPartnerships = dismissalRes.updatedCompletedPartnerships
                    )
                )
            }

            newWickets = dismissalRes.newWickets
            updatedCards.putAll(dismissalRes.updatedCards)
            updatedBowler = dismissalRes.updatedBowler
            updatedFow.clear()
            updatedFow.addAll(dismissalRes.updatedFow)
            updatedCompletedPartnerships = dismissalRes.updatedCompletedPartnerships
            currentStriker = dismissalRes.currentStriker
            currentNonStriker = dismissalRes.currentNonStriker
            pendingAfterDelivery = dismissalRes.pendingAction
        } else {
            val strikerCard = updatedCards[currentStriker] ?: BatterScorecard(currentStriker)
            updatedCards[currentStriker] = EngineStateUpdaters.updateBatterScorecard(
                strikerCard,
                attr.batterRunsAdded,
                attr.isBallFaced,
                effectiveRules
            )

            updatedBowler = EngineStateUpdaters.updateBowlerFigure(
                updatedBowler,
                attr.bowlerRunsAdded,
                attr.isLegalBall,
                false,
                outcome
            )

            val rotation = StrikeRotationProcessor.rotateStrike(
                strikerId = currentStriker,
                nonStrikerId = currentNonStriker,
                runsRan = runsRan,
                isOverComplete = updatedOver.isOverComplete
            )
            currentStriker = rotation.currentStriker
            currentNonStriker = rotation.currentNonStriker
            if (rotation.isOverComplete) {
                pendingAfterDelivery = PendingAction.BowlerSelectionRequired
            }
        }

        val completionStatus = InningsCompletionProcessor.checkCompletion(
            targetRuns = state.targetRuns,
            currentRuns = newCurrentRuns,
            updatedOver = updatedOver,
            rules = effectiveRules
        )

        val newCurrentOverRunsConceded = state.currentOverRunsConceded + attr.bowlerRunsAdded
        if (updatedOver.isOverComplete && newCurrentOverRunsConceded == 0) {
            updatedBowler = updatedBowler.copy(maidens = updatedBowler.maidens + 1)
        }

        return ScoringResult.Success(
            state.copy(
                currentRuns = newCurrentRuns,
                wicketsFallen = newWickets,
                overState = updatedOver,
                currentStrikerId = currentStriker,
                currentNonStrikerId = currentNonStriker,
                previousBowlerId = if (updatedOver.isOverComplete) bowlerId else state.previousBowlerId,
                currentBowlerId = if (updatedOver.isOverComplete) null else bowlerId,
                isFreeHitActive = nextFreeHitState,
                isInningsComplete = completionStatus.isInningsComplete,
                completionReason = completionStatus.completionReason,
                pendingAction = if (completionStatus.isInningsComplete) PendingAction.None else pendingAfterDelivery,
                batterScorecards = updatedCards,
                bowlerFigures = state.bowlerFigures + (bowlerId to updatedBowler),
                extras = state.extras.copy(
                    wides = state.extras.wides + attr.widesAdded,
                    noBalls = state.extras.noBalls + attr.noBallsAdded,
                    byes = state.extras.byes + attr.byesAdded,
                    legByes = state.extras.legByes + attr.legByesAdded
                ),
                fallOfWickets = updatedFow,
                currentOverRunsConceded = if (updatedOver.isOverComplete) 0 else newCurrentOverRunsConceded,
                currentPartnership = updatedPartnership,
                completedPartnerships = updatedCompletedPartnerships
            )
        )
    }
}
