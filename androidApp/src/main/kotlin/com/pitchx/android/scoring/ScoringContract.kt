package com.pitchx.android.scoring

import com.pitchx.shared.domain.model.scoring.DeliveryOutcome
import com.pitchx.shared.domain.model.scoring.PitchEnd
import com.pitchx.shared.domain.model.scoring.WicketType

enum class ExtraTypePrompt {
    WIDE,
    NO_BALL,
    BYE,
    LEG_BYE,
    PENALTY
}

data class PlayerSelectionUiModel(
    val playerId: String,
    val playerName: String,
    val isEnabled: Boolean = true,
    val subtitle: String? = null
)

data class BatterDisplayUiModel(
    val playerId: String,
    val name: String,
    val runs: Int,
    val balls: Int,
    val fours: Int,
    val sixes: Int,
    val strikeRate: String,
    val isStriker: Boolean
)

data class BowlerDisplayUiModel(
    val playerId: String,
    val name: String,
    val overs: String,
    val maidens: Int,
    val runsConceded: Int,
    val wickets: Int,
    val economy: String
)

data class BallSummaryUiModel(
    val ballIndex: Int,
    val displayLabel: String,
    val isWicket: Boolean = false,
    val isExtra: Boolean = false,
    val isBoundary: Boolean = false
)

data class MatchCompletionUiModel(
    val title: String,
    val resultDescription: String,
    val totalRunsTeamA: Int,
    val totalRunsTeamB: Int?,
    val isTie: Boolean = false
)

sealed interface ScoringDialogState {
    data object None : ScoringDialogState

    data class SelectOpeners(
        val availableBatters: List<PlayerSelectionUiModel>,
        val inningsNumber: Int
    ) : ScoringDialogState

    data class SelectBowler(
        val availableBowlers: List<PlayerSelectionUiModel>,
        val previousBowlerId: String?,
        val canUndoLastBall: Boolean = true
    ) : ScoringDialogState

    data class SelectNewBatter(
        val availableBatters: List<PlayerSelectionUiModel>,
        val targetEnd: PitchEnd,
        val targetEndLabel: String,
        val canUndoLastBall: Boolean = true
    ) : ScoringDialogState

    data class DismissalDetailsPrompt(
        val outcomeType: WicketType,
        val strikerId: String,
        val nonStrikerId: String,
        val strikerName: String,
        val nonStrikerName: String,
        val availableFielders: List<PlayerSelectionUiModel>
    ) : ScoringDialogState

    data class CustomExtrasPrompt(
        val extraType: ExtraTypePrompt
    ) : ScoringDialogState

    data class RetireBatterPrompt(
        val strikerId: String,
        val strikerName: String,
        val nonStrikerId: String,
        val nonStrikerName: String
    ) : ScoringDialogState

    data class AdjustRulesPrompt(
        val currentMaxOvers: Int,
        val currentTargetRuns: Int?
    ) : ScoringDialogState
}

data class ScoringUiState(
    val isLoading: Boolean = false,
    val matchId: String = "",
    val battingTeamName: String = "",
    val bowlingTeamName: String = "",
    val inningsNumber: Int = 1,
    val totalRuns: Int = 0,
    val wicketsFallen: Int = 0,
    val oversFormatted: String = "0.0",
    val targetRuns: Int? = null,
    val runRate: String = "0.00",
    val requiredRunRate: String? = null,
    val striker: BatterDisplayUiModel? = null,
    val nonStriker: BatterDisplayUiModel? = null,
    val currentBowler: BowlerDisplayUiModel? = null,
    val currentOverBalls: List<BallSummaryUiModel> = emptyList(),
    val isFreeHitActive: Boolean = false,
    val pendingDialog: ScoringDialogState = ScoringDialogState.None,
    val isKeypadEnabled: Boolean = true,
    val canUndo: Boolean = false,
    val errorMessage: String? = null,
    val completionSummary: MatchCompletionUiModel? = null
)

sealed interface ScoringIntent {
    data class LoadMatch(val matchId: String) : ScoringIntent
    data class RecordRuns(val runs: Int) : ScoringIntent
    data object RecordWide : ScoringIntent
    data object RecordNoBall : ScoringIntent
    data class PromptWicket(val wicketType: WicketType) : ScoringIntent
    data class PromptCustomRuns(val extraType: ExtraTypePrompt) : ScoringIntent
    data class SubmitOpeners(val strikerId: String, val nonStrikerId: String) : ScoringIntent
    data class SubmitBowlerSelection(val bowlerId: String) : ScoringIntent
    data class SubmitNewBatter(val batterId: String) : ScoringIntent
    data class SubmitDismissal(
        val type: WicketType,
        val dismissedBatterId: String,
        val dismissedAtEnd: PitchEnd,
        val runsRan: Int = 0,
        val assistedById: String? = null
    ) : ScoringIntent
    data class SubmitCustomExtras(
        val outcome: DeliveryOutcome,
        val runsRan: Int = 0
    ) : ScoringIntent
    data object StartSecondInnings : ScoringIntent
    data object StartSuperOver : ScoringIntent
    data object PromptRetireBatter : ScoringIntent
    data class SubmitRetireBatter(val batterId: String, val isOut: Boolean) : ScoringIntent
    data object PromptAdjustRules : ScoringIntent
    data class SubmitAdjustRules(val newMaxOvers: Int?, val newTargetRuns: Int?, val reason: String) : ScoringIntent
    data object DismissDialog : ScoringIntent
    data object DismissError : ScoringIntent
    data object UndoLastAction : ScoringIntent
}
