package com.pitchx.shared.data.sync

import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.core.result.PitchXError
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.data.auth.SessionStorage
import com.pitchx.shared.data.auth.StoredSession
import com.pitchx.shared.data.local.Match_event_record
import com.pitchx.shared.data.local.Match_record
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.local.serialization.scoringJson
import com.pitchx.shared.domain.repository.MatchSyncRepository
import com.pitchx.shared.domain.repository.SyncResult
import com.pitchx.shared.domain.repository.SyncStatus
import com.pitchx.shared.domain.util.TimeProvider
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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

class MatchSyncEngine(
    private val config: SupabaseConfig,
    private val httpClient: HttpClient,
    private val database: PitchXDatabase,
    private val sessionStorage: SessionStorage,
    private val timeProvider: TimeProvider,
    private val dispatcherProvider: DispatcherProvider,
    private val json: Json = scoringJson
) : MatchSyncRepository {

    private val syncStatus = MutableStateFlow(SyncStatus(isConfigured = config.isConfigured))

    override fun observeSyncStatus(): Flow<SyncStatus> = syncStatus.asStateFlow()

    override suspend fun refreshSyncStatus() {
        withContext(dispatcherProvider.io) {
            val queries = database.pitchXDatabaseQueries
            val pendingMatches = queries.countUnsyncedMatches().executeAsOne().toInt()
            val pendingEvents = queries.countUnsyncedEvents().executeAsOne().toInt()
            val lastSynced = queries.selectLastSyncedAt().executeAsOneOrNull()?.MAX
            syncStatus.value = syncStatus.value.copy(
                isConfigured = config.isConfigured,
                pendingMatchCount = pendingMatches,
                pendingEventCount = pendingEvents,
                lastSyncedAtMs = lastSynced
            )
        }
    }

    override suspend fun pushPendingChanges(): SyncResult {
        if (!config.isConfigured) return SyncResult.OfflineOrUnconfigured
        val session = activeAuthSession() ?: return SyncResult.OfflineOrUnconfigured
        syncStatus.value = syncStatus.value.copy(isSyncing = true)
        return try {
            withContext(dispatcherProvider.io) {
                val queries = database.pitchXDatabaseQueries
                val matches = queries.selectUnsyncedMatches().executeAsList()
                val events = queries.selectUnsyncedEvents().executeAsList()
                val nowMs = timeProvider.nowEpochMs()
                val pushedMatches = pushMatches(matches, session, nowMs)
                val pushedEvents = pushEvents(events, session, nowMs)
                SyncResult.Success(pushedMatches = pushedMatches, pushedEvents = pushedEvents)
            }
        } catch (e: Exception) {
            SyncResult.Failure(e.message ?: "Sync push failed", e)
        } finally {
            syncStatus.value = syncStatus.value.copy(isSyncing = false)
            refreshSyncStatus()
        }
    }

    override suspend fun pullMatchEvents(matchId: String): SyncResult {
        if (!config.isConfigured) return SyncResult.OfflineOrUnconfigured
        val trimmedId = matchId.trim()
        if (trimmedId.isBlank()) return SyncResult.Failure("Match ID cannot be blank")
        syncStatus.value = syncStatus.value.copy(isSyncing = true)
        return try {
            withContext(dispatcherProvider.io) {
                val session = sessionStorage.loadSession()?.takeIf { !it.isOfflineGuest }
                val remoteMatch = fetchRemoteMatch(trimmedId, session)
                    ?: return@withContext SyncResult.Failure("Match not found or not public")
                val remoteEvents = fetchRemoteEvents(trimmedId, session)
                val nowMs = timeProvider.nowEpochMs()
                persistPulledData(remoteMatch, remoteEvents, nowMs)
                SyncResult.Success(pulledEvents = remoteEvents.size)
            }
        } catch (e: Exception) {
            SyncResult.Failure(e.message ?: "Sync pull failed", e)
        } finally {
            syncStatus.value = syncStatus.value.copy(isSyncing = false)
            refreshSyncStatus()
        }
    }

    override suspend fun setMatchPublic(matchId: String, isPublic: Boolean): PitchXResult<Unit> {
        return runCatching {
            withContext(dispatcherProvider.io) {
                database.pitchXDatabaseQueries.updateMatchPublic(if (isPublic) 1L else 0L, matchId)
            }
            refreshSyncStatus()
            PitchXResult.Success(Unit)
        }.getOrElse { PitchXResult.Failure(PitchXError.Database(it.message ?: "Failed to update visibility", it)) }
    }

    override suspend fun isMatchPublic(matchId: String): Boolean =
        withContext(dispatcherProvider.io) {
            database.pitchXDatabaseQueries.selectMatchById(matchId).executeAsOneOrNull()?.is_public == 1L
        }

    private suspend fun activeAuthSession(): StoredSession? {
        val session = sessionStorage.loadSession() ?: return null
        if (session.isOfflineGuest || session.accessToken.isBlank() || session.userId.isBlank()) {
            return null
        }
        return session
    }

    private suspend fun pushMatches(
        matches: List<Match_record>,
        session: StoredSession,
        nowMs: Long
    ): Int {
        var count = 0
        for (match in matches) {
            val dto = match.toRemoteDto(session.userId)
            val response = httpClient.post("${baseUrl()}/rest/v1/matches?on_conflict=id") {
                applyAuthHeaders(session.accessToken)
                header("Prefer", "resolution=merge-duplicates,return=minimal")
                contentType(ContentType.Application.Json)
                setBody(dto)
            }
            if (!response.status.isSuccess()) {
                throw IllegalStateException("Match push failed (${response.status.value})")
            }
            database.pitchXDatabaseQueries.markMatchSyncedAt(nowMs, match.id)
            count++
        }
        return count
    }

    private suspend fun pushEvents(
        events: List<Match_event_record>,
        session: StoredSession,
        nowMs: Long
    ): Int {
        var count = 0
        for (event in events) {
            val dto = event.toRemoteDto(session.userId)
            val url = "${baseUrl()}/rest/v1/match_events?on_conflict=match_id,innings_number,sequence_number"
            val response = httpClient.post(url) {
                applyAuthHeaders(session.accessToken)
                header("Prefer", "resolution=merge-duplicates,return=minimal")
                contentType(ContentType.Application.Json)
                setBody(dto)
            }
            if (!response.status.isSuccess()) {
                throw IllegalStateException("Event push failed (${response.status.value})")
            }
            database.pitchXDatabaseQueries.markEventSyncedAt(nowMs, event.id)
            count++
        }
        return count
    }

    private suspend fun fetchRemoteMatch(matchId: String, session: StoredSession?): RemoteMatchDto? {
        val response = httpClient.get("${baseUrl()}/rest/v1/matches?id=eq.$matchId&select=*") {
            applyAuthHeaders(session?.accessToken)
        }
        if (!response.status.isSuccess()) {
            throw IllegalStateException("Match fetch failed (${response.status.value})")
        }
        return response.body<List<RemoteMatchDto>>().firstOrNull()
    }

    private suspend fun fetchRemoteEvents(
        matchId: String,
        session: StoredSession?
    ): List<RemoteMatchEventDto> {
        val url = "${baseUrl()}/rest/v1/match_events?match_id=eq.$matchId&order=innings_number.asc,sequence_number.asc"
        val response = httpClient.get(url) {
            applyAuthHeaders(session?.accessToken)
        }
        if (!response.status.isSuccess()) {
            throw IllegalStateException("Events fetch failed (${response.status.value})")
        }
        return response.body()
    }

    private fun persistPulledData(
        remoteMatch: RemoteMatchDto,
        remoteEvents: List<RemoteMatchEventDto>,
        nowMs: Long
    ) {
        val queries = database.pitchXDatabaseQueries
        database.transaction {
            queries.upsertPulledMatch(
                id = remoteMatch.id,
                title = remoteMatch.title,
                match_format = remoteMatch.matchFormat,
                overs = remoteMatch.overs.toLong(),
                created_at = remoteMatch.clientCreatedAt ?: nowMs,
                synced = 1L,
                rules_json = remoteMatch.rulesJson?.toString() ?: "{}",
                team_a_json = remoteMatch.teamAJson?.toString() ?: "{}",
                team_b_json = remoteMatch.teamBJson?.toString() ?: "{}",
                toss_winner_team_id = remoteMatch.tossWinnerTeamId,
                toss_elected_to_bat = if (remoteMatch.tossElectedToBat != false) 1L else 0L,
                match_status = remoteMatch.matchStatus,
                match_result_json = remoteMatch.matchResultJson?.toString(),
                synced_at = nowMs,
                is_public = if (remoteMatch.isPublic) 1L else 0L
            )
            for (event in remoteEvents) {
                queries.upsertPulledEvent(
                    id = event.id,
                    match_id = event.matchId,
                    innings_number = event.inningsNumber.toLong(),
                    sequence_number = event.sequenceNumber,
                    timestamp_epoch_ms = event.timestampEpochMs,
                    event_type = event.eventType,
                    event_payload_json = event.eventPayloadJson.toString(),
                    is_voided = if (event.voidedAt != null) 1L else 0L,
                    voided_by_event_id = event.voidedByEventId,
                    synced_at = nowMs
                )
            }
        }
    }

    private fun io.ktor.client.request.HttpRequestBuilder.applyAuthHeaders(accessToken: String?) {
        header("apikey", config.anonKey)
        if (!accessToken.isNullOrBlank()) {
            header("Authorization", "Bearer $accessToken")
        }
    }

    private fun baseUrl(): String = config.url.trimEnd('/')

    private fun parseJsonOrNull(raw: String?): JsonElement? =
        raw?.takeIf { it.isNotBlank() }?.let { json.parseToJsonElement(it) }

    private fun Match_record.toRemoteDto(ownerId: String): RemoteMatchDto = RemoteMatchDto(
        id = id,
        title = title,
        matchFormat = match_format,
        overs = overs.toInt(),
        ownerId = ownerId,
        isPublic = is_public == 1L,
        rulesJson = parseJsonOrNull(rules_json),
        teamAJson = parseJsonOrNull(team_a_json),
        teamBJson = parseJsonOrNull(team_b_json),
        tossWinnerTeamId = toss_winner_team_id,
        tossElectedToBat = toss_elected_to_bat == 1L,
        matchStatus = match_status,
        matchResultJson = parseJsonOrNull(match_result_json),
        clientCreatedAt = created_at
    )

    private fun Match_event_record.toRemoteDto(ownerId: String): RemoteMatchEventDto = RemoteMatchEventDto(
        id = id,
        matchId = match_id,
        ownerId = ownerId,
        inningsNumber = innings_number.toInt(),
        sequenceNumber = sequence_number,
        timestampEpochMs = timestamp_epoch_ms,
        eventType = event_type,
        eventPayloadJson = json.parseToJsonElement(event_payload_json),
        voidedByEventId = voided_by_event_id
    )
}
