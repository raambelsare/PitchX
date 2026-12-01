package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.MatchStatus
import com.pitchx.shared.domain.model.scoring.MatchSummary
import com.pitchx.shared.domain.model.tournament.Tournament
import com.pitchx.shared.domain.model.tournament.TournamentFormat
import kotlin.test.Test
import kotlin.test.assertEquals

class DashboardProjectorTest {

    private fun summary(id: String, status: MatchStatus) = MatchSummary(
        matchId = id,
        title = "Match $id",
        teamAName = "Team A",
        teamBName = "Team B",
        maxOvers = 10,
        ballsPerOver = 6,
        createdAtEpochMs = 1000L,
        status = status
    )

    private fun tournament(id: String) = Tournament(
        id = id,
        name = "Cup $id",
        format = TournamentFormat.ROUND_ROBIN,
        preset = MatchPreset.BOX,
        teams = listOf("A", "B"),
        createdAt = 1000L
    )

    @Test
    fun projectsLiveRecentCompletedAndCapsLists() {
        val matches = listOf(
            summary("l1", MatchStatus.IN_PROGRESS),
            summary("n1", MatchStatus.NOT_STARTED),
            summary("c1", MatchStatus.COMPLETED),
            summary("c2", MatchStatus.COMPLETED),
            summary("c3", MatchStatus.COMPLETED),
            summary("c4", MatchStatus.COMPLETED),
            summary("c5", MatchStatus.COMPLETED),
            summary("c6", MatchStatus.COMPLETED)
        )
        val tournaments = (1..4).map { tournament("t$it") }

        val ui = DashboardProjector.project(matches, tournaments, totalPlayers = 18)

        assertEquals(listOf("l1"), ui.liveMatches.map { it.matchId })
        assertEquals(5, ui.recentCompletedMatches.size)
        assertEquals(3, ui.activeTournaments.size)
        assertEquals(8, ui.quickStats.totalMatches)
        assertEquals(6, ui.quickStats.completedMatches)
        assertEquals(1, ui.quickStats.liveCount)
        assertEquals(4, ui.quickStats.tournamentCount)
        assertEquals(18, ui.quickStats.totalPlayers)
    }
}
