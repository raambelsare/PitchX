package com.pitchx.shared.domain.model.scoring

enum class WicketType {
    BOWLED,
    CAUGHT,
    LBW,
    RUN_OUT,
    STUMPED,
    HIT_WICKET,
    HIT_THE_BALL_TWICE,
    OBSTRUCTING_THE_FIELD
}

sealed interface DeliveryOutcome {
    val runsConceded: Int
    val isLegal: Boolean

    data class Dot(val dummy: Unit = Unit) : DeliveryOutcome {
        override val runsConceded: Int = 0
        override val isLegal: Boolean = true
    }

    data class Runs(
        val runs: Int
    ) : DeliveryOutcome {
        init {
            require(runs >= 0) { "Runs cannot be negative" }
        }
        override val runsConceded: Int = runs
        override val isLegal: Boolean = true
    }

    data class Wide(
        val penaltyRuns: Int = 1,
        val byesOrOverthrows: Int = 0
    ) : DeliveryOutcome {
        init {
            require(penaltyRuns >= 0) { "Wide penalty runs cannot be negative" }
            require(byesOrOverthrows >= 0) { "Byes/overthrows cannot be negative" }
        }
        override val runsConceded: Int = penaltyRuns + byesOrOverthrows
        override val isLegal: Boolean = false
    }

    data class NoBall(
        val penaltyRuns: Int = 1,
        val runsOffBat: Int = 0,
        val byesOrLegByes: Int = 0
    ) : DeliveryOutcome {
        init {
            require(penaltyRuns >= 0) { "No-ball penalty runs cannot be negative" }
            require(runsOffBat >= 0) { "Runs off bat cannot be negative" }
            require(byesOrLegByes >= 0) { "Byes/leg byes cannot be negative" }
        }
        override val runsConceded: Int = penaltyRuns + runsOffBat
        override val isLegal: Boolean = false

        val totalTeamRuns: Int = penaltyRuns + runsOffBat + byesOrLegByes
    }

    data class Bye(
        val runs: Int
    ) : DeliveryOutcome {
        init {
            require(runs > 0) { "Byes must be greater than 0" }
        }
        override val runsConceded: Int = 0
        override val isLegal: Boolean = true
    }

    data class LegBye(
        val runs: Int
    ) : DeliveryOutcome {
        init {
            require(runs > 0) { "Leg byes must be greater than 0" }
        }
        override val runsConceded: Int = 0
        override val isLegal: Boolean = true
    }

    data class Wicket(
        val type: WicketType,
        val runsOffBat: Int = 0
    ) : DeliveryOutcome {
        init {
            require(runsOffBat >= 0) { "Runs off bat cannot be negative" }
        }
        override val runsConceded: Int = runsOffBat
        override val isLegal: Boolean = true
    }

    data class Penalty(val penaltyRuns: Int) : DeliveryOutcome {
        init {
            require(penaltyRuns > 0) { "Penalty runs must be positive" }
        }
        override val runsConceded: Int = penaltyRuns
        override val isLegal: Boolean = false
    }
}
