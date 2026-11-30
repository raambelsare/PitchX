package com.pitchx.shared.domain.model.tournament

import com.pitchx.shared.domain.model.scoring.MatchPreset

enum class TournamentFormat {
    ROUND_ROBIN,
    KNOCKOUT
}

data class Tournament(
    val id: String,
    val name: String,
    val format: TournamentFormat,
    val preset: MatchPreset,
    val teams: List<String>,
    val createdAt: Long
)

data class TournamentFixture(
    val id: String,
    val tournamentId: String,
    val roundNumber: Int,
    val teamAName: String,
    val teamBName: String,
    val matchId: String? = null
)

data class PointsTableRow(
    val teamName: String,
    val played: Int = 0,
    val won: Int = 0,
    val lost: Int = 0,
    val tied: Int = 0,
    val points: Int = 0,
    val netRunRate: Double = 0.0,
    val runsScored: Int = 0,
    val oversFaced: Double = 0.0,
    val runsConceded: Int = 0,
    val oversBowled: Double = 0.0
)

data class LeaderboardEntry(
    val playerId: String,
    val playerName: String,
    val teamName: String,
    val primaryStat: String,
    val secondaryStat: String = ""
)

data class TournamentLeaderboards(
    val mostRuns: List<LeaderboardEntry>,
    val mostWickets: List<LeaderboardEntry>,
    val mostSixes: List<LeaderboardEntry>,
    val bestEconomy: List<LeaderboardEntry>
)
