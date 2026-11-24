package com.pitchx.shared.domain.engine.internal

import com.pitchx.shared.domain.model.scoring.*

internal object EngineStateUpdaters {

    fun updateBatterScorecard(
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

    fun updateBowlerFigure(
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
}
