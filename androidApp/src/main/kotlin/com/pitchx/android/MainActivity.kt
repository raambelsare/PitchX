package com.pitchx.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.pitchx.android.demo.DemoMatchSeeder
import com.pitchx.android.navigation.PitchXNavHost
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.android.ui.theme.PitchXTheme
import com.pitchx.shared.domain.model.settings.ThemeMode
import com.pitchx.shared.domain.model.settings.UserPreferences
import com.pitchx.shared.domain.repository.MatchScoringRepository
import com.pitchx.shared.domain.repository.SettingsRepository
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val matchScoringRepository: MatchScoringRepository by inject()
    private val settingsRepository: SettingsRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (BuildConfig.DEBUG) {
            lifecycleScope.launch {
                DemoMatchSeeder.seedDemoMatchIfMissing(matchScoringRepository)
            }
        }

        setContent {
            val prefs by settingsRepository.observePreferences().collectAsState(initial = UserPreferences())
            val isSystemDark = isSystemInDarkTheme()
            val isDark = when (prefs.themeMode) {
                ThemeMode.OLED_DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemDark
            }
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
            PitchXTheme(themeMode = prefs.themeMode, hapticsEnabled = prefs.hapticScoring) {
                Surface(modifier = Modifier.fillMaxSize(), color = PitchXColors.PitchXOledBlack) {
                    PitchXNavHost()
                }
            }
        }
    }
}
