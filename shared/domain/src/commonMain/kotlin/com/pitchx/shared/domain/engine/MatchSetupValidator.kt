package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.MatchRules

data class MatchSetupInput(
    val teamAName: String,
    val teamBName: String,
    val teamAPlayerNames: List<String>,
    val teamBPlayerNames: List<String>,
    val maxOvers: Int,
    val ballsPerOver: Int,
    val maxOversPerBowler: Int?,
    val tossWinnerSide: TossWinnerSide?
)

enum class TossWinnerSide {
    TEAM_A,
    TEAM_B
}

data class MatchSetupValidationErrors(
    val teamANameError: String? = null,
    val teamBNameError: String? = null,
    val teamASquadError: String? = null,
    val teamBSquadError: String? = null,
    val maxOversError: String? = null,
    val ballsPerOverError: String? = null,
    val maxOversPerBowlerError: String? = null,
    val tossWinnerError: String? = null
) {
    val isValid: Boolean
        get() = teamANameError == null &&
            teamBNameError == null &&
            teamASquadError == null &&
            teamBSquadError == null &&
            maxOversError == null &&
            ballsPerOverError == null &&
            maxOversPerBowlerError == null &&
            tossWinnerError == null
}

object MatchSetupValidator {

    const val MIN_SQUAD_SIZE = 2
    const val MAX_SQUAD_SIZE = 15

    fun validate(input: MatchSetupInput): MatchSetupValidationErrors {
        val trimmedA = input.teamAName.trim()
        val trimmedB = input.teamBName.trim()

        val teamANameError = if (trimmedA.isEmpty()) "Team A name is required" else null
        val teamBNameError = when {
            trimmedB.isEmpty() -> "Team B name is required"
            trimmedA.isNotEmpty() && trimmedA.equals(trimmedB, ignoreCase = true) ->
                "Team names must be distinct"
            else -> null
        }

        return MatchSetupValidationErrors(
            teamANameError = teamANameError,
            teamBNameError = teamBNameError,
            teamASquadError = validateSquad("Team A", input.teamAPlayerNames),
            teamBSquadError = validateSquad("Team B", input.teamBPlayerNames),
            maxOversError = if (input.maxOvers <= 0) "Overs must be greater than 0" else null,
            ballsPerOverError = if (input.ballsPerOver <= 0) "Balls per over must be greater than 0" else null,
            maxOversPerBowlerError = validateBowlerLimit(input.maxOversPerBowler, input.maxOvers),
            tossWinnerError = if (input.tossWinnerSide == null) "Select toss winner" else null
        )
    }

    private fun validateSquad(teamLabel: String, rawNames: List<String>): String? {
        val trimmed = rawNames.map { it.trim() }.filter { it.isNotEmpty() }
        if (trimmed.size < MIN_SQUAD_SIZE || trimmed.size > MAX_SQUAD_SIZE) {
            return "$teamLabel must have between $MIN_SQUAD_SIZE and $MAX_SQUAD_SIZE players"
        }
        val distinctCount = trimmed.map { it.lowercase() }.toSet().size
        if (distinctCount != trimmed.size) {
            return "$teamLabel has duplicate player names"
        }
        return null
    }

    private fun validateBowlerLimit(limit: Int?, maxOvers: Int): String? {
        if (limit == null) return null
        if (limit < 1) return "Max overs per bowler must be at least 1"
        if (maxOvers > 0 && limit > maxOvers) return "Max overs per bowler cannot exceed $maxOvers"
        return null
    }

    fun buildRules(
        baseRules: MatchRules,
        maxOvers: Int,
        ballsPerOver: Int,
        maxOversPerBowler: Int?,
        teamASize: Int,
        teamBSize: Int
    ): MatchRules {
        val playersPerSide = minOf(teamASize, teamBSize).coerceIn(MIN_SQUAD_SIZE, MAX_SQUAD_SIZE)
        return baseRules.copy(
            maxOvers = maxOvers,
            ballsPerOver = ballsPerOver,
            playersPerSide = playersPerSide,
            allOutWickets = playersPerSide - 1,
            maxOversPerBowler = maxOversPerBowler
        )
    }
}
