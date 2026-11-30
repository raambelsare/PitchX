package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.*

data class BattingCareerStats(
    val matches: Int = 0,
    val innings: Int = 0,
    val runs: Int = 0,
    val highScore: Int = 0,
    val highScoreNotOut: Boolean = false,
    val average: Double = 0.0,
    val strikeRate: Double = 0.0,
    val fifties: Int = 0,
    val hundreds: Int = 0,
    val fours: Int = 0,
    val sixes: Int = 0
) {
    val highScoreLabel: String
        get() = if (innings == 0) "-" else if (highScoreNotOut) "$highScore*" else "$highScore"
}

data class BowlingCareerStats(
    val innings: Int = 0,
    val oversFormatted: String = "0.0",
    val legalBallsBowled: Int = 0,
    val runsConceded: Int = 0,
    val wickets: Int = 0,
    val bestBowlingWickets: Int = 0,
    val bestBowlingRuns: Int = 0,
    val economy: Double = 0.0,
    val average: Double = 0.0,
    val threeFers: Int = 0,
    val fiveFers: Int = 0
) {
    val bestBowlingLabel: String
        get() = if (innings == 0) "-" else "$bestBowlingWickets/$bestBowlingRuns"
}

data class PlayerCareerStats(
    val playerId: String,
    val playerName: String,
    val filterPreset: MatchPreset?,
    val batting: BattingCareerStats,
    val bowling: BowlingCareerStats,
    val catchesAndRunOuts: Int
)

object CareerStatsAggregator {

    fun aggregate(
        playerId: String,
        playerName: String,
        matches: List<MatchState>,
        presetFilter: MatchPreset? = null
    ): PlayerCareerStats {
        val filtered = matches.filter { match ->
            match.status == MatchStatus.COMPLETED &&
                (presetFilter == null || match.rules.resolvedPreset() == presetFilter) &&
                playerParticipated(match, playerId)
        }
        val batting = aggregateBatting(playerId, filtered)
        val bowling = aggregateBowling(playerId, filtered)
        var fielding = 0
        for (match in filtered) {
            for (inn in match.inningsList) {
                fielding += inn.batterScorecards.values.count { it.dismissal?.assistedById == playerId }
            }
        }
        return PlayerCareerStats(playerId, playerName, presetFilter, batting, bowling, fielding)
    }

    private fun playerParticipated(match: MatchState, playerId: String): Boolean =
        playerId in match.teamA.squad || playerId in match.teamB.squad

    private fun aggregateBatting(playerId: String, matches: List<MatchState>): BattingCareerStats {
        var inningsCount = 0; var runs = 0; var balls = 0; var outs = 0
        var high = 0; var highNotOut = false
        var fifties = 0; var hundreds = 0; var fours = 0; var sixes = 0
        for (match in matches) {
            for (inn in match.inningsList) {
                val stat = inn.batterScorecards[playerId] ?: continue
                if (!didBatInInnings(inn, stat, playerId)) continue
                inningsCount++
                runs += stat.runsScored
                balls += stat.ballsFaced
                fours += stat.fours
                sixes += stat.sixes
                val isOut = stat.dismissal != null && !stat.isRetired
                if (isOut) outs++
                if (stat.runsScored > high || (stat.runsScored == high && !isOut && !highNotOut)) {
                    high = stat.runsScored
                    highNotOut = !isOut
                }
                if (stat.runsScored >= 100) hundreds++ else if (stat.runsScored >= 50) fifties++
            }
        }
        val avg = if (outs > 0) runs.toDouble() / outs else runs.toDouble()
        val sr = if (balls > 0) (runs.toDouble() * 100.0) / balls else 0.0
        return BattingCareerStats(matches.size, inningsCount, runs, high, highNotOut, avg, sr, fifties, hundreds, fours, sixes)
    }

    private fun didBatInInnings(inn: InningsState, stat: BatterScorecard, playerId: String): Boolean =
        stat.ballsFaced > 0 || stat.runsScored > 0 ||
            inn.currentStrikerId == playerId || inn.currentNonStrikerId == playerId ||
            stat.dismissal != null

    private fun aggregateBowling(playerId: String, matches: List<MatchState>): BowlingCareerStats {
        var inningsCount = 0; var legalBalls = 0; var runs = 0; var wickets = 0
        var bestW = -1; var bestR = Int.MAX_VALUE
        var threeFers = 0; var fiveFers = 0
        var lastBallsPerOver = 6
        for (match in matches) {
            lastBallsPerOver = match.rules.ballsPerOver
            for (inn in match.inningsList) {
                val fig = inn.bowlerFigures[playerId] ?: continue
                if (fig.legalDeliveriesBowled == 0 && fig.runsConceded == 0 && fig.wicketsTaken == 0) continue
                inningsCount++
                legalBalls += fig.legalDeliveriesBowled
                runs += fig.runsConceded
                wickets += fig.wicketsTaken
                if (fig.wicketsTaken >= 5) fiveFers++ else if (fig.wicketsTaken >= 3) threeFers++
                if (fig.wicketsTaken > bestW || (fig.wicketsTaken == bestW && fig.runsConceded < bestR)) {
                    bestW = fig.wicketsTaken; bestR = fig.runsConceded
                }
            }
        }
        val overs = "${legalBalls / lastBallsPerOver}.${legalBalls % lastBallsPerOver}"
        val econ = if (legalBalls > 0) runs.toDouble() / (legalBalls.toDouble() / lastBallsPerOver) else 0.0
        val avg = if (wickets > 0) runs.toDouble() / wickets else 0.0
        return BowlingCareerStats(
            innings = inningsCount,
            oversFormatted = overs,
            legalBallsBowled = legalBalls,
            runsConceded = runs,
            wickets = wickets,
            bestBowlingWickets = if (bestW < 0) 0 else bestW,
            bestBowlingRuns = if (bestR == Int.MAX_VALUE) 0 else bestR,
            economy = econ,
            average = avg,
            threeFers = threeFers,
            fiveFers = fiveFers
        )
    }
}
