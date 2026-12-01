package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.MatchStatus
import com.pitchx.shared.domain.model.scoring.MatchSummary
import com.pitchx.shared.domain.model.tournament.Tournament

data class DashboardStats(
    val totalMatches: Int = 0,
    val completedMatches: Int = 0,
    val liveCount: Int = 0,
    val tournamentCount: Int = 0,
    val totalPlayers: Int = 0
)

data class DashboardUiModel(
    val liveMatches: List<MatchSummary> = emptyList(),
    val recentCompletedMatches: List<MatchSummary> = emptyList(),
    val activeTournaments: List<Tournament> = emptyList(),
    val quickStats: DashboardStats = DashboardStats()
)

object DashboardProjector {

    fun project(
        matches: List<MatchSummary>,
        tournaments: List<Tournament>,
        totalPlayers: Int
    ): DashboardUiModel {
        val live = matches.filter { it.status == MatchStatus.IN_PROGRESS }
        val completed = matches.filter { it.status == MatchStatus.COMPLETED }
        return DashboardUiModel(
            liveMatches = live,
            recentCompletedMatches = completed.take(5),
            activeTournaments = tournaments.take(3),
            quickStats = DashboardStats(
                totalMatches = matches.size,
                completedMatches = completed.size,
                liveCount = live.size,
                tournamentCount = tournaments.size,
                totalPlayers = totalPlayers
            )
        )
    }
}
