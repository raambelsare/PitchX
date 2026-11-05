package com.pitchx.shared.domain.model.scoring

data class OverState(
    val overNumber: Int = 1,
    val rules: MatchRules = MatchRules.STANDARD_LEATHER_BALL,
    val deliveries: List<DeliveryOutcome> = emptyList(),
    val isNextBallFreeHit: Boolean = false
) {
    val legalBallCount: Int = deliveries.count { it.isLegal }

    val isOverComplete: Boolean = legalBallCount >= rules.ballsPerOver

    val totalRunsConceded: Int = deliveries.sumOf { it.runsConceded }

    val isMaiden: Boolean = isOverComplete && totalRunsConceded == 0

    val remainingLegalBalls: Int = (rules.ballsPerOver - legalBallCount).coerceAtLeast(0)

    fun recordDelivery(outcome: DeliveryOutcome): OverState {
        check(!isOverComplete) { "Cannot add delivery to already completed over $overNumber" }

        val willNextBeFreeHit = when {
            rules.hasFreeHitOnNoBall && outcome is DeliveryOutcome.NoBall -> true
            // If currently on a free hit and ball is illegal (wide or another no-ball), free hit carries over
            isNextBallFreeHit && !outcome.isLegal -> true
            else -> false
        }

        return copy(
            deliveries = deliveries + outcome,
            isNextBallFreeHit = willNextBeFreeHit
        )
    }
}
