package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MatchSetupValidatorTest {

    private fun validInput() = MatchSetupInput(
        teamAName = "Mumbai",
        teamBName = "Chennai",
        teamAPlayerNames = listOf("Rohit", "Surya"),
        teamBPlayerNames = listOf("Dhoni", "Jadeja"),
        maxOvers = 20,
        ballsPerOver = 6,
        maxOversPerBowler = 4,
        tossWinnerSide = TossWinnerSide.TEAM_A
    )

    @Test
    fun validInput_passesAllValidation() {
        val result = MatchSetupValidator.validate(validInput())
        assertTrue(result.isValid)
    }

    @Test
    fun blankTeamNames_and_sameTeamNames_failValidation() {
        val blankA = MatchSetupValidator.validate(validInput().copy(teamAName = "  "))
        assertFalse(blankA.isValid)
        assertEquals("Team A name is required", blankA.teamANameError)

        val sameTeams = MatchSetupValidator.validate(validInput().copy(teamAName = "Mumbai", teamBName = " mumbai "))
        assertFalse(sameTeams.isValid)
        assertEquals("Team names must be distinct", sameTeams.teamBNameError)
    }

    @Test
    fun squadSizeOutOfBounds_or_duplicatePlayers_failValidation() {
        val tooFew = MatchSetupValidator.validate(validInput().copy(teamAPlayerNames = listOf("OnlyOne")))
        assertFalse(tooFew.isValid)
        assertEquals("Team A must have between 2 and 15 players", tooFew.teamASquadError)

        val tooMany = MatchSetupValidator.validate(validInput().copy(teamBPlayerNames = (1..16).map { "P$it" }))
        assertFalse(tooMany.isValid)
        assertEquals("Team B must have between 2 and 15 players", tooMany.teamBSquadError)

        val duplicates = MatchSetupValidator.validate(validInput().copy(teamAPlayerNames = listOf("Rohit", " rohit ")))
        assertFalse(duplicates.isValid)
        assertEquals("Team A has duplicate player names", duplicates.teamASquadError)
    }

    @Test
    fun invalidOvers_ballsPerOver_bowlerLimit_and_missingToss_failValidation() {
        val badOvers = MatchSetupValidator.validate(
            validInput().copy(maxOvers = 0, ballsPerOver = 0, maxOversPerBowler = 0, tossWinnerSide = null)
        )
        assertFalse(badOvers.isValid)
        assertEquals("Overs must be greater than 0", badOvers.maxOversError)
        assertEquals("Balls per over must be greater than 0", badOvers.ballsPerOverError)
        assertEquals("Max overs per bowler must be at least 1", badOvers.maxOversPerBowlerError)
        assertEquals("Select toss winner", badOvers.tossWinnerError)

        val bowlerExceeds = MatchSetupValidator.validate(validInput().copy(maxOvers = 5, maxOversPerBowler = 6))
        assertFalse(bowlerExceeds.isValid)
        assertEquals("Max overs per bowler cannot exceed 5", bowlerExceeds.maxOversPerBowlerError)
    }

    @Test
    fun matchStateStatus_derivedFromInningsAndResult() {
        val teamA = TeamRoster.fromPlayers("a", "A", listOf(Player("1", "P1"), Player("2", "P2")))
        val teamB = TeamRoster.fromPlayers("b", "B", listOf(Player("3", "P3"), Player("4", "P4")))
        val rules = MatchPreset.BOX.defaultRules
        val toss = TossResult("a", true)

        val notStarted = MatchState("m1", rules, teamA, teamB, toss)
        assertEquals(MatchStatus.NOT_STARTED, notStarted.status)
        assertNull(notStarted.matchResult)

        val inn1 = InningsState(
            inningsNumber = 1,
            battingTeamId = "a",
            bowlingTeamId = "b",
            overState = OverState(1, rules),
            currentStrikerId = "1",
            currentNonStrikerId = "2"
        )
        val inProgress = notStarted.copy(inningsList = listOf(inn1))
        assertEquals(MatchStatus.IN_PROGRESS, inProgress.status)

        val completed = inProgress.copy(matchResult = MatchResult.WinByRuns("a", 10))
        assertEquals(MatchStatus.COMPLETED, completed.status)
    }

    @Test
    fun matchPreset_defaultsMatchExpectedFormats() {
        assertEquals(20, MatchPreset.LEATHER.defaultRules.maxOvers)
        assertEquals(10, MatchPreset.TENNIS.defaultRules.maxOvers)
        assertEquals(5, MatchPreset.BOX.defaultRules.ballsPerOver)
        assertEquals(6, MatchPreset.BOX.defaultRules.playersPerSide)
    }
}
