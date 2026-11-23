package com.pitchx.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.pitchx.android.scoring.ScoringIntent
import com.pitchx.android.scoring.ScoringScreen
import com.pitchx.android.scoring.ScoringViewModel
import com.pitchx.shared.domain.model.scoring.MatchRules
import com.pitchx.shared.domain.model.scoring.MatchState
import com.pitchx.shared.domain.model.scoring.TeamRoster
import com.pitchx.shared.domain.model.scoring.TossResult
import com.pitchx.shared.domain.repository.EventStore
import com.pitchx.shared.domain.repository.MatchScoringRepository
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val matchScoringRepository: MatchScoringRepository by inject()
    private val eventStore: EventStore by inject()

    private val demoMatchId = "demo_match_sprint_1"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val viewModel = ScoringViewModel(matchScoringRepository, eventStore)

        lifecycleScope.launch {
            seedDemoMatchIfMissing()
            viewModel.processIntent(ScoringIntent.LoadMatch(demoMatchId))
        }

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val uiState by viewModel.uiState.collectAsState()
                    ScoringScreen(
                        uiState = uiState,
                        onIntent = { viewModel.processIntent(it) }
                    )
                }
            }
        }
    }

    private suspend fun seedDemoMatchIfMissing() {
        val existing = matchScoringRepository.getMatchState(demoMatchId)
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
            matchId = demoMatchId,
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

        matchScoringRepository.saveMatchState(demoMatch)
    }
}
