package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScorecardProjectorTest {

    private val teamA = TeamRoster.fromPlayers(
        "tA", "India",
        listOf(
            Player("p1", "Rohit"),
            Player("p2", "Virat"),
            Player("p3", "Surya"),
            Player("p4", "Pant"),
            Player("p5", "Hardik"),
            Player("p6", "Jadeja"),
            Player("p7", "Bumrah")
        )
    )
    private val teamB = TeamRoster.fromPlayers(
        "tB", "Australia",
        listOf(
            Player("b1", "Cummins"),
            Player("b2", "Starc"),
            Player("b3", "Hazlewood"),
            Player("b4", "Warner"),
            Player("b5", "Smith"),
            Player("b6", "Carey"),
            Player("b7", "Zampa")
        )
    )
    private val rules = MatchRules(maxOvers = 5, ballsPerOver = 6, playersPerSide = 7, allOutWickets = 6)

    @Test
    fun projectScorecard_formatsDismissalsWithBowlerAndFielderNames() {
        var inn = ScoringEngine.initializeInnings(
            MatchEvent.InningsStarted("e1", 1L, 1L, 1, "tA", "tB", "p1", "p2"),
            rules
        )
        inn = (ScoringEngine.applyEvent(inn, MatchEvent.BowlerSelected("e2", 2L, 2L, "b1"), rules, teamA) as ScoringResult.Success).value
        // p1 bowled by Cummins (b1)
        inn = (ScoringEngine.applyEvent(
            inn,
            MatchEvent.Delivery("e3", 3L, 3L, DeliveryOutcome.Wicket(WicketType.BOWLED), 0, DismissalDetails("p1", WicketType.BOWLED, null, PitchEnd.STRIKER_END)),
            rules, teamA
        ) as ScoringResult.Success).value
        inn = (ScoringEngine.applyEvent(inn, MatchEvent.NewBatter("e4", 4L, 4L, "p3"), rules, teamA) as ScoringResult.Success).value
        // p3 caught Warner (b4) bowled Cummins (b1)
        inn = (ScoringEngine.applyEvent(
            inn,
            MatchEvent.Delivery("e5", 5L, 5L, DeliveryOutcome.Wicket(WicketType.CAUGHT), 0, DismissalDetails("p3", WicketType.CAUGHT, "b4", PitchEnd.STRIKER_END)),
            rules, teamA
        ) as ScoringResult.Success).value
        inn = (ScoringEngine.applyEvent(inn, MatchEvent.NewBatter("e6", 6L, 6L, "p4"), rules, teamA) as ScoringResult.Success).value
        // p4 run out Smith (b5) -> bowlerId must be null
        inn = (ScoringEngine.applyEvent(
            inn,
            MatchEvent.Delivery("e7", 7L, 7L, DeliveryOutcome.Wicket(WicketType.RUN_OUT), 0, DismissalDetails("p4", WicketType.RUN_OUT, "b5", PitchEnd.STRIKER_END)),
            rules, teamA
        ) as ScoringResult.Success).value

        assertNull(inn.batterScorecards["p4"]?.dismissal?.bowlerId)
        assertEquals("b1", inn.batterScorecards["p1"]?.dismissal?.bowlerId)

        val match = MatchState("m1", rules, teamA, teamB, TossResult("tA", true), listOf(inn))
        val scorecard = projectScorecard(match)
        val innSc = scorecard.innings.first()

        assertEquals("b Cummins", innSc.batters.first { it.playerId == "p1" }.statusLabel)
        assertEquals("c Warner b Cummins", innSc.batters.first { it.playerId == "p3" }.statusLabel)
        assertEquals("run out (Smith)", innSc.batters.first { it.playerId == "p4" }.statusLabel)
    }

    @Test
    fun projectScorecard_classifiesNotOutRetiredAndDidNotBat() {
        var inn = ScoringEngine.initializeInnings(
            MatchEvent.InningsStarted("e1", 1L, 1L, 1, "tA", "tB", "p1", "p2"),
            rules
        )
        inn = (ScoringEngine.applyEvent(inn, MatchEvent.BowlerSelected("e2", 2L, 2L, "b2"), rules, teamA) as ScoringResult.Success).value
        // p1 scores 4
        inn = (ScoringEngine.applyEvent(inn, MatchEvent.Delivery("e3", 3L, 3L, DeliveryOutcome.Runs(4), 4), rules, teamA) as ScoringResult.Success).value
        // p2 retires hurt (not out)
        inn = (ScoringEngine.applyEvent(inn, MatchEvent.BatterRetired("e4", 4L, 4L, "p2", isOut = false), rules, teamA) as ScoringResult.Success).value
        inn = (ScoringEngine.applyEvent(inn, MatchEvent.NewBatter("e5", 5L, 5L, "p3"), rules, teamA) as ScoringResult.Success).value
        // p3 lbw Hazlewood (after b2 completes? still b2 here)
        inn = (ScoringEngine.applyEvent(
            inn,
            MatchEvent.Delivery("e6", 6L, 6L, DeliveryOutcome.Wicket(WicketType.LBW), 0, DismissalDetails("p3", WicketType.LBW, null, PitchEnd.STRIKER_END)),
            rules, teamA
        ) as ScoringResult.Success).value

        val match = MatchState("m1", rules, teamA, teamB, TossResult("tA", true), listOf(inn))
        val innSc = projectScorecard(match).innings.first()

        val p1 = innSc.batters.first { it.playerId == "p1" }
        assertEquals(BatterStatus.NOT_OUT, p1.status)
        assertEquals("not out", p1.statusLabel)

        val p2 = innSc.batters.first { it.playerId == "p2" }
        assertEquals(BatterStatus.RETIRED, p2.status)
        assertEquals("retired hurt", p2.statusLabel)

        val p3 = innSc.batters.first { it.playerId == "p3" }
        assertEquals(BatterStatus.OUT, p3.status)
        assertEquals("lbw b Starc", p3.statusLabel)

        val p5 = innSc.batters.first { it.playerId == "p5" }
        assertEquals(BatterStatus.DID_NOT_BAT, p5.status)
        assertTrue(innSc.didNotBatNames.containsAll(listOf("Pant", "Hardik", "Jadeja", "Bumrah")))
    }

    @Test
    fun computeEventsToVoidForUndo_allowsUndoingSecondInningsStartOnly() {
        val inn1Start = MatchEvent.InningsStarted("s1", 1L, 1L, 1, "tA", "tB", "p1", "p2")
        assertTrue(ScoringEngine.computeEventsToVoidForUndo(listOf(inn1Start)).isEmpty())

        val inn2Start = MatchEvent.InningsStarted("s2", 1L, 2L, 2, "tB", "tA", "b4", "b5")
        assertEquals(listOf("s2"), ScoringEngine.computeEventsToVoidForUndo(listOf(inn2Start)))
    }
}
