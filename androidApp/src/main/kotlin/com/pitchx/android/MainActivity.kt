package com.pitchx.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pitchx.shared.domain.model.scoring.OverState
import com.pitchx.shared.domain.repository.MatchRepository
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    // Verify Koin injection of a shared repository from domain
    private val matchRepository: MatchRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PlaceholderScreen(matchRepository)
                }
            }
        }
    }
}

@Composable
fun PlaceholderScreen(
    matchRepository: MatchRepository,
    modifier: Modifier = Modifier
) {
    val matches by matchRepository.observeAllMatches().collectAsState(initial = emptyList())
    val sampleOver = OverState(overNumber = 1)

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "PitchX 2.0",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Android Foundation Verified",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Koin DI: Connected (${matchRepository::class.simpleName})",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Local DB Store: ${matches.size} matches cached",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Domain Cricket Rules: Balls per over = ${sampleOver.rules.ballsPerOver} (${sampleOver.remainingLegalBalls} remaining)",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

