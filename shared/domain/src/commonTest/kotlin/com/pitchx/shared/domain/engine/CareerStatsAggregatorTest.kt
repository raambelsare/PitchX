package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CareerStatsAggregatorTest {

    private fun team(id: String, name: String, players: List<String>) = TeamRoster.fromPlayers(
        teamId = id,
        teamName = name,
        players = players.map { Player(it, it) }
    )

    private fun completedMatch(
        id: String,
        preset: MatchPreset,
        innings: List<InningsState>,
        teamAPlayers: List<String> = listOf("p1", "p2"),
        teamBPlayers: List<String> = listOf("b1", "b2")
    ): MatchState = MatchState(
        matchId = id,
        rules = preset.defaultRules.copy(preset = preset),
        teamA = team("team_a", "Alpha", teamAPlayers),
        teamB = team("team_b", "Beta", teamBPlayers),
        tossResult = TossResult("team_a", true),
        inningsList = innings,
        matchResult = MatchResult.WinByRuns("team_a", 10)
    )

    @Test
    fun aggregatesBattingBowlingFieldingAcrossCompletedMatches() {
        val rulesLeather = MatchPreset.LEATHER.defaultRules.copy(preset = MatchPreset.LEATHER)
        val rulesBox = MatchPreset.BOX.defaultRules.copy(preset = MatchPreset.BOX)
        val inn1 = InningsState(
            inningsNumber = 1,
            battingTeamId = "team_a",
            bowlingTeamId = "team_b",
            overState = OverState(overNumber = 7, rules = rulesLeather),
            currentStrikerId = "p1",
            currentNonStrikerId = "p2",
            batterScorecards = mapOf("p1" to BatterScorecard("p1", runsScored = 78, ballsFaced = 40, fours = 8, sixes = 3)),
            bowlerFigures = mapOf("b1" to BowlerFigures("b1", legalDeliveriesBowled = 18, runsConceded = 24, wicketsTaken = 3))
        )
        val inn2 = InningsState(
            inningsNumber = 2,
            battingTeamId = "team_b",
            bowlingTeamId = "team_a",
            overState = OverState(overNumber = 3, rules = rulesLeather),
            currentStrikerId = "b1",
            currentNonStrikerId = "b2",
            batterScorecards = mapOf(
                "b1" to BatterScorecard(
                    "b1", runsScored = 12, ballsFaced = 10,
                    dismissal = DismissalDetails("b1", WicketType.CAUGHT, assistedById = "p1", dismissedAtEnd = PitchEnd.STRIKER_END, bowlerId = "p1"),
                    isNotOut = false
                )
            ),
            bowlerFigures = mapOf("p1" to BowlerFigures("p1", legalDeliveriesBowled = 12, runsConceded = 10, wicketsTaken = 1))
        )
        val m1 = completedMatch("m1", MatchPreset.LEATHER, listOf(inn1, inn2))
        val m2 = completedMatch(
            "m2",
            MatchPreset.BOX,
            listOf(
                InningsState(
                    inningsNumber = 1,
                    battingTeamId = "team_a",
                    bowlingTeamId = "team_b",
                    overState = OverState(overNumber = 4, rules = rulesBox),
                    currentStrikerId = "p2",
                    currentNonStrikerId = "p1",
                    batterScorecards = mapOf(
                        "p1" to BatterScorecard(
                            "p1", runsScored = 52, ballsFaced = 20, fours = 4, sixes = 4,
                            dismissal = DismissalDetails("p1", WicketType.BOWLED, dismissedAtEnd = PitchEnd.STRIKER_END, bowlerId = "b1"),
                            isNotOut = false
                        )
                    )
                )
            )
        )
        val incomplete = completedMatch("m3", MatchPreset.LEATHER, emptyList()).copy(matchResult = null)

        val all = CareerStatsAggregator.aggregate("p1", "Player 1", listOf(m1, m2, incomplete))
        assertEquals(2, all.batting.matches)
        assertEquals(2, all.batting.innings)
        assertEquals(130, all.batting.runs)
        assertEquals("78*", all.batting.highScoreLabel)
        assertEquals(130.0, all.batting.average, 0.01)
        assertEquals(2, all.batting.fifties)
        assertEquals(12, all.batting.fours)
        assertEquals(7, all.batting.sixes)
        assertEquals(1, all.bowling.innings)
        assertEquals("1/10", all.bowling.bestBowlingLabel)
        assertEquals(1, all.catchesAndRunOuts)

        val leatherOnly = CareerStatsAggregator.aggregate("p1", "Player 1", listOf(m1, m2), MatchPreset.LEATHER)
        assertEquals(1, leatherOnly.batting.matches)
        assertEquals(78, leatherOnly.batting.runs)
        assertTrue(leatherOnly.batting.highScoreNotOut)
    }
}
