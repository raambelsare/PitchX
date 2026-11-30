package com.pitchx.shared.data.auth

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

@Serializable
data class StoredSession(
    val accessToken: String = "",
    val refreshToken: String = "",
    val userId: String = "",
    val email: String? = null,
    val displayName: String? = null,
    val provider: String = "EMAIL_PASSWORD",
    val isOfflineGuest: Boolean = false
)

interface SessionStorage {
    suspend fun loadSession(): StoredSession?
    suspend fun saveSession(session: StoredSession)
    suspend fun clearSession()
}

class InMemorySessionStorage : SessionStorage {
    private val mutex = Mutex()
    private var current: StoredSession? = null

    override suspend fun loadSession(): StoredSession? = mutex.withLock { current }

    override suspend fun saveSession(session: StoredSession) {
        mutex.withLock { current = session }
    }

    override suspend fun clearSession() {
        mutex.withLock { current = null }
    }
}
