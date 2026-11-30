package com.pitchx.shared.domain.model.scoring

enum class InningsEndReason {
    ALL_OUT,
    NO_ELIGIBLE_BATTER_REMAINING,
    MAX_OVERS_REACHED,
    TARGET_ACHIEVED
}

sealed interface PendingAction {
    data object None : PendingAction
    data object BowlerSelectionRequired : PendingAction
    data class NewBatterRequired(val vacantEnd: PitchEnd) : PendingAction
}

data class BatterScorecard(
    val playerId: String,
    val runsScored: Int = 0,
    val ballsFaced: Int = 0,
    val fours: Int = 0,
    val sixes: Int = 0,
    val dismissal: DismissalDetails? = null,
    val isNotOut: Boolean = true,
    val isRetired: Boolean = false
) {
    val strikeRate: Double
        get() = if (ballsFaced > 0) (runsScored.toDouble() / ballsFaced) * 100.0 else 0.0
}

data class BowlerFigures(
    val playerId: String,
    val legalDeliveriesBowled: Int = 0,
    val maidens: Int = 0,
    val runsConceded: Int = 0,
    val wicketsTaken: Int = 0,
    val dotBalls: Int = 0,
    val widesConceded: Int = 0,
    val noBallsConceded: Int = 0
) {
    fun oversBowledString(ballsPerOver: Int = 6): String {
        val completed = legalDeliveriesBowled / ballsPerOver
        val remainder = legalDeliveriesBowled % ballsPerOver
        return "$completed.$remainder"
    }

    val oversBowledString: String
        get() = oversBowledString(6)

    fun economyRate(ballsPerOver: Int = 6): Double {
        if (legalDeliveriesBowled == 0) return 0.0
        val overs = legalDeliveriesBowled / ballsPerOver.toDouble()
        return runsConceded / overs
    }

    val economyRate: Double
        get() = economyRate(6)
}

data class ExtrasBreakdown(
    val wides: Int = 0,
    val noBalls: Int = 0,
    val byes: Int = 0,
    val legByes: Int = 0
) {
    val totalExtras: Int get() = wides + noBalls + byes + legByes
}

data class FallOfWicket(
    val wicketNumber: Int,
    val runsAtFall: Int,
    val dismissedBatterId: String,
    val overNumber: Int,
    val ballInOver: Int
)

data class Partnership(
    val batter1Id: String,
    val batter2Id: String,
    val runs: Int,
    val balls: Int
)

data class InningsState(
    val inningsNumber: Int,
    val battingTeamId: String,
    val bowlingTeamId: String,
    val currentRuns: Int = 0,
    val wicketsFallen: Int = 0,
    val overState: OverState,
    val currentStrikerId: String,
    val currentNonStrikerId: String,
    val currentBowlerId: String? = null,
    val previousBowlerId: String? = null,
    val isFreeHitActive: Boolean = false,
    val isInningsComplete: Boolean = false,
    val completionReason: InningsEndReason? = null,
    val targetRuns: Int? = null,
    val pendingAction: PendingAction = PendingAction.None,
    val batterScorecards: Map<String, BatterScorecard> = emptyMap(),
    val bowlerFigures: Map<String, BowlerFigures> = emptyMap(),
    val extras: ExtrasBreakdown = ExtrasBreakdown(),
    val fallOfWickets: List<FallOfWicket> = emptyList(),
    val currentOverRunsConceded: Int = 0,
    val currentPartnership: Partnership = Partnership("", "", 0, 0),
    val completedPartnerships: List<Partnership> = emptyList()
) {
    val totalLegalDeliveries: Int
        get() = (overState.overNumber - 1) * overState.rules.ballsPerOver + overState.legalBallCount

    val oversFormatted: String
        get() {
            val completedOvers = totalLegalDeliveries / overState.rules.ballsPerOver
            val remainderBalls = totalLegalDeliveries % overState.rules.ballsPerOver
            return "$completedOvers.$remainderBalls"
        }

    val currentRunRate: Double
        get() {
            if (totalLegalDeliveries == 0) return 0.0
            val overs = totalLegalDeliveries / overState.rules.ballsPerOver.toDouble()
            return currentRuns / overs
        }

    val requiredRunRate: Double?
        get() {
            val target = targetRuns ?: return null
            val runsNeeded = (target - currentRuns).coerceAtLeast(0)
            val totalMatchBalls = overState.rules.maxOvers * overState.rules.ballsPerOver
            val ballsRemaining = (totalMatchBalls - totalLegalDeliveries).coerceAtLeast(0)
            if (ballsRemaining == 0) return if (runsNeeded == 0) 0.0 else Double.POSITIVE_INFINITY
            val oversRemaining = ballsRemaining / overState.rules.ballsPerOver.toDouble()
            return runsNeeded / oversRemaining
        }
}
