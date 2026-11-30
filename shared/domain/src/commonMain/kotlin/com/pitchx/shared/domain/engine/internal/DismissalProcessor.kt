package com.pitchx.shared.domain.engine.internal

import com.pitchx.shared.domain.model.scoring.*

internal data class DismissalOutcomeResult(
    val newWickets: Int,
    val updatedCards: Map<String, BatterScorecard>,
    val updatedBowler: BowlerFigures,
    val updatedFow: List<FallOfWicket>,
    val updatedCompletedPartnerships: List<Partnership>,
    val currentStriker: String,
    val currentNonStriker: String,
    val pendingAction: PendingAction,
    val isInningsComplete: Boolean,
    val completionReason: InningsEndReason?
)

internal object DismissalProcessor {

    fun isDismissalCreditedToBowler(type: WicketType): Boolean = when (type) {
        WicketType.BOWLED,
        WicketType.CAUGHT,
        WicketType.LBW,
        WicketType.STUMPED,
        WicketType.HIT_WICKET -> true
        WicketType.RUN_OUT,
        WicketType.HIT_THE_BALL_TWICE,
        WicketType.OBSTRUCTING_THE_FIELD -> false
    }

    fun validateDismissalLegality(
        type: WicketType,
        outcome: DeliveryOutcome,
        isFreeHit: Boolean
    ): ScoringResult<Unit> {
        if (isFreeHit) {
            val allowedOnFreeHit = setOf(
                WicketType.RUN_OUT,
                WicketType.HIT_THE_BALL_TWICE,
                WicketType.OBSTRUCTING_THE_FIELD
            )
            return if (type in allowedOnFreeHit) {
                ScoringResult.Success(Unit)
            } else {
                ScoringResult.Failure(
                    ScoringError.InvalidDismissalForDeliveryType(
                        attemptedType = type,
                        deliveryOutcome = outcome::class.simpleName ?: "Unknown",
                        isFreeHit = true
                    )
                )
            }
        }

        return when (outcome) {
            is DeliveryOutcome.Wide -> {
                val allowedOnWide = setOf(
                    WicketType.STUMPED,
                    WicketType.RUN_OUT,
                    WicketType.HIT_WICKET,
                    WicketType.OBSTRUCTING_THE_FIELD
                )
                if (type in allowedOnWide) ScoringResult.Success(Unit)
                else ScoringResult.Failure(
                    ScoringError.InvalidDismissalForDeliveryType(
                        attemptedType = type,
                        deliveryOutcome = "Wide",
                        isFreeHit = false
                    )
                )
            }
            is DeliveryOutcome.NoBall -> {
                val allowedOnNoBall = setOf(
                    WicketType.RUN_OUT,
                    WicketType.HIT_THE_BALL_TWICE,
                    WicketType.OBSTRUCTING_THE_FIELD
                )
                if (type in allowedOnNoBall) ScoringResult.Success(Unit)
                else ScoringResult.Failure(
                    ScoringError.InvalidDismissalForDeliveryType(
                        attemptedType = type,
                        deliveryOutcome = "NoBall",
                        isFreeHit = false
                    )
                )
            }
            is DeliveryOutcome.Dot,
            is DeliveryOutcome.Runs,
            is DeliveryOutcome.Bye,
            is DeliveryOutcome.LegBye,
            is DeliveryOutcome.Wicket -> {
                ScoringResult.Success(Unit)
            }
            is DeliveryOutcome.Penalty -> {
                ScoringResult.Failure(
                    ScoringError.InvalidDismissalForDeliveryType(
                        attemptedType = type,
                        deliveryOutcome = "Penalty",
                        isFreeHit = false
                    )
                )
            }
        }
    }

    fun processDismissal(
        state: InningsState,
        dismissal: DismissalDetails,
        outcome: DeliveryOutcome,
        rules: MatchRules,
        roster: TeamRoster,
        attribution: DeliveryAttribution,
        newCurrentRuns: Int,
        updatedOver: OverState,
        currentBowler: BowlerFigures
    ): DismissalOutcomeResult {
        val newWickets = state.wicketsFallen + 1
        val isBowlerWicket = isDismissalCreditedToBowler(dismissal.type)
        val attributedDismissal = dismissal.copy(
            bowlerId = dismissal.bowlerId ?: if (isBowlerWicket) state.currentBowlerId else null
        )

        val updatedFow = state.fallOfWickets + FallOfWicket(
            wicketNumber = newWickets,
            runsAtFall = newCurrentRuns,
            dismissedBatterId = dismissal.dismissedBatterId,
            overNumber = state.overState.overNumber,
            ballInOver = updatedOver.legalBallCount
        )

        val updatedCards = state.batterScorecards.toMutableMap()
        var currentStriker = state.currentStrikerId
        var currentNonStriker = state.currentNonStrikerId

        // Update dismissed batter card
        val dismissedCard = (updatedCards[dismissal.dismissedBatterId] ?: BatterScorecard(dismissal.dismissedBatterId)).let {
            if (dismissal.dismissedBatterId == currentStriker) {
                it.copy(
                    runsScored = it.runsScored + attribution.batterRunsAdded,
                    ballsFaced = it.ballsFaced + (if (attribution.isBallFaced) 1 else 0),
                    fours = it.fours + (if (attribution.batterRunsAdded == rules.fourBoundaryRuns) 1 else 0),
                    sixes = it.sixes + (if (attribution.batterRunsAdded == rules.sixBoundaryRuns) 1 else 0),
                    dismissal = attributedDismissal,
                    isNotOut = false
                )
            } else {
                it.copy(dismissal = attributedDismissal, isNotOut = false)
            }
        }
        updatedCards[dismissal.dismissedBatterId] = dismissedCard

        // Update not-out batter if striker faced ball but wasn't the one dismissed
        if (dismissal.dismissedBatterId != currentStriker) {
            val strikerCard = updatedCards[currentStriker] ?: BatterScorecard(currentStriker)
            updatedCards[currentStriker] = strikerCard.copy(
                runsScored = strikerCard.runsScored + attribution.batterRunsAdded,
                ballsFaced = strikerCard.ballsFaced + (if (attribution.isBallFaced) 1 else 0),
                fours = strikerCard.fours + (if (attribution.batterRunsAdded == rules.fourBoundaryRuns) 1 else 0),
                sixes = strikerCard.sixes + (if (attribution.batterRunsAdded == rules.sixBoundaryRuns) 1 else 0)
            )
        }

        // Update bowler figures
        val updatedBowler = currentBowler.copy(
            legalDeliveriesBowled = currentBowler.legalDeliveriesBowled + (if (attribution.isLegalBall) 1 else 0),
            runsConceded = currentBowler.runsConceded + attribution.bowlerRunsAdded,
            wicketsTaken = currentBowler.wicketsTaken + (if (isBowlerWicket) 1 else 0),
            dotBalls = currentBowler.dotBalls + (if (attribution.isLegalBall && attribution.bowlerRunsAdded == 0 && outcome is DeliveryOutcome.Dot) 1 else 0),
            widesConceded = currentBowler.widesConceded + (if (outcome is DeliveryOutcome.Wide) 1 else 0),
            noBallsConceded = currentBowler.noBallsConceded + (if (outcome is DeliveryOutcome.NoBall) 1 else 0)
        )

        // Complete current partnership
        val partnerRuns = state.currentPartnership.runs + attribution.teamRunsAdded
        val partnerBalls = state.currentPartnership.balls + (if (attribution.isLegalBall) 1 else 0)
        val updatedPartnership = state.currentPartnership.copy(runs = partnerRuns, balls = partnerBalls)
        val updatedCompletedPartnerships = state.completedPartnerships + updatedPartnership

        val survivorId = if (dismissal.dismissedBatterId == currentStriker) currentNonStriker else currentStriker
        val unavailableIds = updatedCards.filterValues { !it.isNotOut || !it.isRetired }.keys +
            setOf(currentStriker, currentNonStriker).filter { it.isNotEmpty() }
        val eligibleRemaining = roster.squad.filter { it !in unavailableIds }
        val effectiveAllOutWickets = if (rules.allowLastManStanding) rules.playersPerSide else rules.allOutWickets

        // Check All-Out
        if (newWickets >= effectiveAllOutWickets || (survivorId.isEmpty() && eligibleRemaining.isEmpty())) {
            return DismissalOutcomeResult(
                newWickets = newWickets,
                updatedCards = updatedCards,
                updatedBowler = updatedBowler,
                updatedFow = updatedFow,
                updatedCompletedPartnerships = updatedCompletedPartnerships,
                currentStriker = currentStriker,
                currentNonStriker = currentNonStriker,
                pendingAction = PendingAction.None,
                isInningsComplete = true,
                completionReason = InningsEndReason.ALL_OUT
            )
        }

        // Check if any eligible batter remains (or LMS continues with 1 batter)
        if (eligibleRemaining.isEmpty()) {
            if (rules.allowLastManStanding && survivorId.isNotEmpty()) {
                return DismissalOutcomeResult(
                    newWickets = newWickets,
                    updatedCards = updatedCards,
                    updatedBowler = updatedBowler,
                    updatedFow = updatedFow,
                    updatedCompletedPartnerships = updatedCompletedPartnerships,
                    currentStriker = survivorId,
                    currentNonStriker = "",
                    pendingAction = if (updatedOver.isOverComplete) PendingAction.BowlerSelectionRequired else PendingAction.None,
                    isInningsComplete = false,
                    completionReason = null
                )
            }
            return DismissalOutcomeResult(
                newWickets = newWickets,
                updatedCards = updatedCards,
                updatedBowler = updatedBowler,
                updatedFow = updatedFow,
                updatedCompletedPartnerships = updatedCompletedPartnerships,
                currentStriker = currentStriker,
                currentNonStriker = currentNonStriker,
                pendingAction = PendingAction.None,
                isInningsComplete = true,
                completionReason = InningsEndReason.NO_ELIGIBLE_BATTER_REMAINING
            )
        }

        val vacantEnd = when (dismissal.type) {
            WicketType.BOWLED,
            WicketType.CAUGHT,
            WicketType.LBW,
            WicketType.STUMPED,
            WicketType.HIT_WICKET,
            WicketType.OBSTRUCTING_THE_FIELD -> {
                currentStriker = ""
                PitchEnd.STRIKER_END
            }
            WicketType.RUN_OUT,
            WicketType.HIT_THE_BALL_TWICE -> {
                val survivorId = if (dismissal.dismissedBatterId == currentStriker) currentNonStriker else currentStriker
                val end = dismissal.dismissedAtEnd
                val survivorEnd = end.opposite()
                if (survivorEnd == PitchEnd.STRIKER_END) {
                    currentStriker = survivorId
                    currentNonStriker = ""
                } else {
                    currentStriker = ""
                    currentNonStriker = survivorId
                }
                end
            }
        }

        return DismissalOutcomeResult(
            newWickets = newWickets,
            updatedCards = updatedCards,
            updatedBowler = updatedBowler,
            updatedFow = updatedFow,
            updatedCompletedPartnerships = updatedCompletedPartnerships,
            currentStriker = currentStriker,
            currentNonStriker = currentNonStriker,
            pendingAction = PendingAction.NewBatterRequired(vacantEnd),
            isInningsComplete = false,
            completionReason = null
        )
    }
}
