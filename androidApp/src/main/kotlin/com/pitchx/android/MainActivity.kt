package com.pitchx.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.pitchx.android.demo.DemoMatchSeeder
import com.pitchx.android.navigation.PitchXNavHost
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.android.ui.theme.PitchXTheme
import com.pitchx.shared.domain.repository.MatchScoringRepository
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val matchScoringRepository: MatchScoringRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (BuildConfig.DEBUG) {
            lifecycleScope.launch {
                DemoMatchSeeder.seedDemoMatchIfMissing(matchScoringRepository)
            }
        }

        setContent {
            PitchXTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = PitchXColors.PitchXDarkBg
                ) {
                    PitchXNavHost()
                }
            }
        }
    }
}
