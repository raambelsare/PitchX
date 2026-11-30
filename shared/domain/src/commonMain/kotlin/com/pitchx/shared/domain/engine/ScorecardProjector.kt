package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.*

enum class BatterStatus {
    NOT_OUT,
    OUT,
    RETIRED,
    DID_NOT_BAT
}

data class ScorecardBatterRow(
    val playerId: String,
    val name: String,
    val runs: Int,
    val balls: Int,
    val fours: Int,
    val sixes: Int,
    val strikeRate: Double,
    val status: BatterStatus,
    val statusLabel: String
)

data class ScorecardBowlerRow(
    val playerId: String,
    val name: String,
    val overs: String,
    val maidens: Int,
    val runs: Int,
    val wickets: Int,
    val economy: Double
)

data class InningsScorecardUiModel(
    val inningsNumber: Int,
    val battingTeamName: String,
    val bowlingTeamName: String,
    val totalRuns: Int,
    val wicketsFallen: Int,
    val oversFormatted: String,
    val extras: ExtrasBreakdown,
    val batters: List<ScorecardBatterRow>,
    val didNotBatNames: List<String>,
    val bowlers: List<ScorecardBowlerRow>
)

data class MatchScorecardUiModel(
    val matchId: String,
    val title: String,
    val resultDescription: String?,
    val innings: List<InningsScorecardUiModel>
)

object ScorecardProjector {

    fun projectScorecard(matchState: MatchState): MatchScorecardUiModel {
        val inningsModels = matchState.inningsList.map { innings ->
            projectInnings(matchState, innings)
        }
        val resultText = formatMatchResult(matchState)
        return MatchScorecardUiModel(
            matchId = matchState.matchId,
            title = "${matchState.teamA.teamName} vs ${matchState.teamB.teamName}",
            resultDescription = resultText,
            innings = inningsModels
        )
    }

    private fun projectInnings(matchState: MatchState, innings: InningsState): InningsScorecardUiModel {
        val battingTeam = if (innings.battingTeamId == matchState.teamA.teamId) matchState.teamA else matchState.teamB
        val bowlingTeam = if (innings.bowlingTeamId == matchState.teamA.teamId) matchState.teamA else matchState.teamB

        val batterRows = buildBatterRows(innings, battingTeam, bowlingTeam)
        val didNotBat = batterRows.filter { it.status == BatterStatus.DID_NOT_BAT }.map { it.name }
        val bowlerRows = innings.bowlerFigures.values.map { fig ->
            ScorecardBowlerRow(
                playerId = fig.playerId,
                name = bowlingTeam.playerName(fig.playerId),
                overs = fig.oversBowledString(matchState.rules.ballsPerOver),
                maidens = fig.maidens,
                runs = fig.runsConceded,
                wickets = fig.wicketsTaken,
                economy = fig.economyRate(matchState.rules.ballsPerOver)
            )
        }

        return InningsScorecardUiModel(
            inningsNumber = innings.inningsNumber,
            battingTeamName = battingTeam.teamName,
            bowlingTeamName = bowlingTeam.teamName,
            totalRuns = innings.currentRuns,
            wicketsFallen = innings.wicketsFallen,
            oversFormatted = innings.oversFormatted,
            extras = innings.extras,
            batters = batterRows,
            didNotBatNames = didNotBat,
            bowlers = bowlerRows
        )
    }

    private fun buildBatterRows(
        innings: InningsState,
        battingTeam: TeamRoster,
        bowlingTeam: TeamRoster
    ): List<ScorecardBatterRow> {
        val orderedIds = (innings.batterScorecards.keys.toList() + battingTeam.players.map { it.id }).distinct()
        return orderedIds.map { playerId ->
            val card = innings.batterScorecards[playerId]
            val name = battingTeam.playerName(playerId)
            if (card == null) {
                ScorecardBatterRow(playerId, name, 0, 0, 0, 0, 0.0, BatterStatus.DID_NOT_BAT, "did not bat")
            } else {
                val (status, label) = resolveBatterStatus(card, bowlingTeam)
                ScorecardBatterRow(
                    playerId = playerId,
                    name = name,
                    runs = card.runsScored,
                    balls = card.ballsFaced,
                    fours = card.fours,
                    sixes = card.sixes,
                    strikeRate = card.strikeRate,
                    status = status,
                    statusLabel = label
                )
            }
        }
    }

    private fun resolveBatterStatus(card: BatterScorecard, bowlingTeam: TeamRoster): Pair<BatterStatus, String> {
        if (card.isRetired) {
            val label = if (card.isNotOut) "retired hurt" else "retired out"
            return BatterStatus.RETIRED to label
        }
        if (card.isNotOut) {
            return BatterStatus.NOT_OUT to "not out"
        }
        val dismissal = card.dismissal ?: return BatterStatus.OUT to "out"
        return BatterStatus.OUT to formatDismissal(dismissal, bowlingTeam)
    }

    private fun formatDismissal(d: DismissalDetails, bowlingTeam: TeamRoster): String {
        val bowlerName = d.bowlerId?.let { bowlingTeam.playerName(it) }
        val fielderName = d.assistedById?.let { bowlingTeam.playerName(it) }
        return when (d.type) {
            WicketType.BOWLED -> "b ${bowlerName ?: "unknown"}"
            WicketType.CAUGHT -> if (fielderName != null) "c $fielderName b ${bowlerName ?: "unknown"}" else "c & b ${bowlerName ?: "unknown"}"
            WicketType.LBW -> "lbw b ${bowlerName ?: "unknown"}"
            WicketType.STUMPED -> if (fielderName != null) "st $fielderName b ${bowlerName ?: "unknown"}" else "st b ${bowlerName ?: "unknown"}"
            WicketType.HIT_WICKET -> "hit wicket b ${bowlerName ?: "unknown"}"
            WicketType.RUN_OUT -> if (fielderName != null) "run out ($fielderName)" else "run out"
            WicketType.HIT_THE_BALL_TWICE -> "hit the ball twice"
            WicketType.OBSTRUCTING_THE_FIELD -> "obstructing the field"
        }
    }

    private fun formatMatchResult(matchState: MatchState): String? {
        return when (val res = matchState.matchResult) {
            is MatchResult.WinByRuns -> {
                val winner = if (res.winningTeamId == matchState.teamA.teamId) matchState.teamA.teamName else matchState.teamB.teamName
                "$winner won by ${res.runMargin} runs"
            }
            is MatchResult.WinByWickets -> {
                val winner = if (res.winningTeamId == matchState.teamA.teamId) matchState.teamA.teamName else matchState.teamB.teamName
                "$winner won by ${res.wicketsMargin} wickets (${res.ballsRemaining} balls remaining)"
            }
            MatchResult.Tie -> "Match Tied"
            null -> null
        }
    }
}

fun projectScorecard(matchState: MatchState): MatchScorecardUiModel =
    ScorecardProjector.projectScorecard(matchState)
