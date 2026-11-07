package com.pitchx.shared.domain.model.scoring

/**
 * Encapsulates the ongoing state of an innings or match segment that carries over
 * across over boundaries and bowler changes.
 */
data class InningsScoringState(
    val rules: MatchRules = MatchRules.STANDARD_LEATHER_BALL,
    val completedOvers: List<OverState> = emptyList(),
    val currentOver: OverState = OverState(overNumber = 1, rules = rules),
    val isFreeHitActive: Boolean = false
) {
    val totalRuns: Int = completedOvers.sumOf { it.totalRunsConceded } + currentOver.totalRunsConceded
    val totalLegalBalls: Int = completedOvers.sumOf { it.legalBallCount } + currentOver.legalBallCount

    /**
     * Records a delivery in the innings.
     * Free-hit state carries across over boundaries and bowler changes until a legal delivery is bowled.
     */
    fun recordDelivery(outcome: DeliveryOutcome): InningsScoringState {
        // Enforce whether this delivery was bowled under free hit conditions
        val updatedCurrentOver = currentOver.recordDelivery(outcome)

        val nextFreeHitState = when {
            rules.hasFreeHitOnNoBall && outcome is DeliveryOutcome.NoBall -> true
            isFreeHitActive && !outcome.isLegal -> true // Illegal delivery (wide, no ball) preserves free hit
            isFreeHitActive && outcome.isLegal -> false // Legal delivery consumes free hit
            else -> false
        }

        return if (updatedCurrentOver.isOverComplete) {
            // Over has completed. Carry forward the free hit state into the next over!
            copy(
                completedOvers = completedOvers + updatedCurrentOver,
                currentOver = OverState(
                    overNumber = updatedCurrentOver.overNumber + 1,
                    rules = rules,
                    isNextBallFreeHit = nextFreeHitState
                ),
                isFreeHitActive = nextFreeHitState
            )
        } else {
            copy(
                currentOver = updatedCurrentOver.copy(isNextBallFreeHit = nextFreeHitState),
                isFreeHitActive = nextFreeHitState
            )
        }
    }
}
