package com.pitchx.shared.data.settings

import com.pitchx.shared.domain.model.settings.ThemeMode
import com.pitchx.shared.domain.model.settings.UserPreferences

interface PreferencesStorage {
    fun load(): UserPreferences
    fun save(preferences: UserPreferences)
}

class InMemoryPreferencesStorage : PreferencesStorage {
    private var current = UserPreferences()
    override fun load(): UserPreferences = current
    override fun save(preferences: UserPreferences) {
        current = preferences
    }
}

internal fun parseThemeMode(raw: String?): ThemeMode =
    ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.OLED_DARK
