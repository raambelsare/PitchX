package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.*

object ScoringEngine {

    /**
     * Sourced from ICC Men's T20I Playing Conditions (May 2023), Clauses 21.18, 21.19.2, 22.1.2, 32-39
     * https://resources.pulse.icc-cricket.com/ICC/document/2023/11/02/b2d07572-c2e3-4638-b7eb-ba12a81878d6/ICC-Men-s-T20I-Playing-Conditions-May-2023.pdf
     */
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

    /**
     * Legality check for dismissal type given delivery outcome and free hit status
     */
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
                // On wide: stumped, run out, hit wicket, obstructing the field are valid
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
            is MatchEvent.BowlerSelected -> applyBowlerSelected(state, event, rules)
            is MatchEvent.NewBatter -> applyNewBatter(state, event, rules, battingTeamRoster)
            is MatchEvent.BatterRetired -> applyBatterRetired(state, event, rules, battingTeamRoster)
            is MatchEvent.Delivery -> applyDelivery(state, event, rules, battingTeamRoster)
            is MatchEvent.EventVoided -> ScoringResult.Failure(ScoringError.ReplayCorruption(event.sequenceNumber, "EventVoided cannot be applied directly in applyEvent"))
        }
    }

    fun initializeInnings(
        event: MatchEvent.InningsStarted,
        rules: MatchRules,
        previousInnings: InningsState? = null
    ): InningsState {
        val strikerCard = BatterScorecard(playerId = event.strikerId)
        val nonStrikerCard = BatterScorecard(playerId = event.nonStrikerId)
        val target = if (event.inningsNumber > 1 && previousInnings != null) previousInnings.currentRuns + 1 else null
        return InningsState(
            inningsNumber = event.inningsNumber,
            battingTeamId = event.battingTeamId,
            bowlingTeamId = event.bowlingTeamId,
            overState = OverState(overNumber = 1, rules = rules),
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

    private fun applyBowlerSelected(
        state: InningsState,
        event: MatchEvent.BowlerSelected,
        rules: MatchRules
    ): ScoringResult<InningsState> {
        if (state.pendingAction !is PendingAction.BowlerSelectionRequired) {
            if (state.overState.legalBallCount > 0 && !state.overState.isOverComplete) {
                // Over in progress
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

    private fun applyNewBatter(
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

        val updatedCards = state.batterScorecards + (event.batterId to BatterScorecard(playerId = event.batterId))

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

        // Check if over was completed on the dismissal ball
        val (finalStriker, finalNonStriker, finalPending) = if (state.overState.isOverComplete) {
            // Batters swap ends at the conclusion of the over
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

    private fun applyBatterRetired(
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

        val card = state.batterScorecards[event.batterId] ?: BatterScorecard(playerId = event.batterId)
        val updatedCard = card.copy(isNotOut = !event.isOut)
        val updatedCards = state.batterScorecards + (event.batterId to updatedCard)

        val nextWickets = if (event.isOut) state.wicketsFallen + 1 else state.wicketsFallen
        val isAllOut = nextWickets >= rules.allOutWickets

        if (isAllOut) {
            return ScoringResult.Success(
                state.copy(
                    wicketsFallen = nextWickets,
                    batterScorecards = updatedCards,
                    isInningsComplete = true,
                    completionReason = InningsEndReason.ALL_OUT,
                    pendingAction = PendingAction.None,
                    completedPartnerships = state.completedPartnerships + state.currentPartnership
                )
            )
        }

        // Check if there are any eligible batters remaining in the batting squad
        val battedOrBanned = updatedCards.keys
        val eligibleRemaining = roster.squad.filter { it !in battedOrBanned }
        if (eligibleRemaining.isEmpty()) {
            return ScoringResult.Success(
                state.copy(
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
                wicketsFallen = nextWickets,
                batterScorecards = updatedCards,
                pendingAction = PendingAction.NewBatterRequired(vacantEnd)
            )
        )
    }

    private fun applyDelivery(
        state: InningsState,
        event: MatchEvent.Delivery,
        rules: MatchRules,
        roster: TeamRoster
    ): ScoringResult<InningsState> {
        // Validation checks
        when (val pending = state.pendingAction) {
            is PendingAction.BowlerSelectionRequired -> return ScoringResult.Failure(ScoringError.BowlerSelectionRequired)
            is PendingAction.NewBatterRequired -> return ScoringResult.Failure(ScoringError.NewBatterRequired)
            is PendingAction.None -> Unit
        }

        val bowlerId = state.currentBowlerId ?: return ScoringResult.Failure(ScoringError.BowlerSelectionRequired)
        val outcome = event.outcome
        val runsRan = event.runsRan

        // RunsRan validation
        if (runsRan < 0) return ScoringResult.Failure(ScoringError.InvalidRunCount("runsRan cannot be negative"))

        if (event.dismissal != null) {
            val d = event.dismissal
            val legalityCheck = validateDismissalLegality(d.type, outcome, state.isFreeHitActive)
            if (legalityCheck is ScoringResult.Failure) return ScoringResult.Failure(legalityCheck.error)

            val isStrikerDismissed = d.dismissedBatterId == state.currentStrikerId
            val isNonStrikerDismissed = d.dismissedBatterId == state.currentNonStrikerId
            if (!isStrikerDismissed && !isNonStrikerDismissed) {
                return ScoringResult.Failure(ScoringError.BatterNotInBattingTeam(d.dismissedBatterId, state.battingTeamId))
            }
        }

        // Attribution Breakdown
        var teamRunsAdded = 0
        var batterRunsAdded = 0
        var bowlerRunsAdded = 0
        var isLegalBall = false
        var isBallFaced = false

        var widesAdded = 0
        var noBallsAdded = 0
        var byesAdded = 0
        var legByesAdded = 0

        when (outcome) {
            is DeliveryOutcome.Dot -> {
                teamRunsAdded = 0
                batterRunsAdded = 0
                bowlerRunsAdded = 0
                isLegalBall = true
                isBallFaced = true
            }
            is DeliveryOutcome.Runs -> {
                teamRunsAdded = outcome.runs
                batterRunsAdded = outcome.runs
                bowlerRunsAdded = outcome.runs
                isLegalBall = true
                isBallFaced = true
            }
            is DeliveryOutcome.Wide -> {
                val totalWideRuns = outcome.penaltyRuns + outcome.byesOrOverthrows
                teamRunsAdded = totalWideRuns
                batterRunsAdded = 0
                bowlerRunsAdded = totalWideRuns
                widesAdded = totalWideRuns
                isLegalBall = false
                isBallFaced = false
            }
            is DeliveryOutcome.NoBall -> {
                val totalNbRuns = outcome.penaltyRuns + outcome.runsOffBat + outcome.byesOrLegByes
                teamRunsAdded = totalNbRuns
                batterRunsAdded = outcome.runsOffBat
                bowlerRunsAdded = outcome.penaltyRuns + outcome.runsOffBat
                noBallsAdded = outcome.penaltyRuns
                byesAdded = outcome.byesOrLegByes // tracked in byes or legByes
                isLegalBall = false
                isBallFaced = true
            }
            is DeliveryOutcome.Bye -> {
                teamRunsAdded = outcome.runs
                batterRunsAdded = 0
                bowlerRunsAdded = 0
                byesAdded = outcome.runs
                isLegalBall = true
                isBallFaced = true
            }
            is DeliveryOutcome.LegBye -> {
                teamRunsAdded = outcome.runs
                batterRunsAdded = 0
                bowlerRunsAdded = 0
                legByesAdded = outcome.runs
                isLegalBall = true
                isBallFaced = true
            }
            is DeliveryOutcome.Wicket -> {
                teamRunsAdded = outcome.runsOffBat
                batterRunsAdded = outcome.runsOffBat
                bowlerRunsAdded = outcome.runsOffBat
                isLegalBall = true
                isBallFaced = true
            }
            is DeliveryOutcome.Penalty -> {
                teamRunsAdded = outcome.penaltyRuns
                batterRunsAdded = 0
                bowlerRunsAdded = outcome.penaltyRuns
                isLegalBall = false
                isBallFaced = false
            }
        }

        val newCurrentRuns = state.currentRuns + teamRunsAdded

        // Free Hit transition logic
        val nextFreeHitState = when {
            rules.hasFreeHitOnNoBall && outcome is DeliveryOutcome.NoBall -> true
            state.isFreeHitActive && !outcome.isLegal -> true
            state.isFreeHitActive && outcome.isLegal -> false
            else -> false
        }

        // Update OverState
        val updatedOver = state.overState.recordDelivery(outcome)

        // Target reached check mid-over (e.g. 2nd innings)
        if (state.targetRuns != null && newCurrentRuns >= state.targetRuns) {
            val updatedStrikerCard = updateBatterScorecard(
                state.batterScorecards[state.currentStrikerId] ?: BatterScorecard(state.currentStrikerId),
                batterRunsAdded,
                isBallFaced,
                rules
            )
            val updatedBowlerFig = updateBowlerFigure(
                state.bowlerFigures[bowlerId] ?: BowlerFigures(bowlerId),
                bowlerRunsAdded,
                isLegalBall,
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
                        wides = state.extras.wides + widesAdded,
                        noBalls = state.extras.noBalls + noBallsAdded,
                        byes = state.extras.byes + byesAdded,
                        legByes = state.extras.legByes + legByesAdded
                    )
                )
            )
        }

        // Dismissal Handling
        var newWickets = state.wicketsFallen
        var pendingAfterDelivery: PendingAction = PendingAction.None
        val updatedCards = state.batterScorecards.toMutableMap()
        var updatedBowler = state.bowlerFigures[bowlerId] ?: BowlerFigures(bowlerId)
        val updatedFow = state.fallOfWickets.toMutableList()

        var currentStriker = state.currentStrikerId
        var currentNonStriker = state.currentNonStrikerId

        // Update partnership
        val partnerRuns = state.currentPartnership.runs + teamRunsAdded
        val partnerBalls = state.currentPartnership.balls + (if (isLegalBall) 1 else 0)
        var updatedPartnership = state.currentPartnership.copy(runs = partnerRuns, balls = partnerBalls)
        var updatedCompletedPartnerships = state.completedPartnerships

        if (event.dismissal != null) {
            val d = event.dismissal
            newWickets += 1
            val isBowlerWicket = isDismissalCreditedToBowler(d.type)

            updatedFow.add(
                FallOfWicket(
                    wicketNumber = newWickets,
                    runsAtFall = newCurrentRuns,
                    dismissedBatterId = d.dismissedBatterId,
                    overNumber = state.overState.overNumber,
                    ballInOver = updatedOver.legalBallCount
                )
            )

            // Update dismissed batter card
            val dismissedCard = (updatedCards[d.dismissedBatterId] ?: BatterScorecard(d.dismissedBatterId)).let {
                if (d.dismissedBatterId == currentStriker) {
                    it.copy(
                        runsScored = it.runsScored + batterRunsAdded,
                        ballsFaced = it.ballsFaced + (if (isBallFaced) 1 else 0),
                        fours = it.fours + (if (batterRunsAdded == rules.fourBoundaryRuns) 1 else 0),
                        sixes = it.sixes + (if (batterRunsAdded == rules.sixBoundaryRuns) 1 else 0),
                        dismissal = d,
                        isNotOut = false
                    )
                } else {
                    it.copy(dismissal = d, isNotOut = false)
                }
            }
            updatedCards[d.dismissedBatterId] = dismissedCard

            // Update not-out batter if striker faced ball but wasn't the one dismissed (e.g. non-striker run out)
            if (d.dismissedBatterId != currentStriker) {
                val strikerCard = updatedCards[currentStriker] ?: BatterScorecard(currentStriker)
                updatedCards[currentStriker] = strikerCard.copy(
                    runsScored = strikerCard.runsScored + batterRunsAdded,
                    ballsFaced = strikerCard.ballsFaced + (if (isBallFaced) 1 else 0),
                    fours = strikerCard.fours + (if (batterRunsAdded == rules.fourBoundaryRuns) 1 else 0),
                    sixes = strikerCard.sixes + (if (batterRunsAdded == rules.sixBoundaryRuns) 1 else 0)
                )
            }

            // Update bowler figures
            updatedBowler = updateBowlerFigure(
                updatedBowler,
                bowlerRunsAdded,
                isLegalBall,
                isBowlerWicket,
                outcome
            )

            // Complete current partnership
            updatedCompletedPartnerships = updatedCompletedPartnerships + updatedPartnership

            // Check All-Out
            if (newWickets >= rules.allOutWickets) {
                return ScoringResult.Success(
                    state.copy(
                        currentRuns = newCurrentRuns,
                        wicketsFallen = newWickets,
                        overState = updatedOver,
                        isInningsComplete = true,
                        completionReason = InningsEndReason.ALL_OUT,
                        pendingAction = PendingAction.None,
                        batterScorecards = updatedCards,
                        bowlerFigures = state.bowlerFigures + (bowlerId to updatedBowler),
                        extras = state.extras.copy(
                            wides = state.extras.wides + widesAdded,
                            noBalls = state.extras.noBalls + noBallsAdded,
                            byes = state.extras.byes + byesAdded,
                            legByes = state.extras.legByes + legByesAdded
                        ),
                        fallOfWickets = updatedFow,
                        completedPartnerships = updatedCompletedPartnerships
                    )
                )
            }

            // Check if any eligible batter remains
            val battedOrBanned = updatedCards.keys
            val eligibleRemaining = roster.squad.filter { it !in battedOrBanned }
            if (eligibleRemaining.isEmpty()) {
                return ScoringResult.Success(
                    state.copy(
                        currentRuns = newCurrentRuns,
                        wicketsFallen = newWickets,
                        overState = updatedOver,
                        isInningsComplete = true,
                        completionReason = InningsEndReason.NO_ELIGIBLE_BATTER_REMAINING,
                        pendingAction = PendingAction.None,
                        batterScorecards = updatedCards,
                        bowlerFigures = state.bowlerFigures + (bowlerId to updatedBowler),
                        extras = state.extras.copy(
                            wides = state.extras.wides + widesAdded,
                            noBalls = state.extras.noBalls + noBallsAdded,
                            byes = state.extras.byes + byesAdded,
                            legByes = state.extras.legByes + legByesAdded
                        ),
                        fallOfWickets = updatedFow,
                        completedPartnerships = updatedCompletedPartnerships
                    )
                )
            }

            // Determine vacant end and surviving batter position
            // Under ICC 18.11 / MCC 18.11:
            // For Bowled, Caught, LBW, Stumped, Hit Wicket -> not-out batter returns to original end.
            // Striker is dismissed, so vacant end is STRIKER_END.
            val vacantEnd: PitchEnd
            when (d.type) {
                WicketType.BOWLED,
                WicketType.CAUGHT,
                WicketType.LBW,
                WicketType.STUMPED,
                WicketType.HIT_WICKET,
                WicketType.OBSTRUCTING_THE_FIELD -> {
                    // Striker is dismissed (or obstruction preventing a catch / at striker end).
                    // Not-out batter remains at / returns to their original end (NON_STRIKER_END).
                    // The incoming new batter enters at STRIKER_END.
                    vacantEnd = PitchEnd.STRIKER_END
                    currentStriker = ""
                }
                WicketType.RUN_OUT,
                WicketType.HIT_THE_BALL_TWICE -> {
                    // Batter out is at d.dismissedAtEnd (the broken end).
                    // Rule: The broken end decides placement.
                    // The survivor is placed at the opposite end.
                    // The new batter takes the broken end.
                    vacantEnd = d.dismissedAtEnd
                    val survivorId = if (d.dismissedBatterId == currentStriker) currentNonStriker else currentStriker
                    val survivorEnd = vacantEnd.opposite()
                    if (survivorEnd == PitchEnd.STRIKER_END) {
                        currentStriker = survivorId
                        currentNonStriker = ""
                    } else {
                        currentStriker = ""
                        currentNonStriker = survivorId
                    }
                }
            }

            pendingAfterDelivery = PendingAction.NewBatterRequired(vacantEnd)

        } else {
            // No Wicket: update striker card
            val strikerCard = updatedCards[currentStriker] ?: BatterScorecard(currentStriker)
            updatedCards[currentStriker] = strikerCard.copy(
                runsScored = strikerCard.runsScored + batterRunsAdded,
                ballsFaced = strikerCard.ballsFaced + (if (isBallFaced) 1 else 0),
                fours = strikerCard.fours + (if (batterRunsAdded == rules.fourBoundaryRuns) 1 else 0),
                sixes = strikerCard.sixes + (if (batterRunsAdded == rules.sixBoundaryRuns) 1 else 0)
            )

            // Update bowler figures
            updatedBowler = updateBowlerFigure(
                updatedBowler,
                bowlerRunsAdded,
                isLegalBall,
                false,
                outcome
            )

            // Strike rotation based on physical runs ran
            if (runsRan % 2 != 0) {
                val temp = currentStriker
                currentStriker = currentNonStriker
                currentNonStriker = temp
            }

            // End of over check
            if (updatedOver.isOverComplete) {
                // Swap ends at over completion
                val temp = currentStriker
                currentStriker = currentNonStriker
                currentNonStriker = temp
                pendingAfterDelivery = PendingAction.BowlerSelectionRequired
            }
        }

        // Innings over completion check
        val isInningsMaxOvers = updatedOver.isOverComplete && updatedOver.overNumber >= rules.maxOvers
        val finalCompletion = if (isInningsMaxOvers) InningsEndReason.MAX_OVERS_REACHED else null

        val newCurrentOverRunsConceded = state.currentOverRunsConceded + bowlerRunsAdded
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
                isInningsComplete = isInningsMaxOvers,
                completionReason = finalCompletion,
                pendingAction = if (isInningsMaxOvers) PendingAction.None else pendingAfterDelivery,
                batterScorecards = updatedCards,
                bowlerFigures = state.bowlerFigures + (bowlerId to updatedBowler),
                extras = state.extras.copy(
                    wides = state.extras.wides + widesAdded,
                    noBalls = state.extras.noBalls + noBallsAdded,
                    byes = state.extras.byes + byesAdded,
                    legByes = state.extras.legByes + legByesAdded
                ),
                fallOfWickets = updatedFow,
                currentOverRunsConceded = if (updatedOver.isOverComplete) 0 else newCurrentOverRunsConceded,
                currentPartnership = updatedPartnership,
                completedPartnerships = updatedCompletedPartnerships
            )
        )
    }

    private fun updateBatterScorecard(
        card: BatterScorecard,
        runsScored: Int,
        isBallFaced: Boolean,
        rules: MatchRules
    ): BatterScorecard {
        return card.copy(
            runsScored = card.runsScored + runsScored,
            ballsFaced = card.ballsFaced + (if (isBallFaced) 1 else 0),
            fours = card.fours + (if (runsScored == rules.fourBoundaryRuns) 1 else 0),
            sixes = card.sixes + (if (runsScored == rules.sixBoundaryRuns) 1 else 0)
        )
    }

    private fun updateBowlerFigure(
        figure: BowlerFigures,
        runsConceded: Int,
        isLegalBall: Boolean,
        isWicket: Boolean,
        outcome: DeliveryOutcome
    ): BowlerFigures {
        return figure.copy(
            legalDeliveriesBowled = figure.legalDeliveriesBowled + (if (isLegalBall) 1 else 0),
            runsConceded = figure.runsConceded + runsConceded,
            wicketsTaken = figure.wicketsTaken + (if (isWicket) 1 else 0),
            dotBalls = figure.dotBalls + (if (isLegalBall && runsConceded == 0 && outcome is DeliveryOutcome.Dot) 1 else 0),
            widesConceded = figure.widesConceded + (if (outcome is DeliveryOutcome.Wide) 1 else 0),
            noBallsConceded = figure.noBallsConceded + (if (outcome is DeliveryOutcome.NoBall) 1 else 0)
        )
    }

    /**
     * Derives InningsState from an initial InningsStarted event and a list of MatchEvents,
     * skipping voided events.
     */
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

    /**
     * Compute undo target event IDs:
     * - If last event is BowlerSelected, void it.
     * - If last event is NewBatter, void it.
     * - If last event is Delivery, void it AND any subsequent dependent NewBatter or BowlerSelected events.
     */
    fun computeEventsToVoidForUndo(events: List<MatchEvent>): List<String> {
        val voidedIds = events.filterIsInstance<MatchEvent.EventVoided>().map { it.targetEventId }.toSet()
        val activeEvents = events.filterNot { it.id in voidedIds || it is MatchEvent.EventVoided }

        val lastEvent = activeEvents.lastOrNull() ?: return emptyList()

        return when (lastEvent) {
            is MatchEvent.InningsStarted -> emptyList() // Cannot undo start of innings
            is MatchEvent.BowlerSelected -> listOf(lastEvent.id)
            is MatchEvent.NewBatter -> listOf(lastEvent.id)
            is MatchEvent.BatterRetired -> listOf(lastEvent.id)
            is MatchEvent.Delivery -> {
                // If last active event was Delivery, void it
                listOf(lastEvent.id)
            }
            is MatchEvent.EventVoided -> emptyList()
        }
    }

    /**
     * Match level result derivation from completed innings
     */
    fun deriveMatchResult(matchState: MatchState): MatchResult? {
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
                val wicketsRemaining = (innings2.batterScorecards.size.coerceAtLeast(11) - 1) - innings2.wicketsFallen
                val ballsBowled = (innings2.overState.overNumber - 1) * innings2.overState.rules.ballsPerOver + innings2.overState.legalBallCount
                val ballsRemaining = (innings2.overState.rules.maxOvers * innings2.overState.rules.ballsPerOver) - ballsBowled
                MatchResult.WinByWickets(chasingTeamId, wicketsRemaining.coerceAtLeast(1), ballsRemaining.coerceAtLeast(0))
            }
            innings2.currentRuns == target - 1 -> {
                MatchResult.Tie
            }
            else -> {
                val margin = (target - 1) - innings2.currentRuns
                MatchResult.WinByRuns(defendingTeamId, margin)
            }
        }
    }
}
