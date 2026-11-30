package com.pitchx.shared.data.auth

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import platform.Foundation.NSUserDefaults

class IosSessionStorage : SessionStorage {
    private val defaults = NSUserDefaults.standardUserDefaults
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun loadSession(): StoredSession? = mutex.withLock {
        val raw = defaults.stringForKey(KEY_SESSION) ?: return@withLock null
        runCatching { json.decodeFromString<StoredSession>(raw) }.getOrNull()
    }

    override suspend fun saveSession(session: StoredSession) {
        mutex.withLock {
            defaults.setObject(json.encodeToString(session), forKey = KEY_SESSION)
        }
    }

    override suspend fun clearSession() {
        mutex.withLock {
            defaults.removeObjectForKey(KEY_SESSION)
        }
    }

    private companion object {
        const val KEY_SESSION = "pitchx_stored_session"
    }
}
