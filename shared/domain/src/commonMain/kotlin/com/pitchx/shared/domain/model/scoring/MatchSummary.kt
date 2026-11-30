package com.pitchx.shared.domain.model.scoring

data class MatchSummary(
    val matchId: String,
    val title: String,
    val teamAName: String,
    val teamBName: String,
    val maxOvers: Int,
    val ballsPerOver: Int,
    val createdAtEpochMs: Long,
    val status: MatchStatus,
    val currentInningsNumber: Int? = null,
    val battingTeamName: String? = null,
    val currentRuns: Int? = null,
    val wicketsFallen: Int? = null,
    val oversFormatted: String? = null,
    val targetRuns: Int? = null,
    val matchResult: MatchResult? = null
)
