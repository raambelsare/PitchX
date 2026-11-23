package com.pitchx.shared.domain.model.scoring

data class TeamRoster(
    val teamId: String,
    val teamName: String,
    val squad: List<String>,
    val battingOrder: List<String>
)

data class TossResult(
    val wonByTeamId: String,
    val electedToBat: Boolean
)

data class MatchState(
    val matchId: String,
    val rules: MatchRules,
    val teamA: TeamRoster,
    val teamB: TeamRoster,
    val tossResult: TossResult,
    val inningsList: List<InningsState> = emptyList(),
    val matchResult: MatchResult? = null
)
