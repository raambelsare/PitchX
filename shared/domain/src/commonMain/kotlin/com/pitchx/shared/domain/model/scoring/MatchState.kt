package com.pitchx.shared.domain.model.scoring

enum class MatchStatus {
    NOT_STARTED,
    IN_PROGRESS,
    COMPLETED
}

data class TeamRoster(
    val teamId: String,
    val teamName: String,
    val squad: List<String>,
    val battingOrder: List<String> = squad,
    val players: List<Player> = squad.map { Player(id = it, name = it) }
) {
    fun playerName(playerId: String): String =
        players.firstOrNull { it.id == playerId }?.name ?: playerId

    companion object {
        fun fromPlayers(
            teamId: String,
            teamName: String,
            players: List<Player>,
            battingOrder: List<String> = players.map { it.id }
        ): TeamRoster = TeamRoster(
            teamId = teamId,
            teamName = teamName,
            squad = players.map { it.id },
            battingOrder = battingOrder,
            players = players
        )
    }
}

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
) {
    val status: MatchStatus
        get() = when {
            matchResult != null -> MatchStatus.COMPLETED
            inningsList.isEmpty() -> MatchStatus.NOT_STARTED
            else -> MatchStatus.IN_PROGRESS
        }
}
