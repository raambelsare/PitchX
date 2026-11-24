package com.pitchx.shared.domain.model.scoring

sealed interface MatchResult {
    val winningTeamId: String?

    data class WinByRuns(
        override val winningTeamId: String,
        val runMargin: Int
    ) : MatchResult

    data class WinByWickets(
        override val winningTeamId: String,
        val wicketsMargin: Int,
        val ballsRemaining: Int
    ) : MatchResult

    data object Tie : MatchResult {
        override val winningTeamId: String? = null
    }
}
