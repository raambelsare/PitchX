package com.pitchx.android.scoring

import com.pitchx.shared.domain.model.scoring.*

internal object ScoringUiStateMapper {

    fun mapToUiState(
        match: MatchState,
        innings: InningsState,
        canUndo: Boolean
    ): ScoringUiState {
        val battingTeam = if (innings.battingTeamId == match.teamA.teamId) match.teamA else match.teamB
        val bowlingTeam = if (innings.bowlingTeamId == match.teamA.teamId) match.teamA else match.teamB

        val strikerCard = innings.batterScorecards[innings.currentStrikerId]
        val nonStrikerCard = innings.batterScorecards[innings.currentNonStrikerId]
        val bowlerFig = innings.currentBowlerId?.let { innings.bowlerFigures[it] }

        val strikerUi = strikerCard?.let {
            val sr = it.strikeRate.formatDecimal(1)
            val name = battingTeam.playerName(it.playerId)
            BatterDisplayUiModel(it.playerId, name, it.runsScored, it.ballsFaced, it.fours, it.sixes, sr, isStriker = true)
        }
        val nonStrikerUi = nonStrikerCard?.let {
            val sr = it.strikeRate.formatDecimal(1)
            val name = battingTeam.playerName(it.playerId)
            BatterDisplayUiModel(it.playerId, name, it.runsScored, it.ballsFaced, it.fours, it.sixes, sr, isStriker = false)
        }
        val bowlerUi = bowlerFig?.let {
            val econ = it.economyRate.formatDecimal(2)
            val name = bowlingTeam.playerName(it.playerId)
            BowlerDisplayUiModel(it.playerId, name, it.oversBowledString, it.maidens, it.runsConceded, it.wicketsTaken, econ)
        }

        val crr = innings.currentRunRate.formatDecimal(2)
        val rrr = innings.requiredRunRate?.formatDecimal(2)

        val ballsList = innings.overState.deliveries.mapIndexed { index, outcome ->
            val label = when (outcome) {
                is DeliveryOutcome.Dot -> "•"
                is DeliveryOutcome.Runs -> outcome.runs.toString()
                is DeliveryOutcome.Wide -> "Wd"
                is DeliveryOutcome.NoBall -> "Nb"
                is DeliveryOutcome.Bye -> "B${outcome.runs}"
                is DeliveryOutcome.LegBye -> "Lb${outcome.runs}"
                is DeliveryOutcome.Wicket -> "W"
                is DeliveryOutcome.Penalty -> "P"
            }
            val isWkt = outcome is DeliveryOutcome.Wicket
            val isBoundary = outcome is DeliveryOutcome.Runs && (outcome.runs == match.rules.fourBoundaryRuns || outcome.runs == match.rules.sixBoundaryRuns)
            val isExt = !outcome.isLegal
            BallSummaryUiModel(index, label, isWkt, isExt, isBoundary)
        }

        var dialog: ScoringDialogState = ScoringDialogState.None
        if (!innings.isInningsComplete) {
            when (val action = innings.pendingAction) {
                is PendingAction.BowlerSelectionRequired -> {
                    val available = bowlingTeam.squad.map { bowlerId ->
                        val isPrev = bowlerId == innings.previousBowlerId
                        val bowlerFigs = innings.bowlerFigures[bowlerId]
                        val maxOvers = match.rules.maxOversPerBowler
                        val isLimitReached = maxOvers != null && bowlerFigs != null &&
                                (bowlerFigs.legalDeliveriesBowled / match.rules.ballsPerOver) >= maxOvers
                        val isEnabled = !isPrev && !isLimitReached
                        val sub = when {
                            isPrev -> "Cannot bowl consecutive overs"
                            isLimitReached -> "Bowler over limit reached"
                            else -> null
                        }
                        PlayerSelectionUiModel(bowlerId, bowlingTeam.playerName(bowlerId), isEnabled, sub)
                    }
                    dialog = ScoringDialogState.SelectBowler(
                        availableBowlers = available,
                        previousBowlerId = innings.previousBowlerId,
                        canUndoLastBall = canUndo
                    )
                }
                is PendingAction.NewBatterRequired -> {
                    val available = battingTeam.squad
                        .filter { id ->
                            val card = innings.batterScorecards[id]
                            val isCurrentlyBatting = id == innings.currentStrikerId || id == innings.currentNonStrikerId
                            !isCurrentlyBatting && (card == null || (card.isRetired && card.isNotOut))
                        }
                        .map { PlayerSelectionUiModel(it, battingTeam.playerName(it)) }

                    val targetEndLabel = if (innings.currentStrikerId.isEmpty()) {
                        "Striker End"
                    } else {
                        "Non-Striker End"
                    }

                    dialog = ScoringDialogState.SelectNewBatter(
                        availableBatters = available,
                        targetEnd = action.vacantEnd,
                        targetEndLabel = targetEndLabel,
                        canUndoLastBall = canUndo
                    )
                }
                PendingAction.None -> Unit
            }
        }

        val completionUi = if (innings.isInningsComplete) {
            val res = match.matchResult
            val desc = when (res) {
                is MatchResult.WinByRuns -> {
                    val teamName = if (res.winningTeamId == match.teamA.teamId) match.teamA.teamName else match.teamB.teamName
                    "$teamName won by ${res.runMargin} runs"
                }
                is MatchResult.WinByWickets -> {
                    val teamName = if (res.winningTeamId == match.teamA.teamId) match.teamA.teamName else match.teamB.teamName
                    "$teamName won by ${res.wicketsMargin} wickets (${res.ballsRemaining} balls remaining)"
                }
                MatchResult.Tie -> "Match Tied"
                null -> if (innings.inningsNumber == 1) "1st Innings Complete" else "Innings Complete"
            }
            MatchCompletionUiModel(
                title = if (res != null) "MATCH FINISHED" else "INNINGS COMPLETE",
                resultDescription = desc,
                totalRunsTeamA = match.inningsList.firstOrNull { it.inningsNumber == 1 }?.currentRuns ?: innings.currentRuns,
                totalRunsTeamB = match.inningsList.firstOrNull { it.inningsNumber == 2 }?.currentRuns,
                isTie = res is MatchResult.Tie
            )
        } else null

        return ScoringUiState(
            isLoading = false,
            matchId = match.matchId,
            battingTeamName = battingTeam.teamName,
            bowlingTeamName = bowlingTeam.teamName,
            inningsNumber = innings.inningsNumber,
            totalRuns = innings.currentRuns,
            wicketsFallen = innings.wicketsFallen,
            oversFormatted = innings.oversFormatted,
            targetRuns = innings.targetRuns,
            runRate = crr,
            requiredRunRate = rrr,
            striker = strikerUi,
            nonStriker = nonStrikerUi,
            currentBowler = bowlerUi,
            currentOverBalls = ballsList,
            isFreeHitActive = innings.isFreeHitActive,
            pendingDialog = dialog,
            isKeypadEnabled = dialog is ScoringDialogState.None && !innings.isInningsComplete,
            canUndo = canUndo,
            completionSummary = completionUi
        )
    }

    private fun Double.formatDecimal(decimals: Int): String {
        val multiplier = when (decimals) {
            1 -> 10.0
            2 -> 100.0
            else -> 1.0
        }
        val rounded = kotlin.math.round(this * multiplier) / multiplier
        val intPart = rounded.toLong()
        val fracPart = kotlin.math.round((rounded - intPart) * multiplier).toLong()
        val fracStr = fracPart.toString().padStart(decimals, '0')
        return "$intPart.$fracStr"
    }
}
