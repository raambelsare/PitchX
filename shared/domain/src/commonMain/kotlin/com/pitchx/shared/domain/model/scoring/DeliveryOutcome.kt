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
    val isFreeHitDelivery: Boolean get() = false

    data class Dot(override val isFreeHitDelivery: Boolean = false) : DeliveryOutcome {
        override val runsConceded: Int = 0
        override val isLegal: Boolean = true
    }

    data class Runs(
        val runs: Int,
        override val isFreeHitDelivery: Boolean = false
    ) : DeliveryOutcome {
        init {
            require(runs >= 0) { "Runs cannot be negative" }
        }
        override val runsConceded: Int = runs
        override val isLegal: Boolean = true
    }

    data class Wide(
        val penaltyRuns: Int = 1,
        val byesOrOverthrows: Int = 0,
        override val isFreeHitDelivery: Boolean = false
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
        val byesOrLegByes: Int = 0,
        override val isFreeHitDelivery: Boolean = false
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
        val runs: Int,
        override val isFreeHitDelivery: Boolean = false
    ) : DeliveryOutcome {
        init {
            require(runs > 0) { "Byes must be greater than 0" }
        }
        override val runsConceded: Int = 0
        override val isLegal: Boolean = true
    }

    data class LegBye(
        val runs: Int,
        override val isFreeHitDelivery: Boolean = false
    ) : DeliveryOutcome {
        init {
            require(runs > 0) { "Leg byes must be greater than 0" }
        }
        override val runsConceded: Int = 0
        override val isLegal: Boolean = true
    }

    data class Wicket(
        val type: WicketType,
        val runsOffBat: Int = 0,
        override val isFreeHitDelivery: Boolean = false
    ) : DeliveryOutcome {
        init {
            require(runsOffBat >= 0) { "Runs off bat cannot be negative" }
            if (isFreeHitDelivery) {
                // Free Hit dismissal restrictions:
                // Sourced from ICC Men's Standard T20I Playing Conditions (May 2023), Clauses 21.19 & 21.18:
                // https://resources.pulse.icc-cricket.com/ICC/document/2023/11/02/b2d07572-c2e3-4638-b7eb-ba12a81878d6/ICC-Men-s-T20I-Playing-Conditions-May-2023.pdf
                // Clause 21.19.1: "The delivery following a No ball shall be a free hit for whichever batter is facing it...
                // For any free hit, the striker can only be dismissed under the circumstances that apply for a No ball, even if the delivery for the free hit is called Wide."
                // Clause 21.18: Dismissal during a No ball is restricted to Run out, Hit the ball twice, or Obstructing the field.
                // Bowled, Caught, LBW, Stumped, and Hit Wicket are strictly blocked.
                val allowedOnFreeHit = setOf(
                    WicketType.RUN_OUT,
                    WicketType.OBSTRUCTING_THE_FIELD,
                    WicketType.HIT_THE_BALL_TWICE
                )
                require(type in allowedOnFreeHit) {
                    "Dismissal '$type' is not permitted on a Free Hit delivery. Only Run Out, Obstructing the Field, and Hit the Ball Twice are allowed."
                }
            }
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
