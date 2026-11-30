package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.MatchState
import com.pitchx.shared.domain.model.scoring.MatchStatus
import com.pitchx.shared.domain.model.tournament.LeaderboardEntry
import com.pitchx.shared.domain.model.tournament.TournamentLeaderboards
import kotlin.math.roundToInt

object TournamentLeaderboardCalculator {

    private data class BatAcc(val id: String, val name: String, val team: String, var runs: Int = 0, var balls: Int = 0, var sixes: Int = 0)
    private data class BowlAcc(val id: String, val name: String, val team: String, var balls: Int = 0, var runs: Int = 0, var wickets: Int = 0, var bpo: Int = 6)

    fun calculate(matches: List<MatchState>): TournamentLeaderboards {
        val batMap = mutableMapOf<String, BatAcc>()
        val bowlMap = mutableMapOf<String, BowlAcc>()

        for (match in matches) {
            if (match.status != MatchStatus.COMPLETED) continue
            for (inn in match.inningsList) {
                val batTeam = if (inn.battingTeamId == match.teamA.teamId) match.teamA else match.teamB
                val bowlTeam = if (inn.bowlingTeamId == match.teamA.teamId) match.teamA else match.teamB
                inn.batterScorecards.forEach { (pid, stat) ->
                    val acc = batMap.getOrPut(pid) { BatAcc(pid, batTeam.playerName(pid), batTeam.teamName) }
                    acc.runs += stat.runsScored; acc.balls += stat.ballsFaced; acc.sixes += stat.sixes
                }
                inn.bowlerFigures.forEach { (pid, fig) ->
                    val acc = bowlMap.getOrPut(pid) { BowlAcc(pid, bowlTeam.playerName(pid), bowlTeam.teamName, bpo = match.rules.ballsPerOver) }
                    acc.balls += fig.legalDeliveriesBowled; acc.runs += fig.runsConceded; acc.wickets += fig.wicketsTaken
                }
            }
        }
        return TournamentLeaderboards(
            mostRuns = topRuns(batMap.values),
            mostWickets = topWickets(bowlMap.values),
            mostSixes = topSixes(batMap.values),
            bestEconomy = topEconomy(bowlMap.values)
        )
    }

    private fun topRuns(items: Collection<BatAcc>): List<LeaderboardEntry> =
        items.filter { it.runs > 0 }
            .sortedWith(compareByDescending<BatAcc> { it.runs }.thenBy { it.balls })
            .take(5)
            .map { LeaderboardEntry(it.id, it.name, it.team, "${it.runs} runs", "${it.balls}b") }

    private fun topWickets(items: Collection<BowlAcc>): List<LeaderboardEntry> =
        items.filter { it.wickets > 0 }
            .sortedWith(compareByDescending<BowlAcc> { it.wickets }.thenBy { it.runs })
            .take(5)
            .map { LeaderboardEntry(it.id, it.name, it.team, "${it.wickets} wkts", "${it.runs} runs") }

    private fun topSixes(items: Collection<BatAcc>): List<LeaderboardEntry> =
        items.filter { it.sixes > 0 }
            .sortedWith(compareByDescending<BatAcc> { it.sixes }.thenByDescending { it.runs })
            .take(5)
            .map { LeaderboardEntry(it.id, it.name, it.team, "${it.sixes} sixes", "${it.runs} runs") }

    private fun topEconomy(items: Collection<BowlAcc>): List<LeaderboardEntry> =
        items.filter { it.balls >= it.bpo }
            .sortedWith(compareBy<BowlAcc> { it.runs.toDouble() / (it.balls.toDouble() / it.bpo) }.thenByDescending { it.wickets })
            .take(5)
            .map {
                val econ = ((it.runs.toDouble() / (it.balls.toDouble() / it.bpo)) * 100.0).roundToInt() / 100.0
                LeaderboardEntry(it.id, it.name, it.team, "Econ $econ", "${it.wickets} wkts")
            }
}
