package com.pitchx.shared.domain.repository

import com.pitchx.shared.domain.model.settings.ThemeMode
import com.pitchx.shared.domain.model.settings.UserPreferences
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observePreferences(): Flow<UserPreferences>
    suspend fun getPreferences(): UserPreferences
    suspend fun updateThemeMode(mode: ThemeMode)
    suspend fun updatePreferences(preferences: UserPreferences)
    suspend fun syncWithRemote()
}
