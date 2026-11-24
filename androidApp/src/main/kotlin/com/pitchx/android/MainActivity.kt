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
import com.pitchx.shared.domain.repository.MatchScoringRepository
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {

    private val matchScoringRepository: MatchScoringRepository by inject()
    private val scoringViewModel: ScoringViewModel by viewModel()

    private val demoMatchId = "demo_match_sprint_1"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch {
            if (BuildConfig.DEBUG) {
                com.pitchx.android.demo.DemoMatchSeeder.seedDemoMatchIfMissing(matchScoringRepository)
            }
            scoringViewModel.processIntent(ScoringIntent.LoadMatch(demoMatchId))
        }

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val uiState by scoringViewModel.uiState.collectAsState()
                    ScoringScreen(
                        uiState = uiState,
                        onIntent = { scoringViewModel.processIntent(it) }
                    )
                }
            }
        }
    }
}
