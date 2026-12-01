package com.pitchx.shared.data.settings

import android.content.Context
import android.content.SharedPreferences
import com.pitchx.shared.domain.model.settings.UserPreferences

class AndroidPreferencesStorage(context: Context) : PreferencesStorage {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("pitchx_user_prefs", Context.MODE_PRIVATE)

    override fun load(): UserPreferences = UserPreferences(
        themeMode = parseThemeMode(prefs.getString(KEY_THEME, null)),
        hapticScoring = prefs.getBoolean(KEY_HAPTIC, true),
        autoSyncWifiOnly = prefs.getBoolean(KEY_WIFI, false),
        notifyFollowerMatches = prefs.getBoolean(KEY_NOTIFY_FOLLOWERS, true),
        notifyTournaments = prefs.getBoolean(KEY_NOTIFY_TOURNAMENTS, true)
    )

    override fun save(preferences: UserPreferences) {
        prefs.edit()
            .putString(KEY_THEME, preferences.themeMode.name)
            .putBoolean(KEY_HAPTIC, preferences.hapticScoring)
            .putBoolean(KEY_WIFI, preferences.autoSyncWifiOnly)
            .putBoolean(KEY_NOTIFY_FOLLOWERS, preferences.notifyFollowerMatches)
            .putBoolean(KEY_NOTIFY_TOURNAMENTS, preferences.notifyTournaments)
            .apply()
    }

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_HAPTIC = "haptic_scoring"
        const val KEY_WIFI = "auto_sync_wifi_only"
        const val KEY_NOTIFY_FOLLOWERS = "notify_follower_matches"
        const val KEY_NOTIFY_TOURNAMENTS = "notify_tournaments"
    }
}
