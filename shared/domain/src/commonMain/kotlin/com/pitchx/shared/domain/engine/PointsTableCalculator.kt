package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.model.tournament.PointsTableRow

object PointsTableCalculator {

    private data class TeamAcc(
        var played: Int = 0,
        var won: Int = 0,
        var lost: Int = 0,
        var tied: Int = 0,
        var points: Int = 0,
        var runsScored: Int = 0,
        var oversFaced: Double = 0.0,
        var runsConceded: Int = 0,
        var oversBowled: Double = 0.0
    )

    fun calculate(teams: List<String>, matches: List<MatchState>): List<PointsTableRow> {
        val accMap = linkedMapOf<String, TeamAcc>()
        teams.forEach { accMap[it] = TeamAcc() }

        for (match in matches) {
            if (match.status != MatchStatus.COMPLETED) continue
            val inn1 = match.inningsList.firstOrNull { it.inningsNumber == 1 } ?: continue
            val inn2 = match.inningsList.firstOrNull { it.inningsNumber == 2 } ?: continue
            applyResult(accMap, match)
            applyInningsNrr(accMap, match, inn1, inn2)
            applyInningsNrr(accMap, match, inn2, inn1)
        }

        return accMap.entries.map { (name, acc) ->
            val scoredRate = if (acc.oversFaced > 0.0) acc.runsScored / acc.oversFaced else 0.0
            val concededRate = if (acc.oversBowled > 0.0) acc.runsConceded / acc.oversBowled else 0.0
            PointsTableRow(
                teamName = name,
                played = acc.played,
                won = acc.won,
                lost = acc.lost,
                tied = acc.tied,
                points = acc.points,
                netRunRate = scoredRate - concededRate,
                runsScored = acc.runsScored,
                oversFaced = acc.oversFaced,
                runsConceded = acc.runsConceded,
                oversBowled = acc.oversBowled
            )
        }.sortedWith(
            compareByDescending<PointsTableRow> { it.points }
                .thenByDescending { it.netRunRate }
                .thenByDescending { it.won }
                .thenBy { it.teamName }
        )
    }

    private fun applyResult(accMap: Map<String, TeamAcc>, match: MatchState) {
        val nameA = match.teamA.teamName
        val nameB = match.teamB.teamName
        val accA = accMap[nameA] ?: return
        val accB = accMap[nameB] ?: return
        accA.played++
        accB.played++
        when (val res = match.matchResult) {
            is MatchResult.WinByRuns -> recordWinLoss(accA, accB, res.winningTeamId == match.teamA.teamId)
            is MatchResult.WinByWickets -> recordWinLoss(accA, accB, res.winningTeamId == match.teamA.teamId)
            MatchResult.Tie -> {
                accA.tied++; accB.tied++; accA.points++; accB.points++
            }
            null -> Unit
        }
    }

    private fun recordWinLoss(accA: TeamAcc, accB: TeamAcc, teamAWon: Boolean) {
        if (teamAWon) {
            accA.won++; accA.points += 2; accB.lost++
        } else {
            accB.won++; accB.points += 2; accA.lost++
        }
    }

    private fun applyInningsNrr(
        accMap: Map<String, TeamAcc>,
        match: MatchState,
        battingInnings: InningsState,
        bowlingInnings: InningsState
    ) {
        val batTeamName = if (battingInnings.battingTeamId == match.teamA.teamId) match.teamA.teamName else match.teamB.teamName
        val acc = accMap[batTeamName] ?: return
        acc.runsScored += battingInnings.currentRuns
        acc.oversFaced += effectiveOvers(battingInnings, match.rules)
        acc.runsConceded += bowlingInnings.currentRuns
        acc.oversBowled += effectiveOvers(bowlingInnings, match.rules)
    }

    private fun effectiveOvers(innings: InningsState, rules: MatchRules): Double {
        val allOut = innings.completionReason == InningsEndReason.ALL_OUT ||
            innings.wicketsFallen >= rules.allOutWickets
        return if (allOut) rules.maxOvers.toDouble()
        else innings.totalLegalDeliveries.toDouble() / rules.ballsPerOver
    }
}
