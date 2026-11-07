package com.pitchx.shared.domain.model.scoring

data class MatchRules(
    val ballsPerOver: Int = 6,
    val widePenaltyRuns: Int = 1,
    val noBallPenaltyRuns: Int = 1,
    val hasFreeHitOnNoBall: Boolean = true
) {
    init {
        require(ballsPerOver > 0) { "Balls per over must be positive" }
        require(widePenaltyRuns >= 0) { "Wide penalty runs cannot be negative" }
        require(noBallPenaltyRuns >= 0) { "No-ball penalty runs cannot be negative" }
    }

    companion object {
        val STANDARD_LEATHER_BALL = MatchRules(
            ballsPerOver = 6,
            widePenaltyRuns = 1,
            noBallPenaltyRuns = 1,
            hasFreeHitOnNoBall = true
        )
        val TENNIS_BALL = MatchRules(
            ballsPerOver = 6,
            widePenaltyRuns = 1,
            noBallPenaltyRuns = 1,
            hasFreeHitOnNoBall = true
        )
        val BOX_CRICKET_5_BALLS = MatchRules(
            ballsPerOver = 5,
            widePenaltyRuns = 2,
            noBallPenaltyRuns = 2,
            hasFreeHitOnNoBall = false
        )
        val BOX_CRICKET_8_BALLS = MatchRules(
            ballsPerOver = 8,
            widePenaltyRuns = 1,
            noBallPenaltyRuns = 1,
            hasFreeHitOnNoBall = false
        )
    }
}

