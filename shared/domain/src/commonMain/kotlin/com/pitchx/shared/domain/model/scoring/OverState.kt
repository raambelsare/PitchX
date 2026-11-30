package com.pitchx.shared.domain.model.scoring

data class OverState(
    val overNumber: Int = 1,
    val rules: MatchRules = MatchRules.STANDARD_LEATHER_BALL,
    val deliveries: List<DeliveryOutcome> = emptyList(),
    val isNextBallFreeHit: Boolean = false
) {
    val legalBallCount: Int = deliveries.count { it.isLegalFor(rules) }

    val isOverComplete: Boolean = legalBallCount >= rules.ballsPerOver

    val totalRunsConceded: Int = deliveries.sumOf { it.runsConceded }

    val isMaiden: Boolean = isOverComplete && totalRunsConceded == 0

    val remainingLegalBalls: Int = (rules.ballsPerOver - legalBallCount).coerceAtLeast(0)

    fun recordDelivery(outcome: DeliveryOutcome): OverState {
        check(!isOverComplete) { "Cannot add delivery to already completed over $overNumber" }

        val willNextBeFreeHit = when {
            rules.hasFreeHitOnNoBall && outcome is DeliveryOutcome.NoBall -> true
            isNextBallFreeHit && !outcome.isLegalFor(rules) -> true
            else -> false
        }

        return copy(
            deliveries = deliveries + outcome,
            isNextBallFreeHit = willNextBeFreeHit
        )
    }
}

fun DeliveryOutcome.isLegalFor(rules: MatchRules): Boolean = when (this) {
    is DeliveryOutcome.Wide -> !rules.rebowlWide
    is DeliveryOutcome.NoBall -> !rules.rebowlNoBall
    else -> isLegal
}
