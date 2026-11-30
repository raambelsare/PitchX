package com.pitchx.shared.domain.engine.internal

import com.pitchx.shared.domain.model.scoring.DeliveryOutcome
import com.pitchx.shared.domain.model.scoring.MatchRules

internal data class DeliveryAttribution(
    val teamRunsAdded: Int,
    val batterRunsAdded: Int,
    val bowlerRunsAdded: Int,
    val isLegalBall: Boolean,
    val isBallFaced: Boolean,
    val widesAdded: Int = 0,
    val noBallsAdded: Int = 0,
    val byesAdded: Int = 0,
    val legByesAdded: Int = 0
)

internal object DeliveryRunsProcessor {
    fun calculateAttribution(
        outcome: DeliveryOutcome,
        rules: MatchRules = MatchRules.STANDARD_LEATHER_BALL
    ): DeliveryAttribution {
        return when (outcome) {
            is DeliveryOutcome.Dot -> DeliveryAttribution(
                teamRunsAdded = 0,
                batterRunsAdded = 0,
                bowlerRunsAdded = 0,
                isLegalBall = true,
                isBallFaced = true
            )
            is DeliveryOutcome.Runs -> DeliveryAttribution(
                teamRunsAdded = outcome.runs,
                batterRunsAdded = outcome.runs,
                bowlerRunsAdded = outcome.runs,
                isLegalBall = true,
                isBallFaced = true
            )
            is DeliveryOutcome.Wide -> {
                val totalWideRuns = outcome.penaltyRuns + outcome.byesOrOverthrows
                DeliveryAttribution(
                    teamRunsAdded = totalWideRuns,
                    batterRunsAdded = 0,
                    bowlerRunsAdded = totalWideRuns,
                    widesAdded = totalWideRuns,
                    isLegalBall = !rules.rebowlWide,
                    isBallFaced = false
                )
            }
            is DeliveryOutcome.NoBall -> {
                val totalNbRuns = outcome.penaltyRuns + outcome.runsOffBat + outcome.byesOrLegByes
                DeliveryAttribution(
                    teamRunsAdded = totalNbRuns,
                    batterRunsAdded = outcome.runsOffBat,
                    bowlerRunsAdded = outcome.penaltyRuns + outcome.runsOffBat,
                    noBallsAdded = outcome.penaltyRuns,
                    byesAdded = outcome.byesOrLegByes,
                    isLegalBall = !rules.rebowlNoBall,
                    isBallFaced = true
                )
            }
            is DeliveryOutcome.Bye -> DeliveryAttribution(
                teamRunsAdded = outcome.runs,
                batterRunsAdded = 0,
                bowlerRunsAdded = 0,
                byesAdded = outcome.runs,
                isLegalBall = true,
                isBallFaced = true
            )
            is DeliveryOutcome.LegBye -> DeliveryAttribution(
                teamRunsAdded = outcome.runs,
                batterRunsAdded = 0,
                bowlerRunsAdded = 0,
                legByesAdded = outcome.runs,
                isLegalBall = true,
                isBallFaced = true
            )
            is DeliveryOutcome.Wicket -> DeliveryAttribution(
                teamRunsAdded = outcome.runsOffBat,
                batterRunsAdded = outcome.runsOffBat,
                bowlerRunsAdded = outcome.runsOffBat,
                isLegalBall = true,
                isBallFaced = true
            )
            is DeliveryOutcome.Penalty -> DeliveryAttribution(
                teamRunsAdded = outcome.penaltyRuns,
                batterRunsAdded = 0,
                bowlerRunsAdded = outcome.penaltyRuns,
                isLegalBall = false,
                isBallFaced = false
            )
        }
    }
}
