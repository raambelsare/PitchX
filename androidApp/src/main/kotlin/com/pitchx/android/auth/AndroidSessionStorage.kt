package com.pitchx.android.auth

import android.content.Context
import android.content.SharedPreferences
import com.pitchx.shared.data.auth.SessionStorage
import com.pitchx.shared.data.auth.StoredSession
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AndroidSessionStorage(context: Context) : SessionStorage {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun loadSession(): StoredSession? = mutex.withLock {
        val raw = prefs.getString(KEY_SESSION, null) ?: return@withLock null
        runCatching { json.decodeFromString<StoredSession>(raw) }.getOrNull()
    }

    override suspend fun saveSession(session: StoredSession) {
        mutex.withLock {
            prefs.edit().putString(KEY_SESSION, json.encodeToString(session)).apply()
        }
    }

    override suspend fun clearSession() {
        mutex.withLock {
            prefs.edit().remove(KEY_SESSION).apply()
        }
    }

    private companion object {
        const val PREFS_NAME = "pitchx_auth_prefs"
        const val KEY_SESSION = "stored_session"
    }
}
