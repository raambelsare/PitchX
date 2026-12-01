package com.pitchx.shared.data.social

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.core.result.PitchXError
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.data.auth.SessionStorage
import com.pitchx.shared.data.auth.StoredSession
import com.pitchx.shared.data.local.Local_user_profile
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.local.serialization.scoringJson
import com.pitchx.shared.data.sync.RemoteMatchDto
import com.pitchx.shared.domain.engine.CareerStatsAggregator
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.ScoringResult
import com.pitchx.shared.domain.model.social.*
import com.pitchx.shared.domain.repository.SocialFeedRepository
import com.pitchx.shared.domain.repository.TournamentRepository
import com.pitchx.shared.domain.util.TimeProvider
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

class SupabaseSocialFeedRepositoryImpl(
    private val config: SupabaseConfig,
    private val httpClient: HttpClient,
    private val database: PitchXDatabase,
    private val sessionStorage: SessionStorage,
    private val tournamentRepository: TournamentRepository,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatcherProvider
) : SocialFeedRepository {

    private val followingIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val queries get() = database.pitchXDatabaseQueries

    override fun observeFeed(): Flow<List<FeedMatchItem>> =
        queries.selectAllFeedMatches()
            .asFlow()
            .mapToList(dispatchers.io)
            .map { rows ->
                rows.map { r ->
                    val participants = runCatching {
                        scoringJson.decodeFromString<List<LinkedParticipantJsonDto>>(r.participants_json).map { it.toDomain() }
                    }.getOrDefault(emptyList())
                    FeedMatchItem(
                        matchId = r.match_id,
                        title = r.title,
                        format = parsePresetOrNull(r.format) ?: MatchPreset.BOX,
                        resultSummary = r.result_summary,
                        teamAScore = r.team_a_score,
                        teamBScore = r.team_b_score,
                        playedAt = r.played_at,
                        participants = participants
                    )
                }
            }

    override fun observeFollowingIds(): Flow<Set<String>> = followingIdsFlow.asStateFlow()

    override suspend fun refreshFeed(): PitchXResult<List<FeedMatchItem>> = withContext(dispatchers.io) {
        val currentUserId = resolveActorId()
        val localFollows = queries.selectFollowingIds(currentUserId).executeAsList().toSet()
        followingIdsFlow.value = localFollows
        val session = activeSession() ?: return@withContext PitchXResult.Success(readLocalFeedItems())
        return@withContext runCatching {
            val remoteFollows = fetchFollowingIds(session)
            followingIdsFlow.value = remoteFollows
            if (remoteFollows.isEmpty()) {
                queries.clearFeedMatches()
                return@runCatching PitchXResult.Success(emptyList<FeedMatchItem>())
            }
            val items = fetchRemoteFeedItems(session, remoteFollows)
            cacheFeedItems(items)
            PitchXResult.Success(items)
        }.getOrElse {
            PitchXResult.Success(readLocalFeedItems())
        }
    }

    override suspend fun searchUsers(query: String): PitchXResult<List<UserProfile>> = withContext(dispatchers.io) {
        val actorId = resolveActorId()
        followingIdsFlow.value = queries.selectFollowingIds(actorId).executeAsList().toSet()
        val trimmed = query.trim().lowercase()
        val pattern = "%$trimmed%"
        val local = queries.searchProfilesLocal(pattern, pattern, trimmed).executeAsList().map { it.toDomain() }
        val session = activeSession() ?: return@withContext PitchXResult.Success(local.filter { it.userId != actorId })
        val remote = runCatching {
            val encoded = trimmed.encodeURLParameter()
            val filter = if (trimmed.isBlank()) "is_profile_public=eq.true&limit=25"
            else "is_profile_public=eq.true&or=(username.ilike.*$encoded*,display_name.ilike.*$encoded*)&limit=25"
            val resp = httpClient.get("${baseUrl()}/rest/v1/user_profiles?$filter&select=*") {
                applyAuthHeaders(session.accessToken)
            }
            if (!resp.status.isSuccess()) emptyList()
            else resp.body<List<RemoteUserProfileDto>>().map { it.toDomain() }
        }.getOrDefault(emptyList())
        remote.forEach { cacheProfile(it) }
        val combined = (remote + local).distinctBy { it.userId }.filter { it.userId != actorId }
        PitchXResult.Success(combined)
    }

    override suspend fun toggleFollow(targetUserId: String): PitchXResult<Boolean> = withContext(dispatchers.io) {
        val actorId = resolveActorId()
        if (actorId == targetUserId) return@withContext PitchXResult.Failure(PitchXError.Domain("Cannot follow yourself"))
        val existing = queries.selectFollowingIds(actorId).executeAsList().toSet()
        val nowFollowing = targetUserId !in existing
        if (nowFollowing) queries.insertFollow(actorId, targetUserId, timeProvider.nowEpochMs())
        else queries.deleteFollow(actorId, targetUserId)
        followingIdsFlow.value = queries.selectFollowingIds(actorId).executeAsList().toSet()
        activeSession()?.let { session ->
            runCatching {
                if (nowFollowing) {
                    httpClient.post("${baseUrl()}/rest/v1/user_follows") {
                        applyAuthHeaders(session.accessToken)
                        header("Prefer", "resolution=merge-duplicates,return=minimal")
                        contentType(ContentType.Application.Json)
                        setBody(RemoteFollowDto(session.userId, targetUserId))
                    }
                } else {
                    httpClient.delete("${baseUrl()}/rest/v1/user_follows?follower_id=eq.${session.userId}&following_id=eq.$targetUserId") {
                        applyAuthHeaders(session.accessToken)
                    }
                }
            }
        }
        PitchXResult.Success(nowFollowing)
    }

    override suspend fun loadPublicProfile(userId: String): PitchXResult<PublicPlayerProfileBundle> = withContext(dispatchers.io) {
        val session = activeSession()
        val profile = fetchOrLoadProfile(userId, session)
            ?: return@withContext PitchXResult.Failure(PitchXError.Domain("Player profile not found"))
        val actorId = resolveActorId()
        val isFollowing = userId in queries.selectFollowingIds(actorId).executeAsList()
        val importedStats = fetchOrLoadImportedStats(userId, session)
            .let { if (profile.showImportedStats || userId == actorId) it else emptyList() }
        val certificates = fetchOrLoadCertificates(userId, session)
        val completedMatches = (tournamentRepository.getCompletedMatchStates() as? ScoringResult.Success)?.value.orEmpty()
        val linkedPlayerIds = queries.selectAllPlayers().executeAsList().filter { it.linked_user_id == userId }.map { it.id }.toSet()
        val targetId = linkedPlayerIds.firstOrNull() ?: userId
        val verified = CareerStatsAggregator.aggregate(targetId, profile.displayName, completedMatches, null)
        PitchXResult.Success(PublicPlayerProfileBundle(profile, verified, importedStats, certificates, isFollowing))
    }

    private suspend fun fetchFollowingIds(session: StoredSession): Set<String> {
        val resp = httpClient.get("${baseUrl()}/rest/v1/user_follows?follower_id=eq.${session.userId}&select=following_id") {
            applyAuthHeaders(session.accessToken)
        }
        if (!resp.status.isSuccess()) return queries.selectFollowingIds(session.userId).executeAsList().toSet()
        return resp.body<List<RemoteFollowDto>>().map { it.followingId }.toSet()
    }

    private suspend fun fetchRemoteFeedItems(session: StoredSession, following: Set<String>): List<FeedMatchItem> {
        val inList = following.joinToString(",")
        val pResp = httpClient.get("${baseUrl()}/rest/v1/match_participants?user_id=in.($inList)&order=played_at.desc&limit=40") {
            applyAuthHeaders(session.accessToken)
        }
        if (!pResp.status.isSuccess()) return emptyList()
        val parts = pResp.body<List<RemoteParticipantDto>>()
        val matchIds = parts.map { it.matchId }.distinct()
        if (matchIds.isEmpty()) return emptyList()
        val mResp = httpClient.get("${baseUrl()}/rest/v1/matches?id=in.(${matchIds.joinToString(",")})&select=*") {
            applyAuthHeaders(session.accessToken)
        }
        val matchesById = if (mResp.status.isSuccess()) mResp.body<List<RemoteMatchDto>>().associateBy { it.id } else emptyMap()
        val profilesById = fetchProfilesByIds(session, parts.map { it.userId }.distinct())
        return matchIds.mapNotNull { mid ->
            val m = matchesById[mid] ?: return@mapNotNull null
            val mParts = parts.filter { it.matchId == mid }.map { p ->
                LinkedParticipant(
                    playerId = p.playerId,
                    playerName = profilesById[p.userId]?.displayName ?: p.playerId,
                    linkedUserId = p.userId,
                    teamName = p.teamName,
                    runsScored = p.runsScored,
                    ballsFaced = p.ballsFaced,
                    wicketsTaken = p.wicketsTaken,
                    oversBowled = p.oversBowled
                )
            }
            FeedMatchItem(
                matchId = m.id,
                title = m.title,
                format = parsePresetOrNull(m.matchFormat) ?: MatchPreset.BOX,
                resultSummary = m.matchStatus.replace('_', ' '),
                teamAScore = m.teamAJson?.toString()?.take(40) ?: "",
                teamBScore = m.teamBJson?.toString()?.take(40) ?: "",
                playedAt = m.clientCreatedAt ?: timeProvider.nowEpochMs(),
                participants = mParts
            )
        }
    }

    private suspend fun fetchProfilesByIds(session: StoredSession, ids: List<String>): Map<String, UserProfile> {
        if (ids.isEmpty()) return emptyMap()
        val resp = httpClient.get("${baseUrl()}/rest/v1/user_profiles?user_id=in.(${ids.joinToString(",")})&select=*") {
            applyAuthHeaders(session.accessToken)
        }
        if (!resp.status.isSuccess()) return emptyMap()
        return resp.body<List<RemoteUserProfileDto>>().map { it.toDomain() }.onEach { cacheProfile(it) }.associateBy { it.userId }
    }

    private suspend fun fetchOrLoadProfile(userId: String, session: StoredSession?): UserProfile? {
        if (session != null) {
            runCatching {
                val resp = httpClient.get("${baseUrl()}/rest/v1/user_profiles?user_id=eq.$userId&select=*") {
                    applyAuthHeaders(session.accessToken)
                }
                if (resp.status.isSuccess()) {
                    resp.body<List<RemoteUserProfileDto>>().firstOrNull()?.toDomain()?.also { cacheProfile(it) }
                } else null
            }.getOrNull()?.let { return it }
        }
        return queries.selectProfileByUserId(userId).executeAsOneOrNull()?.toDomain()
    }

    private suspend fun fetchOrLoadImportedStats(userId: String, session: StoredSession?): List<CareerStatRecord> {
        if (session != null) {
            runCatching {
                val resp = httpClient.get("${baseUrl()}/rest/v1/career_stat_records?user_id=eq.$userId&select=*") {
                    applyAuthHeaders(session.accessToken)
                }
                if (resp.status.isSuccess()) return resp.body<List<RemoteCareerStatRecordDto>>().map { it.toDomain() }
            }
        }
        return queries.selectCareerStatRecordsForUser(userId).executeAsList().map { it.toDomain() }
    }

    private suspend fun fetchOrLoadCertificates(userId: String, session: StoredSession?): List<PlayerCertificate> {
        if (session != null) {
            runCatching {
                val resp = httpClient.get("${baseUrl()}/rest/v1/player_certificates?user_id=eq.$userId&select=*") {
                    applyAuthHeaders(session.accessToken)
                }
                if (resp.status.isSuccess()) return resp.body<List<RemoteCertificateDto>>().map { it.toDomain() }
            }
        }
        return queries.selectCertificatesForUser(userId).executeAsList().map {
            PlayerCertificate(it.id, it.user_id, it.title, CertificateCategory.entries.firstOrNull { c -> c.name == it.category } ?: CertificateCategory.MILESTONE, it.match_id, it.awarded_at, it.detail)
        }
    }

    private fun readLocalFeedItems(): List<FeedMatchItem> =
        queries.selectAllFeedMatches().executeAsList().map { r ->
            val participants = runCatching {
                scoringJson.decodeFromString<List<LinkedParticipantJsonDto>>(r.participants_json).map { it.toDomain() }
            }.getOrDefault(emptyList())
            FeedMatchItem(r.match_id, r.title, parsePresetOrNull(r.format) ?: MatchPreset.BOX, r.result_summary, r.team_a_score, r.team_b_score, r.played_at, participants)
        }

    private fun cacheFeedItems(items: List<FeedMatchItem>) {
        database.transaction {
            queries.clearFeedMatches()
            for (item in items) {
                queries.upsertFeedMatch(
                    item.matchId,
                    item.title,
                    item.format.name,
                    item.resultSummary,
                    item.teamAScore,
                    item.teamBScore,
                    item.playedAt,
                    scoringJson.encodeToString(item.participants.map { it.toJsonDto() })
                )
            }
        }
    }

    private fun cacheProfile(p: UserProfile) {
        queries.upsertProfile(
            p.userId, p.username, p.displayName, p.bio, p.city, p.battingStyle, p.bowlingStyle,
            if (p.isProfilePublic) 1L else 0L,
            if (p.showImportedStats) 1L else 0L,
            if (p.allowFollowers) 1L else 0L,
            timeProvider.nowEpochMs()
        )
    }

    private suspend fun resolveActorId(): String =
        sessionStorage.loadSession()?.takeIf { !it.isOfflineGuest && it.userId.isNotBlank() }?.userId ?: LOCAL_USER_ID

    private suspend fun activeSession(): StoredSession? {
        if (!config.isConfigured) return null
        return sessionStorage.loadSession()?.takeIf { !it.isOfflineGuest && it.accessToken.isNotBlank() && it.userId.isNotBlank() }
    }

    private fun io.ktor.client.request.HttpRequestBuilder.applyAuthHeaders(accessToken: String) {
        header("apikey", config.anonKey)
        header("Authorization", "Bearer $accessToken")
    }

    private fun baseUrl(): String = config.url.trimEnd('/')

    private companion object {
        const val LOCAL_USER_ID = "local_user"
    }
}

internal fun Local_user_profile.toDomain() = UserProfile(
    userId = user_id,
    username = username,
    displayName = display_name,
    bio = bio,
    city = city,
    battingStyle = batting_style,
    bowlingStyle = bowling_style,
    isProfilePublic = is_profile_public == 1L,
    showImportedStats = show_imported_stats == 1L,
    allowFollowers = allow_followers == 1L
)

internal fun com.pitchx.shared.data.local.Local_career_stat_record.toDomain() = CareerStatRecord(
    id = id,
    userId = user_id,
    source = if (source == CareerStatSource.CRICHEROES_IMPORT.name) CareerStatSource.CRICHEROES_IMPORT else CareerStatSource.MANUAL,
    format = parsePresetOrNull(format),
    matches = matches.toInt(),
    innings = innings.toInt(),
    runsScored = runs_scored.toInt(),
    highScore = high_score.toInt(),
    fifties = fifties.toInt(),
    hundreds = hundreds.toInt(),
    fours = fours.toInt(),
    sixes = sixes.toInt(),
    wicketsTaken = wickets_taken.toInt(),
    bestBowling = best_bowling,
    economyRate = economy_rate,
    catches = catches.toInt(),
    updatedAt = updated_at
)
