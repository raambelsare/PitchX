package com.pitchx.shared.domain.model.scoring

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InningsDerivedStatsTest {

    @Test
    fun strikeRateCalculation_zeroBallsFaced_returnsZero() {
        val card = BatterScorecard(playerId = "b1", runsScored = 0, ballsFaced = 0)
        assertEquals(0.0, card.strikeRate)
    }

    @Test
    fun strikeRateCalculation_fiftyOffTwentyBalls_returnsTwoFifty() {
        val card = BatterScorecard(playerId = "b1", runsScored = 50, ballsFaced = 20)
        assertEquals(250.0, card.strikeRate)
    }

    @Test
    fun economyRateCalculation_zeroDeliveries_returnsZero() {
        val fig = BowlerFigures(playerId = "bw1", legalDeliveriesBowled = 0, runsConceded = 0)
        assertEquals(0.0, fig.economyRate)
    }

    @Test
    fun economyRateCalculation_twelveRunsInTwelveBalls_returnsSix() {
        val fig = BowlerFigures(playerId = "bw1", legalDeliveriesBowled = 12, runsConceded = 12)
        assertEquals(6.0, fig.economyRate)
    }

    @Test
    fun oversFormatted_and_totalLegalDeliveries() {
        val rules = MatchRules()
        val deliveries = listOf(DeliveryOutcome.Dot(), DeliveryOutcome.Runs(1), DeliveryOutcome.Dot())
        val state = InningsState(
            inningsNumber = 1,
            battingTeamId = "t1",
            bowlingTeamId = "t2",
            currentStrikerId = "b1",
            currentNonStrikerId = "b2",
            overState = OverState(overNumber = 4, deliveries = deliveries, rules = rules),
            currentRuns = 35
        )
        assertEquals(21, state.totalLegalDeliveries) // (4 - 1)*6 + 3 = 21
        assertEquals("3.3", state.oversFormatted)
    }

    @Test
    fun currentRunRate_calculatedCorrectly() {
        val rules = MatchRules()
        val state = InningsState(
            inningsNumber = 1,
            battingTeamId = "t1",
            bowlingTeamId = "t2",
            currentStrikerId = "b1",
            currentNonStrikerId = "b2",
            overState = OverState(overNumber = 2, deliveries = emptyList(), rules = rules),
            currentRuns = 12
        )
        // overNumber = 2, deliveries = emptyList -> (2 - 1)*6 + 0 = 6 balls bowled -> 1.0 over -> CRR = 12.0
        assertEquals(12.0, state.currentRunRate)
    }

    @Test
    fun requiredRunRate_firstInnings_returnsNull() {
        val rules = MatchRules()
        val state = InningsState(
            inningsNumber = 1,
            battingTeamId = "t1",
            bowlingTeamId = "t2",
            currentStrikerId = "b1",
            currentNonStrikerId = "b2",
            overState = OverState(overNumber = 1, deliveries = emptyList(), rules = rules),
            currentRuns = 0,
            targetRuns = null
        )
        assertNull(state.requiredRunRate)
    }

    @Test
    fun requiredRunRate_secondInnings_calculatedCorrectly() {
        val rules = MatchRules(maxOvers = 20, ballsPerOver = 6)
        val state = InningsState(
            inningsNumber = 2,
            battingTeamId = "t2",
            bowlingTeamId = "t1",
            currentStrikerId = "b1",
            currentNonStrikerId = "b2",
            overState = OverState(overNumber = 11, deliveries = emptyList(), rules = rules), // 10 completed overs = 60 balls bowled, 60 balls remaining (10.0 overs)
            currentRuns = 60,
            targetRuns = 150 // 90 runs needed in 10 overs -> RRR = 9.0
        )
        assertEquals(9.0, state.requiredRunRate)
    }
}
