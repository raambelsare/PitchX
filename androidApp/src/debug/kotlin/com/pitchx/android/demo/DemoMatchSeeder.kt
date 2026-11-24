package com.pitchx.android.demo

import com.pitchx.shared.domain.model.scoring.MatchRules
import com.pitchx.shared.domain.model.scoring.MatchState
import com.pitchx.shared.domain.model.scoring.TeamRoster
import com.pitchx.shared.domain.model.scoring.TossResult
import com.pitchx.shared.domain.repository.MatchScoringRepository

object DemoMatchSeeder {
    const val DEMO_MATCH_ID = "demo_match_sprint_1"

    suspend fun seedDemoMatchIfMissing(repository: MatchScoringRepository) {
        val existing = repository.getMatchState(DEMO_MATCH_ID)
        if (existing.isSuccess) return

        val demoTeamA = TeamRoster(
            teamId = "team_ind",
            teamName = "India",
            squad = listOf(
                "R. Sharma", "V. Kohli", "S. Yadav", "R. Pant",
                "H. Pandya", "R. Jadeja", "A. Patel", "K. Yadav",
                "M. Siraj", "J. Bumrah", "A. Singh"
            ),
            battingOrder = listOf(
                "R. Sharma", "V. Kohli", "S. Yadav", "R. Pant",
                "H. Pandya", "R. Jadeja", "A. Patel", "K. Yadav",
                "M. Siraj", "J. Bumrah", "A. Singh"
            )
        )

        val demoTeamB = TeamRoster(
            teamId = "team_aus",
            teamName = "Australia",
            squad = listOf(
                "T. Head", "D. Warner", "M. Marsh", "S. Smith",
                "G. Maxwell", "M. Stoinis", "T. David", "P. Cummins",
                "M. Starc", "N. Lyon", "J. Hazlewood"
            ),
            battingOrder = listOf(
                "T. Head", "D. Warner", "M. Marsh", "S. Smith",
                "G. Maxwell", "M. Stoinis", "T. David", "P. Cummins",
                "M. Starc", "N. Lyon", "J. Hazlewood"
            )
        )

        val demoMatch = MatchState(
            matchId = DEMO_MATCH_ID,
            rules = MatchRules(
                maxOvers = 20,
                ballsPerOver = 6,
                playersPerSide = 11,
                allOutWickets = 10,
                maxOversPerBowler = 4,
                fourBoundaryRuns = 4,
                sixBoundaryRuns = 6
            ),
            teamA = demoTeamA,
            teamB = demoTeamB,
            tossResult = TossResult(wonByTeamId = "team_ind", electedToBat = true)
        )

        repository.saveMatchState(demoMatch)
    }
}
