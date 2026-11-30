package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.model.tournament.TournamentFormat
import com.pitchx.shared.domain.util.IdGenerator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TournamentCalculatorsTest {

    private var counter = 0
    private val seqIdGen = object : IdGenerator {
        override fun generate(): String = "fix_${++counter}"
    }

    @Test
    fun roundRobinGeneratesAllUniquePairings() {
        val fixtures = FixtureGenerator.generate("t1", TournamentFormat.ROUND_ROBIN, listOf("A", "B", "C", "D"), seqIdGen)
        assertEquals(6, fixtures.size)
        val pairs = fixtures.map { setOf(it.teamAName, it.teamBName) }.toSet()
        assertEquals(6, pairs.size)
    }

    @Test
    fun knockoutHandlesByesForNonPowerOfTwo() {
        val fixtures = FixtureGenerator.generate("t2", TournamentFormat.KNOCKOUT, listOf("T1", "T2", "T3", "T4", "T5"), seqIdGen)
        assertEquals(1, fixtures.size)
        assertEquals("T4", fixtures[0].teamAName)
        assertEquals("T5", fixtures[0].teamBName)
    }

    @Test
    fun pointsTableAppliesAllOutFullQuotaNrrRule() {
        val rules = MatchRules.STANDARD_LEATHER_BALL.copy(maxOvers = 10, ballsPerOver = 6, allOutWickets = 10)
        val teamA = TeamRoster.fromPlayers("team_a", "Alpha", listOf(Player("a1", "A1"), Player("a2", "A2")))
        val teamB = TeamRoster.fromPlayers("team_b", "Beta", listOf(Player("b1", "B1"), Player("b2", "B2")))
        // Alpha scores 100/2 in 10 overs (overNumber=11, legalBallCount=0 -> 60 balls).
        // Beta is bowled out for 60 in 5 overs (overNumber=6, legalBallCount=0 -> 30 balls) -> counts as 10 overs!
        val inn1 = InningsState(
            inningsNumber = 1, battingTeamId = "team_a", bowlingTeamId = "team_b",
            currentRuns = 100, wicketsFallen = 2,
            overState = OverState(overNumber = 11, rules = rules),
            currentStrikerId = "a1", currentNonStrikerId = "a2",
            isInningsComplete = true, completionReason = InningsEndReason.MAX_OVERS_REACHED,
            batterScorecards = mapOf("a1" to BatterScorecard("a1", runsScored = 70, ballsFaced = 35, sixes = 4)),
            bowlerFigures = mapOf("b1" to BowlerFigures("b1", legalDeliveriesBowled = 24, runsConceded = 20, wicketsTaken = 2))
        )
        val inn2 = InningsState(
            inningsNumber = 2, battingTeamId = "team_b", bowlingTeamId = "team_a",
            currentRuns = 60, wicketsFallen = 10,
            overState = OverState(overNumber = 6, rules = rules),
            currentStrikerId = "b1", currentNonStrikerId = "b2",
            isInningsComplete = true, completionReason = InningsEndReason.ALL_OUT,
            batterScorecards = mapOf("b1" to BatterScorecard("b1", runsScored = 40, ballsFaced = 20, sixes = 2)),
            bowlerFigures = mapOf("a1" to BowlerFigures("a1", legalDeliveriesBowled = 18, runsConceded = 12, wicketsTaken = 4))
        )
        val match = MatchState("m1", rules, teamA, teamB, TossResult("team_a", true), listOf(inn1, inn2), MatchResult.WinByRuns("team_a", 40))

        val table = PointsTableCalculator.calculate(listOf("Alpha", "Beta"), listOf(match))
        assertEquals("Alpha", table[0].teamName)
        assertEquals(2, table[0].points)
        assertEquals(4.0, table[0].netRunRate, 0.01)
        assertEquals(-4.0, table[1].netRunRate, 0.01)

        val boards = TournamentLeaderboardCalculator.calculate(listOf(match))
        assertEquals("a1", boards.mostRuns.first().playerId)
        assertEquals("a1", boards.mostWickets.first().playerId)
        assertEquals("a1", boards.mostSixes.first().playerId)
        assertTrue(boards.bestEconomy.isNotEmpty())
        assertEquals("a1", boards.bestEconomy.first().playerId)
    }
}
