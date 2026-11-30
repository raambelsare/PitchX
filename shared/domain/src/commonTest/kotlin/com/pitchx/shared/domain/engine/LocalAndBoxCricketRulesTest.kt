package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.*
import kotlin.test.*

class LocalAndBoxCricketRulesTest {

    private val smallTeamA = TeamRoster.fromPlayers(
        "tA", "Box Alpha",
        listOf(Player("a1", "A1"), Player("a2", "A2"), Player("a3", "A3"))
    )
    private val smallTeamB = TeamRoster.fromPlayers(
        "tB", "Box Beta",
        listOf(Player("b1", "B1"), Player("b2", "B2"), Player("b3", "B3"))
    )

    private fun startAndSelectBowler(
        rules: MatchRules,
        inningsNumber: Int = 1,
        prevInnings: InningsState? = null
    ): InningsState {
        val init = ScoringEngine.initializeInnings(
            MatchEvent.InningsStarted("s1", 1L, 1L, inningsNumber, "tA", "tB", "a1", "a2"),
            rules,
            prevInnings
        )
        return (ScoringEngine.applyEvent(init, MatchEvent.BowlerSelected("bw1", 2L, 2L, "b1"), rules, smallTeamA) as ScoringResult.Success).value
    }

    @Test
    fun lastManStanding_parameterizedOddRunsAndFinalWicket() {
        val lmsRules = MatchRules(
            ballsPerOver = 6,
            maxOvers = 5,
            playersPerSide = 3,
            allOutWickets = 2,
            allowLastManStanding = true
        )
        var state = startAndSelectBowler(lmsRules)

        // Wicket 1 -> a3 enters
        state = (ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery("d1", 3L, 3L, DeliveryOutcome.Wicket(WicketType.BOWLED), 0, DismissalDetails("a1", WicketType.BOWLED, null, PitchEnd.STRIKER_END)),
            lmsRules, smallTeamA
        ) as ScoringResult.Success).value
        state = (ScoringEngine.applyEvent(state, MatchEvent.NewBatter("nb1", 4L, 4L, "a3"), lmsRules, smallTeamA) as ScoringResult.Success).value

        // Wicket 2 (playersPerSide - 1) -> LMS activates! Innings does NOT end; a2 continues alone
        state = (ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery("d2", 5L, 5L, DeliveryOutcome.Wicket(WicketType.BOWLED), 0, DismissalDetails("a3", WicketType.BOWLED, null, PitchEnd.STRIKER_END)),
            lmsRules, smallTeamA
        ) as ScoringResult.Success).value

        assertFalse(state.isInningsComplete)
        assertEquals("a2", state.currentStrikerId)
        assertEquals("", state.currentNonStrikerId)
        assertEquals(PendingAction.None, state.pendingAction)

        // Parameterized odd/even runs (1, 3, 2): lone batter MUST stay on strike!
        listOf(1, 3, 2).forEachIndexed { idx, runs ->
            state = (ScoringEngine.applyEvent(
                state,
                MatchEvent.Delivery("r_$idx", 6L + idx, 6L + idx, DeliveryOutcome.Runs(runs), runs),
                lmsRules, smallTeamA
            ) as ScoringResult.Success).value
            assertEquals("a2", state.currentStrikerId)
            assertEquals("", state.currentNonStrikerId)
        }

        // Final wicket (3rd wicket == playersPerSide) ends innings
        state = (ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery("d3", 10L, 10L, DeliveryOutcome.Wicket(WicketType.BOWLED), 0, DismissalDetails("a2", WicketType.BOWLED, null, PitchEnd.STRIKER_END)),
            lmsRules, smallTeamA
        ) as ScoringResult.Success).value
        assertTrue(state.isInningsComplete)
        assertEquals(InningsEndReason.ALL_OUT, state.completionReason)
    }

    @Test
    fun negativeRunsOnWicket_parameterizedDeductionOnWicketVsRetiredHurt() {
        listOf(0, 5).forEach { deduction ->
            val rules = MatchRules(maxOvers = 5, playersPerSide = 3, runsDeductedOnWicket = deduction)
            var state = startAndSelectBowler(rules)
            state = (ScoringEngine.applyEvent(state, MatchEvent.Delivery("r1", 3L, 3L, DeliveryOutcome.Runs(6), 6), rules, smallTeamA) as ScoringResult.Success).value

            // Retired hurt does NOT deduct runs
            state = (ScoringEngine.applyEvent(state, MatchEvent.BatterRetired("rh", 4L, 4L, "a2", isOut = false), rules, smallTeamA) as ScoringResult.Success).value
            assertEquals(6, state.currentRuns)
            assertEquals(0, state.wicketsFallen)
            state = (ScoringEngine.applyEvent(state, MatchEvent.NewBatter("nb", 5L, 5L, "a3"), rules, smallTeamA) as ScoringResult.Success).value

            // Bowled wicket DOES deduct runsDeductedOnWicket
            state = (ScoringEngine.applyEvent(
                state,
                MatchEvent.Delivery("w1", 6L, 6L, DeliveryOutcome.Wicket(WicketType.BOWLED), 0, DismissalDetails("a1", WicketType.BOWLED, null, PitchEnd.STRIKER_END)),
                rules, smallTeamA
            ) as ScoringResult.Success).value
            assertEquals(6 - deduction, state.currentRuns)
            assertEquals(1, state.wicketsFallen)
        }
    }

    @Test
    fun retiredHurt_allowsReturnAndScorecardLabelsDistinguishHurtVsOut() {
        val rules = MatchRules(maxOvers = 5, playersPerSide = 3, runsDeductedOnWicket = 5)
        var state = startAndSelectBowler(rules)
        // a1 scores 4, then retires hurt (a3 enters), then a2 retires out (deducts 5, increments wickets; a1 returns!)
        state = (ScoringEngine.applyEvent(state, MatchEvent.Delivery("r1", 3L, 3L, DeliveryOutcome.Runs(4), 4), rules, smallTeamA) as ScoringResult.Success).value
        state = (ScoringEngine.applyEvent(state, MatchEvent.BatterRetired("rh", 4L, 4L, "a1", isOut = false), rules, smallTeamA) as ScoringResult.Success).value
        assertEquals(0, state.wicketsFallen)

        state = (ScoringEngine.applyEvent(state, MatchEvent.NewBatter("nb1", 5L, 5L, "a3"), rules, smallTeamA) as ScoringResult.Success).value
        state = (ScoringEngine.applyEvent(state, MatchEvent.BatterRetired("ro", 6L, 6L, "a2", isOut = true), rules, smallTeamA) as ScoringResult.Success).value
        assertEquals(1, state.wicketsFallen)
        assertEquals(-1, state.currentRuns) // 4 - 5 = -1

        // a1 returns!
        state = (ScoringEngine.applyEvent(state, MatchEvent.NewBatter("nb2", 7L, 7L, "a1"), rules, smallTeamA) as ScoringResult.Success).value
        assertEquals(4, state.batterScorecards["a1"]?.runsScored)
        assertFalse(state.batterScorecards["a1"]?.isRetired ?: true)

        val match = MatchState("m1", rules, smallTeamA, smallTeamB, TossResult("tA", true), listOf(state))
        val sc = projectScorecard(match).innings.first()
        assertEquals("not out", sc.batters.first { it.playerId == "a1" }.statusLabel)
        assertEquals("retired out", sc.batters.first { it.playerId == "a2" }.statusLabel)
    }

    @Test
    fun noRebowlExtras_parameterizedWideAndNoBallCountAsLegalDeliveries() {
        listOf(true to false, false to true, false to false).forEach { (rebowlWide, rebowlNoBall) ->
            val rules = MatchRules(maxOvers = 2, ballsPerOver = 6, playersPerSide = 3, rebowlWide = rebowlWide, rebowlNoBall = rebowlNoBall)
            var state = startAndSelectBowler(rules)
            state = (ScoringEngine.applyEvent(state, MatchEvent.Delivery("w", 3L, 3L, DeliveryOutcome.Wide()), rules, smallTeamA) as ScoringResult.Success).value
            state = (ScoringEngine.applyEvent(state, MatchEvent.Delivery("nb", 4L, 4L, DeliveryOutcome.NoBall()), rules, smallTeamA) as ScoringResult.Success).value
            val expectedLegal = (if (!rebowlWide) 1 else 0) + (if (!rebowlNoBall) 1 else 0)
            assertEquals(expectedLegal, state.overState.legalBallCount)
            assertEquals(expectedLegal, state.bowlerFigures["b1"]?.legalDeliveriesBowled)
        }
    }

    @Test
    fun rulesAdjusted_updatesMaxOversAndTargetAndSupportsUndo() {
        val rules = MatchRules(maxOvers = 20, ballsPerOver = 6, playersPerSide = 3)
        val inn1 = InningsState(1, "tA", "tB", currentRuns = 150, overState = OverState(20, rules), currentStrikerId = "a1", currentNonStrikerId = "a2", isInningsComplete = true)
        val events = mutableListOf<MatchEvent>(
            MatchEvent.InningsStarted("s1", 1L, 1L, 2, "tB", "tA", "b1", "b2"),
            MatchEvent.BowlerSelected("bw1", 2L, 2L, "a1"),
            MatchEvent.RulesAdjusted("adj1", 3L, 3L, newMaxOvers = 10, newTargetRuns = 85, reason = "Rain")
        )
        val adjusted = (ScoringEngine.deriveInningsState(events, rules, smallTeamB, inn1) as ScoringResult.Success).value
        assertEquals(10, adjusted.overState.rules.maxOvers)
        assertEquals(85, adjusted.targetRuns)

        // Undo RulesAdjusted via EventVoided tombstone
        val toVoid = ScoringEngine.computeEventsToVoidForUndo(events)
        assertEquals(listOf("adj1"), toVoid)
        events.add(MatchEvent.EventVoided("v1", 4L, 4L, "adj1"))

        val reverted = (ScoringEngine.deriveInningsState(events, rules, smallTeamB, inn1) as ScoringResult.Success).value
        assertEquals(20, reverted.overState.rules.maxOvers)
        assertEquals(151, reverted.targetRuns)
    }

    @Test
    fun superOver_derivesWinnerAfterTiedMainMatch() {
        val rules = MatchRules(maxOvers = 1, ballsPerOver = 6, playersPerSide = 3, allOutWickets = 2)
        val inn1 = InningsState(1, "tA", "tB", currentRuns = 10, overState = OverState(1, rules), currentStrikerId = "a1", currentNonStrikerId = "a2", isInningsComplete = true)
        val inn2 = InningsState(2, "tB", "tA", currentRuns = 10, targetRuns = 11, overState = OverState(1, rules), currentStrikerId = "b1", currentNonStrikerId = "b2", isInningsComplete = true)
        val tiedMatch = MatchState("m_so", rules, smallTeamA, smallTeamB, TossResult("tA", true), listOf(inn1, inn2))
        assertEquals(MatchResult.Tie, ScoringEngine.deriveMatchResult(tiedMatch))

        // Super over innings 3 (Team B scores 12) & innings 4 (Team A scores 14 -> Team A wins!)
        var so1 = ScoringEngine.initializeInnings(MatchEvent.InningsStarted("so1", 1L, 1L, 3, "tB", "tA", "b1", "b2"), rules)
        so1 = (ScoringEngine.applyEvent(so1, MatchEvent.BowlerSelected("bw3", 2L, 2L, "a1"), rules, smallTeamB) as ScoringResult.Success).value
        so1 = so1.copy(currentRuns = 12, isInningsComplete = true, completionReason = InningsEndReason.MAX_OVERS_REACHED)

        val matchMidSo = tiedMatch.copy(inningsList = listOf(inn1, inn2, so1))
        assertNull(ScoringEngine.deriveMatchResult(matchMidSo))

        var so2 = ScoringEngine.initializeInnings(MatchEvent.InningsStarted("so2", 1L, 1L, 4, "tA", "tB", "a1", "a2"), rules, so1)
        assertEquals(13, so2.targetRuns)
        assertEquals(2, so2.overState.rules.allOutWickets)
        so2 = so2.copy(currentRuns = 14, isInningsComplete = true, completionReason = InningsEndReason.TARGET_ACHIEVED)

        val finalMatch = tiedMatch.copy(inningsList = listOf(inn1, inn2, so1, so2))
        val finalRes = ScoringEngine.deriveMatchResult(finalMatch)
        assertTrue(finalRes is MatchResult.WinByWickets)
        assertEquals("tA", finalRes.winningTeamId)
    }
}
