package com.pitchx.shared.domain.model.scoring

data class MatchRules(
    val ballsPerOver: Int = 6,
    val maxOvers: Int = 20,
    val playersPerSide: Int = 11,
    val allOutWickets: Int = playersPerSide - 1,
    val maxOversPerBowler: Int? = 4,
    val widePenaltyRuns: Int = 1,
    val noBallPenaltyRuns: Int = 1,
    val hasFreeHitOnNoBall: Boolean = true,
    val fourBoundaryRuns: Int = 4,
    val sixBoundaryRuns: Int = 6,
    val allowLastManStanding: Boolean = false,
    val runsDeductedOnWicket: Int = 0,
    val rebowlWide: Boolean = true,
    val rebowlNoBall: Boolean = true,
    val preset: MatchPreset? = null
) {
    init {
        require(ballsPerOver > 0) { "Balls per over must be positive" }
        require(maxOvers > 0) { "Max overs must be positive" }
        require(playersPerSide >= 2) { "Players per side must be at least 2" }
        require(allOutWickets in 1..playersPerSide) { "All out wickets must be between 1 and playersPerSide" }
        require(widePenaltyRuns >= 0) { "Wide penalty runs cannot be negative" }
        require(noBallPenaltyRuns >= 0) { "No-ball penalty runs cannot be negative" }
        require(fourBoundaryRuns > 0) { "Four boundary runs must be positive" }
        require(sixBoundaryRuns > fourBoundaryRuns) { "Six boundary runs must be greater than four boundary runs" }
        require(runsDeductedOnWicket >= 0) { "Runs deducted on wicket cannot be negative" }
    }

    fun forSuperOver(): MatchRules = copy(
        maxOvers = 1,
        allOutWickets = 2.coerceAtMost(playersPerSide),
        maxOversPerBowler = 1
    )

    fun resolvedPreset(): MatchPreset = preset ?: when {
        allowLastManStanding || ballsPerOver == 5 || runsDeductedOnWicket > 0 -> MatchPreset.BOX
        maxOvers == 10 && !hasFreeHitOnNoBall -> MatchPreset.TENNIS
        else -> MatchPreset.LEATHER
    }

    companion object {
        val STANDARD_LEATHER_BALL = MatchRules(
            ballsPerOver = 6,
            maxOvers = 20,
            playersPerSide = 11,
            allOutWickets = 10,
            maxOversPerBowler = 4,
            widePenaltyRuns = 1,
            noBallPenaltyRuns = 1,
            hasFreeHitOnNoBall = true,
            fourBoundaryRuns = 4,
            sixBoundaryRuns = 6
        )
        val TENNIS_BALL = MatchRules(
            ballsPerOver = 6,
            maxOvers = 10,
            playersPerSide = 11,
            allOutWickets = 10,
            maxOversPerBowler = 2,
            widePenaltyRuns = 1,
            noBallPenaltyRuns = 1,
            hasFreeHitOnNoBall = true,
            fourBoundaryRuns = 4,
            sixBoundaryRuns = 6
        )
        val BOX_CRICKET_5_BALLS = MatchRules(
            ballsPerOver = 5,
            maxOvers = 5,
            playersPerSide = 6,
            allOutWickets = 5,
            maxOversPerBowler = 2,
            widePenaltyRuns = 2,
            noBallPenaltyRuns = 2,
            hasFreeHitOnNoBall = false,
            fourBoundaryRuns = 4,
            sixBoundaryRuns = 6,
            allowLastManStanding = true
        )
        val BOX_CRICKET_8_BALLS = MatchRules(
            ballsPerOver = 8,
            maxOvers = 8,
            playersPerSide = 8,
            allOutWickets = 7,
            maxOversPerBowler = 2,
            widePenaltyRuns = 1,
            noBallPenaltyRuns = 1,
            hasFreeHitOnNoBall = false,
            fourBoundaryRuns = 4,
            sixBoundaryRuns = 6,
            allowLastManStanding = true
        )
    }
}
