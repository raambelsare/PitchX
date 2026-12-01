package com.pitchx.shared.data.settings

import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.auth.SessionStorage
import com.pitchx.shared.data.auth.StoredSession
import com.pitchx.shared.domain.model.settings.ThemeMode
import com.pitchx.shared.domain.model.settings.UserPreferences
import com.pitchx.shared.domain.repository.SettingsRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class RemoteUserSettingsDto(
    @SerialName("user_id") val userId: String,
    @SerialName("theme_mode") val themeMode: String = "OLED_DARK",
    @SerialName("haptic_scoring") val hapticScoring: Boolean = true,
    @SerialName("auto_sync_wifi_only") val autoSyncWifiOnly: Boolean = false,
    @SerialName("notify_follower_matches") val notifyFollowerMatches: Boolean = true,
    @SerialName("notify_tournaments") val notifyTournaments: Boolean = true
)

class SettingsRepositoryImpl(
    private val storage: PreferencesStorage,
    private val config: SupabaseConfig,
    private val httpClient: HttpClient,
    private val sessionStorage: SessionStorage,
    private val dispatchers: DispatcherProvider
) : SettingsRepository {

    private val state = MutableStateFlow(storage.load())

    override fun observePreferences(): Flow<UserPreferences> = state.asStateFlow()

    override suspend fun getPreferences(): UserPreferences = state.value

    override suspend fun updateThemeMode(mode: ThemeMode) {
        updatePreferences(state.value.copy(themeMode = mode))
    }

    override suspend fun updatePreferences(preferences: UserPreferences) {
        storage.save(preferences)
        state.value = preferences
        pushRemoteQuietly(preferences)
    }

    override suspend fun syncWithRemote() {
        val session = activeSession() ?: return
        runCatching {
            withContext(dispatchers.io) {
                val url = "${config.url.trimEnd('/')}/rest/v1/user_settings?user_id=eq.${session.userId}&select=*"
                val resp = httpClient.get(url) {
                    header("apikey", config.anonKey)
                    header("Authorization", "Bearer ${session.accessToken}")
                }
                if (resp.status.isSuccess()) {
                    resp.body<List<RemoteUserSettingsDto>>().firstOrNull()?.let { dto ->
                        val merged = UserPreferences(
                            themeMode = parseThemeMode(dto.themeMode),
                            hapticScoring = dto.hapticScoring,
                            autoSyncWifiOnly = dto.autoSyncWifiOnly,
                            notifyFollowerMatches = dto.notifyFollowerMatches,
                            notifyTournaments = dto.notifyTournaments
                        )
                        storage.save(merged)
                        state.value = merged
                    } ?: pushRemoteQuietly(state.value)
                }
            }
        }
    }

    private suspend fun pushRemoteQuietly(prefs: UserPreferences) {
        val session = activeSession() ?: return
        runCatching {
            withContext(dispatchers.io) {
                val dto = RemoteUserSettingsDto(
                    userId = session.userId,
                    themeMode = prefs.themeMode.name,
                    hapticScoring = prefs.hapticScoring,
                    autoSyncWifiOnly = prefs.autoSyncWifiOnly,
                    notifyFollowerMatches = prefs.notifyFollowerMatches,
                    notifyTournaments = prefs.notifyTournaments
                )
                httpClient.post("${config.url.trimEnd('/')}/rest/v1/user_settings?on_conflict=user_id") {
                    header("apikey", config.anonKey)
                    header("Authorization", "Bearer ${session.accessToken}")
                    header("Prefer", "resolution=merge-duplicates,return=minimal")
                    contentType(ContentType.Application.Json)
                    setBody(dto)
                }
            }
        }
    }

    private suspend fun activeSession(): StoredSession? {
        if (!config.isConfigured) return null
        val s = sessionStorage.loadSession() ?: return null
        return s.takeIf { !it.isOfflineGuest && it.accessToken.isNotBlank() && it.userId.isNotBlank() }
    }
}
