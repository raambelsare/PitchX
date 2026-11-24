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
    fun strikeRateCalculation_oneRunOffThreeBalls_returnsExactFloatingPrecision() {
        val card = BatterScorecard(playerId = "b1", runsScored = 1, ballsFaced = 3)
        // (1.0 / 3) * 100.0 is 33.33333333333333
        assertEquals((1.0 / 3.0) * 100.0, card.strikeRate)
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
    fun economyRateCalculation_threeLegalBalls_usesDoubleDivision() {
        // 3 legal balls bowled = 0.5 overs in a standard 6-ball over
        // 5 runs conceded in 0.5 overs -> economy = 10.0 (no integer truncation to 0)
        val fig = BowlerFigures(playerId = "bw1", legalDeliveriesBowled = 3, runsConceded = 5)
        assertEquals(10.0, fig.economyRate)
        assertEquals("0.3", fig.oversBowledString)
    }

    @Test
    fun economyRateCalculation_widesOnlyBowler_returnsZeroWithoutNaN() {
        // Bowler bowled 4 wides, 0 legal balls, conceded 4 runs
        val fig = BowlerFigures(playerId = "bw1", legalDeliveriesBowled = 0, runsConceded = 4, widesConceded = 4)
        assertEquals(0.0, fig.economyRate)
        assertEquals("0.0", fig.oversBowledString)
    }

    @Test
    fun economyRateCalculation_fiveBallOverRule() {
        // In a 5-ball over rule (e.g. The Hundred / custom tennis rules):
        // 5 legal balls bowled = 1.0 over
        // 10 runs conceded -> economy = 10.0
        val fig = BowlerFigures(playerId = "bw1", legalDeliveriesBowled = 5, runsConceded = 10)
        assertEquals(10.0, fig.economyRate(ballsPerOver = 5))
        assertEquals("1.0", fig.oversBowledString(ballsPerOver = 5))

        // 3 legal balls bowled out of 5 = 0.6 overs
        // 3 runs conceded in 3 balls -> economy = 3 / (3/5) = 5.0
        val figPartial = BowlerFigures(playerId = "bw1", legalDeliveriesBowled = 3, runsConceded = 3)
        assertEquals(5.0, figPartial.economyRate(ballsPerOver = 5))
        assertEquals("0.3", figPartial.oversBowledString(ballsPerOver = 5))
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
    fun oversFormatted_fiveBallOverRule() {
        val rules = MatchRules(maxOvers = 20, ballsPerOver = 5)
        val deliveries = listOf(DeliveryOutcome.Dot(), DeliveryOutcome.Runs(2))
        val state = InningsState(
            inningsNumber = 1,
            battingTeamId = "t1",
            bowlingTeamId = "t2",
            currentStrikerId = "b1",
            currentNonStrikerId = "b2",
            overState = OverState(overNumber = 3, deliveries = deliveries, rules = rules),
            currentRuns = 20
        )
        // 2 completed 5-ball overs = 10 balls + 2 balls = 12 balls total
        assertEquals(12, state.totalLegalDeliveries)
        assertEquals("2.2", state.oversFormatted)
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
    fun currentRunRate_threeLegalBalls_usesDoubleDivision() {
        val rules = MatchRules()
        val deliveries = listOf(DeliveryOutcome.Dot(), DeliveryOutcome.Runs(1), DeliveryOutcome.Dot())
        val state = InningsState(
            inningsNumber = 1,
            battingTeamId = "t1",
            bowlingTeamId = "t2",
            currentStrikerId = "b1",
            currentNonStrikerId = "b2",
            overState = OverState(overNumber = 1, deliveries = deliveries, rules = rules),
            currentRuns = 7
        )
        // 3 balls bowled = 0.5 over, 7 runs -> CRR = 7 / 0.5 = 14.0
        assertEquals(14.0, state.currentRunRate)
    }

    @Test
    fun currentRunRate_zeroBallsBowled_returnsZero() {
        val rules = MatchRules()
        val state = InningsState(
            inningsNumber = 1,
            battingTeamId = "t1",
            bowlingTeamId = "t2",
            currentStrikerId = "b1",
            currentNonStrikerId = "b2",
            overState = OverState(overNumber = 1, deliveries = emptyList(), rules = rules),
            currentRuns = 0
        )
        assertEquals(0.0, state.currentRunRate)
    }

    @Test
    fun currentRunRate_fiveBallOverRule() {
        val rules = MatchRules(maxOvers = 20, ballsPerOver = 5)
        val deliveries = listOf(DeliveryOutcome.Runs(2), DeliveryOutcome.Runs(3))
        val state = InningsState(
            inningsNumber = 1,
            battingTeamId = "t1",
            bowlingTeamId = "t2",
            currentStrikerId = "b1",
            currentNonStrikerId = "b2",
            overState = OverState(overNumber = 1, deliveries = deliveries, rules = rules),
            currentRuns = 5
        )
        // 2 balls bowled in 5-ball over = 0.4 over, 5 runs -> CRR = 5 / 0.4 = 12.5
        assertEquals(12.5, state.currentRunRate)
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

    @Test
    fun requiredRunRate_threeLegalBallsRemaining() {
        // 1-over match (6 balls), 3 balls bowled, 3 balls remaining (0.5 overs)
        // Need 6 runs -> RRR = 6 / 0.5 = 12.0
        val rules = MatchRules(maxOvers = 1, ballsPerOver = 6)
        val deliveries = listOf(DeliveryOutcome.Dot(), DeliveryOutcome.Runs(1), DeliveryOutcome.Dot())
        val state = InningsState(
            inningsNumber = 2,
            battingTeamId = "t2",
            bowlingTeamId = "t1",
            currentStrikerId = "b1",
            currentNonStrikerId = "b2",
            overState = OverState(overNumber = 1, deliveries = deliveries, rules = rules),
            currentRuns = 4,
            targetRuns = 10 // need 6 runs in 3 balls
        )
        assertEquals(12.0, state.requiredRunRate)
    }

    @Test
    fun requiredRunRate_fiveBallOverRule() {
        // 2 overs of 5 balls = 10 balls total.
        // 5 balls bowled (1 over left), 15 runs needed -> RRR = 15 / 1.0 = 15.0
        val rules = MatchRules(maxOvers = 2, ballsPerOver = 5)
        val state = InningsState(
            inningsNumber = 2,
            battingTeamId = "t2",
            bowlingTeamId = "t1",
            currentStrikerId = "b1",
            currentNonStrikerId = "b2",
            overState = OverState(overNumber = 2, deliveries = emptyList(), rules = rules),
            currentRuns = 10,
            targetRuns = 25
        )
        assertEquals(15.0, state.requiredRunRate)
    }
}
