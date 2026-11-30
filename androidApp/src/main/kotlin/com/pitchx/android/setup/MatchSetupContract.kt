package com.pitchx.android.setup

import com.pitchx.shared.domain.engine.MatchSetupValidationErrors
import com.pitchx.shared.domain.engine.TossWinnerSide
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.Player
import kotlinx.serialization.Serializable

@Serializable
data class MatchSetupDraft(
    val preset: MatchPreset = MatchPreset.LEATHER,
    val teamAName: String = "",
    val teamBName: String = "",
    val teamAPlayers: List<String> = listOf("", ""),
    val teamBPlayers: List<String> = listOf("", ""),
    val maxOvers: String = "20",
    val ballsPerOver: String = "6",
    val maxOversPerBowler: String = "4",
    val allowLastManStanding: Boolean = false,
    val runsDeductedOnWicket: String = "0",
    val rebowlWide: Boolean = true,
    val rebowlNoBall: Boolean = true,
    val tossWinnerSide: TossWinnerSide? = TossWinnerSide.TEAM_A,
    val electedToBat: Boolean = true
)

data class MatchSetupUiState(
    val draft: MatchSetupDraft = MatchSetupDraft(),
    val errors: MatchSetupValidationErrors = MatchSetupValidationErrors(),
    val existingPlayers: List<Player> = emptyList(),
    val isSubmitting: Boolean = false,
    val submissionError: String? = null
)

sealed interface MatchSetupIntent {
    data class SelectPreset(val preset: MatchPreset) : MatchSetupIntent
    data class UpdateTeamAName(val name: String) : MatchSetupIntent
    data class UpdateTeamBName(val name: String) : MatchSetupIntent
    data class UpdateMaxOvers(val value: String) : MatchSetupIntent
    data class UpdateBallsPerOver(val value: String) : MatchSetupIntent
    data class UpdateMaxOversPerBowler(val value: String) : MatchSetupIntent
    data class ToggleLastManStanding(val enabled: Boolean) : MatchSetupIntent
    data class UpdateRunsDeductedOnWicket(val value: String) : MatchSetupIntent
    data class ToggleRebowlWide(val enabled: Boolean) : MatchSetupIntent
    data class ToggleRebowlNoBall(val enabled: Boolean) : MatchSetupIntent
    data class UpdatePlayerName(val isTeamA: Boolean, val index: Int, val name: String) : MatchSetupIntent
    data class AddPlayerSlot(val isTeamA: Boolean) : MatchSetupIntent
    data class RemovePlayerSlot(val isTeamA: Boolean, val index: Int) : MatchSetupIntent
    data class SelectTossWinner(val side: TossWinnerSide) : MatchSetupIntent
    data class SelectTossDecision(val electedToBat: Boolean) : MatchSetupIntent
    data object SubmitMatch : MatchSetupIntent
    data object DismissError : MatchSetupIntent
}
