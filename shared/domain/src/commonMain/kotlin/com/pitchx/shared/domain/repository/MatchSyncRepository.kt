package com.pitchx.shared.domain.repository

import com.pitchx.shared.core.result.PitchXResult
import kotlinx.coroutines.flow.Flow

sealed interface SyncResult {
    data class Success(
        val pushedMatches: Int = 0,
        val pushedEvents: Int = 0,
        val pulledEvents: Int = 0
    ) : SyncResult

    data object OfflineOrUnconfigured : SyncResult

    data class Failure(
        val message: String,
        val cause: Throwable? = null
    ) : SyncResult
}

data class SyncStatus(
    val isConfigured: Boolean = false,
    val pendingMatchCount: Int = 0,
    val pendingEventCount: Int = 0,
    val lastSyncedAtMs: Long? = null,
    val isSyncing: Boolean = false
) {
    val totalPending: Int
        get() = pendingMatchCount + pendingEventCount
}

interface MatchSyncRepository {
    fun observeSyncStatus(): Flow<SyncStatus>
    suspend fun refreshSyncStatus()
    suspend fun pushPendingChanges(): SyncResult
    suspend fun pullMatchEvents(matchId: String): SyncResult
    suspend fun setMatchPublic(matchId: String, isPublic: Boolean): PitchXResult<Unit>
    suspend fun isMatchPublic(matchId: String): Boolean
}
