package com.pitchx.shared.data.settings

import com.pitchx.shared.domain.model.settings.UserPreferences
import platform.Foundation.NSUserDefaults

class IosPreferencesStorage : PreferencesStorage {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun load(): UserPreferences = UserPreferences(
        themeMode = parseThemeMode(defaults.stringForKey(KEY_THEME)),
        hapticScoring = defaults.objectForKey(KEY_HAPTIC)?.let { defaults.boolForKey(KEY_HAPTIC) } ?: true,
        autoSyncWifiOnly = defaults.objectForKey(KEY_WIFI)?.let { defaults.boolForKey(KEY_WIFI) } ?: false,
        notifyFollowerMatches = defaults.objectForKey(KEY_NOTIFY_FOLLOWERS)?.let { defaults.boolForKey(KEY_NOTIFY_FOLLOWERS) } ?: true,
        notifyTournaments = defaults.objectForKey(KEY_NOTIFY_TOURNAMENTS)?.let { defaults.boolForKey(KEY_NOTIFY_TOURNAMENTS) } ?: true
    )

    override fun save(preferences: UserPreferences) {
        defaults.setObject(preferences.themeMode.name, forKey = KEY_THEME)
        defaults.setBool(preferences.hapticScoring, forKey = KEY_HAPTIC)
        defaults.setBool(preferences.autoSyncWifiOnly, forKey = KEY_WIFI)
        defaults.setBool(preferences.notifyFollowerMatches, forKey = KEY_NOTIFY_FOLLOWERS)
        defaults.setBool(preferences.notifyTournaments, forKey = KEY_NOTIFY_TOURNAMENTS)
    }

    private companion object {
        const val KEY_THEME = "pitchx_theme_mode"
        const val KEY_HAPTIC = "pitchx_haptic_scoring"
        const val KEY_WIFI = "pitchx_auto_sync_wifi_only"
        const val KEY_NOTIFY_FOLLOWERS = "pitchx_notify_follower_matches"
        const val KEY_NOTIFY_TOURNAMENTS = "pitchx_notify_tournaments"
    }
}
