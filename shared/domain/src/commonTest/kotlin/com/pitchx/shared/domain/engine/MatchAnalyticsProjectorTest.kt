package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MatchAnalyticsProjectorTest {

    private val teamA = TeamRoster.fromPlayers(
        "tA", "India",
        listOf(Player("a1", "Rohit"), Player("a2", "Virat"), Player("a3", "Surya"))
    )
    private val teamB = TeamRoster.fromPlayers(
        "tB", "Australia",
        listOf(Player("b1", "Cummins"), Player("b2", "Starc"), Player("b3", "Warner"))
    )
    private val rules = MatchRules(maxOvers = 2, ballsPerOver = 6, playersPerSide = 3, allOutWickets = 2)

    @Test
    fun projectAnalytics_computesFowPartnershipsManhattanWormAndMvp() {
        val events1 = listOf(
            MatchEvent.InningsStarted("s1", 1L, 1L, 1, "tA", "tB", "a1", "a2"),
            MatchEvent.BowlerSelected("bw1", 2L, 2L, "b1"),
            MatchEvent.Delivery("d1", 3L, 3L, DeliveryOutcome.Runs(4), 4), // Rohit 4
            MatchEvent.Delivery("d2", 4L, 4L, DeliveryOutcome.Runs(1), 1), // Rohit 5, swap -> Virat on strike
            MatchEvent.Delivery("d3", 5L, 5L, DeliveryOutcome.Runs(6), 6), // Virat 6
            MatchEvent.Delivery(
                "d4", 6L, 6L, DeliveryOutcome.Wicket(WicketType.CAUGHT), 0,
                DismissalDetails("a2", WicketType.CAUGHT, "b3", PitchEnd.STRIKER_END)
            ), // Virat out c Warner b Cummins -> 11/1
            MatchEvent.NewBatter("nb1", 7L, 7L, "a3"),
            MatchEvent.Delivery("d5", 8L, 8L, DeliveryOutcome.Dot(), 0),
            MatchEvent.Delivery("d6", 9L, 9L, DeliveryOutcome.Runs(2), 2) // Over 1 complete: 13/1
        )
        val inn1 = (ScoringEngine.deriveInningsState(events1, rules, teamA) as ScoringResult.Success).value

        val events2 = listOf(
            MatchEvent.InningsStarted("s2", 1L, 10L, 2, "tB", "tA", "b1", "b3"),
            MatchEvent.BowlerSelected("bw2", 2L, 11L, "a1"),
            MatchEvent.Delivery("d21", 3L, 12L, DeliveryOutcome.Runs(6), 6),
            MatchEvent.Delivery("d22", 4L, 13L, DeliveryOutcome.Runs(6), 6),
            MatchEvent.Delivery("d23", 5L, 14L, DeliveryOutcome.Runs(2), 2) // 14/0 -> Australia wins!
        )
        val inn2 = (ScoringEngine.deriveInningsState(events2, rules, teamB, inn1) as ScoringResult.Success).value

        val match = MatchState(
            "m1", rules, teamA, teamB, TossResult("tA", true),
            listOf(inn1, inn2), MatchResult.WinByWickets("tB", 2, 9)
        )
        val analytics = MatchAnalyticsProjector.projectAnalytics(match, mapOf(1 to events1, 2 to events2))

        val inn1An = analytics.inningsAnalytics[0]
        // FoW
        assertEquals(1, inn1An.fallOfWickets.size)
        assertEquals(11, inn1An.fallOfWickets[0].scoreAtFall)
        assertEquals("0.4", inn1An.fallOfWickets[0].overNotation)
        assertEquals("Virat", inn1An.fallOfWickets[0].dismissedBatterName)

        // Partnerships: 1st partnership Rohit(5) + Virat(6) = 11(4); 2nd unbroken Rohit(0) + Surya(2) = 2(2)
        assertEquals(2, inn1An.partnerships.size)
        assertEquals(11, inn1An.partnerships[0].totalRuns)
        assertEquals(5, inn1An.partnerships[0].batter1Runs)
        assertEquals(6, inn1An.partnerships[0].batter2Runs)
        assertFalse(inn1An.partnerships[0].isUnbroken)
        assertTrue(inn1An.partnerships[1].isUnbroken)
        assertEquals(2, inn1An.partnerships[1].totalRuns)

        // Manhattan & Worm
        assertEquals(listOf(OverBarPoint(1, 13, 1)), inn1An.manhattan)
        assertEquals(listOf(WormPoint(1, 13, 1)), inn1An.worm)
        assertEquals(listOf(OverBarPoint(1, 14, 0)), analytics.inningsAnalytics[1].manhattan)
        assertEquals(listOf(WormPoint(1, 14, 0)), analytics.inningsAnalytics[1].worm)

        // MVP: Cummins has 1 wicket (20 pts) + 14 runs + 2 sixes (4 pts) = 38 pts
        assertNotNull(analytics.mvp)
        assertEquals("Cummins", analytics.mvp?.playerName)
        assertTrue(analytics.topContributors.size >= 2)
    }
}
