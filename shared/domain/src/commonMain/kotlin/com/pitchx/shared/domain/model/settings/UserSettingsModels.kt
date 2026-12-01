package com.pitchx.shared.domain.model.settings

enum class ThemeMode {
    OLED_DARK,
    LIGHT,
    SYSTEM
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.OLED_DARK,
    val hapticScoring: Boolean = true,
    val autoSyncWifiOnly: Boolean = false,
    val notifyFollowerMatches: Boolean = true,
    val notifyTournaments: Boolean = true
)
