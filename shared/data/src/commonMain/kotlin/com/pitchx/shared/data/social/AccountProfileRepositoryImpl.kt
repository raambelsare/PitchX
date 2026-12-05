package com.pitchx.shared.data.social

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.core.result.PitchXError
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.data.auth.SessionStorage
import com.pitchx.shared.data.auth.StoredSession
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.domain.engine.CricHeroesImportParser
import com.pitchx.shared.domain.model.scoring.ScoringResult
import com.pitchx.shared.domain.model.social.*
import com.pitchx.shared.domain.repository.AccountProfileRepository
import com.pitchx.shared.domain.repository.SettingsRepository
import com.pitchx.shared.domain.repository.TournamentRepository
import com.pitchx.shared.domain.util.TimeProvider
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class AccountProfileRepositoryImpl(
    private val config: SupabaseConfig,
    private val httpClient: HttpClient,
    private val database: PitchXDatabase,
    private val sessionStorage: SessionStorage,
    private val tournamentRepository: TournamentRepository,
    private val settingsRepository: SettingsRepository,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatcherProvider
) : AccountProfileRepository {

    private val queries get() = database.pitchXDatabaseQueries
    private val myProfile = MutableStateFlow(defaultProfile("local_user"))

    override fun observeMyProfile(): Flow<UserProfile> = myProfile.asStateFlow()

    override fun observeCareerStatRecords(): Flow<List<CareerStatRecord>> =
        queries.selectCareerStatRecordsForUser("local_user")
            .asFlow()
            .mapToList(dispatchers.io)
            .map { list ->
                val activeId = myProfile.value.userId
                val activeList = if (activeId != "local_user") queries.selectCareerStatRecordsForUser(activeId).executeAsList() else emptyList()
                (activeList + list).distinctBy { it.source to it.format }.map { it.toDomain() }
            }

    override fun observeCertificates(): Flow<List<PlayerCertificate>> =
        queries.selectCertificatesForUser("local_user")
            .asFlow()
            .mapToList(dispatchers.io)
            .map { list ->
                val activeId = myProfile.value.userId
                val activeList = if (activeId != "local_user") queries.selectCertificatesForUser(activeId).executeAsList() else emptyList()
                (activeList + list).distinctBy { it.id }.map {
                    PlayerCertificate(
                        it.id,
                        it.user_id,
                        it.title,
                        CertificateCategory.entries.firstOrNull { c -> c.name == it.category } ?: CertificateCategory.MILESTONE,
                        it.match_id,
                        it.awarded_at,
                        it.detail
                    )
                }
            }

    override suspend fun loadInitialData() {
        withContext(dispatchers.io) {
            val session = sessionStorage.loadSession()?.takeIf { !it.isOfflineGuest && it.userId.isNotBlank() }
            val userId = session?.userId ?: "local_user"
            val stored = queries.selectProfileByUserId(userId).executeAsOneOrNull()
                ?: queries.selectProfileByUserId("local_user").executeAsOneOrNull()?.copy(user_id = userId)
            val resolved = stored?.toDomain() ?: defaultProfile(
                userId = userId,
                displayName = session?.displayName?.takeIf { it.isNotBlank() } ?: "PitchX Cricketer",
                username = (session?.email?.substringBefore('@') ?: "pitchx_player").lowercase().replace(Regex("[^a-z0-9_]"), "_")
            )
            myProfile.value = resolved
            queries.upsertProfile(
                resolved.userId, resolved.username, resolved.displayName, resolved.bio, resolved.city,
                resolved.battingStyle, resolved.bowlingStyle,
                if (resolved.isProfilePublic) 1L else 0L,
                if (resolved.showImportedStats) 1L else 0L,
                if (resolved.allowFollowers) 1L else 0L,
                timeProvider.nowEpochMs()
            )
            val completed = (tournamentRepository.getCompletedMatchStates() as? ScoringResult.Success)?.value.orEmpty()
            val verifiedCerts = CricHeroesImportParser.deriveVerifiedCertificates(completed, userId, timeProvider.nowEpochMs())
            verifiedCerts.forEach { addCertificate(it) }
        }
    }

    override suspend fun saveProfile(profile: UserProfile): PitchXResult<UserProfile> = withContext(dispatchers.io) {
        val cleanUsername = profile.username.trim().ifBlank { "pitchx_player" }
        val cleanName = profile.displayName.trim().ifBlank { "PitchX Cricketer" }
        val actorId = activeUserId()
        val updated = profile.copy(userId = actorId, username = cleanUsername, displayName = cleanName)
        queries.upsertProfile(
            updated.userId, updated.username, updated.displayName, updated.bio.trim(), updated.city.trim(),
            updated.battingStyle.trim(), updated.bowlingStyle.trim(),
            if (updated.isProfilePublic) 1L else 0L,
            if (updated.showImportedStats) 1L else 0L,
            if (updated.allowFollowers) 1L else 0L,
            timeProvider.nowEpochMs()
        )
        myProfile.value = updated
        pushProfileQuietly(updated)
        PitchXResult.Success(updated)
    }

    override suspend fun upsertCareerStatRecord(record: CareerStatRecord): PitchXResult<Unit> = withContext(dispatchers.io) {
        val actorId = activeUserId()
        val fmtName = record.format?.name ?: "ALL"
        val rec = record.copy(
            id = "${record.source.name.lowercase()}_$fmtName",
            userId = actorId,
            updatedAt = timeProvider.nowEpochMs()
        )
        queries.upsertCareerStatRecord(
            rec.id, rec.userId, rec.source.name, fmtName,
            rec.matches.toLong(), rec.innings.toLong(), rec.runsScored.toLong(), rec.highScore.toLong(),
            rec.fifties.toLong(), rec.hundreds.toLong(), rec.fours.toLong(), rec.sixes.toLong(),
            rec.wicketsTaken.toLong(), rec.bestBowling, rec.economyRate, rec.catches.toLong(),
            null, rec.updatedAt
        )
        val certs = CricHeroesImportParser.deriveCertificates(listOf(rec), actorId, timeProvider.nowEpochMs())
        certs.forEach { addCertificate(it) }
        pushCareerStatQuietly(rec)
        PitchXResult.Success(Unit)
    }

    override suspend fun importCricHeroesData(
        rawInput: String?,
        manualFallback: CareerStatRecord?
    ): PitchXResult<CricHeroesImportPreview> {
        val actorId = activeUserId()
        return CricHeroesImportParser.parse(rawInput, manualFallback, actorId, timeProvider.nowEpochMs()).fold(
            onSuccess = { PitchXResult.Success(it) },
            onFailure = { PitchXResult.Failure(PitchXError.Domain(it.message ?: "Failed to parse CricHeroes data")) }
        )
    }

    override suspend fun confirmCricHeroesImport(preview: CricHeroesImportPreview): PitchXResult<Unit> = withContext(dispatchers.io) {
        val actorId = activeUserId()
        for (r in preview.records) {
            val fmtName = r.format?.name ?: "ALL"
            val rec = r.copy(id = "ch_${fmtName}", userId = actorId, source = CareerStatSource.CRICHEROES_IMPORT, updatedAt = timeProvider.nowEpochMs())
            queries.upsertCareerStatRecord(
                rec.id, rec.userId, rec.source.name, fmtName,
                rec.matches.toLong(), rec.innings.toLong(), rec.runsScored.toLong(), rec.highScore.toLong(),
                rec.fifties.toLong(), rec.hundreds.toLong(), rec.fours.toLong(), rec.sixes.toLong(),
                rec.wicketsTaken.toLong(), rec.bestBowling, rec.economyRate, rec.catches.toLong(),
                preview.rawPayloadJson, rec.updatedAt
            )
            pushCareerStatQuietly(rec)
        }
        preview.certificates.forEach { addCertificate(it.copy(userId = actorId)) }
        PitchXResult.Success(Unit)
    }

    override suspend fun addCertificate(certificate: PlayerCertificate): PitchXResult<Unit> = withContext(dispatchers.io) {
        val actorId = activeUserId()
        val cert = certificate.copy(userId = actorId)
        queries.upsertCertificate(cert.id, cert.userId, cert.title, cert.category.name, cert.matchId, cert.awardedAt, cert.detail)
        activeSession()?.let { session ->
            runCatching {
                httpClient.post("${config.url.trimEnd('/')}/rest/v1/player_certificates?on_conflict=id") {
                    header("apikey", config.anonKey)
                    header("Authorization", "Bearer ${session.accessToken}")
                    header("Prefer", "resolution=merge-duplicates,return=minimal")
                    contentType(ContentType.Application.Json)
                    val remoteCertId = if (cert.id.startsWith(session.userId)) cert.id else "${session.userId}_${cert.id}"
                    setBody(RemoteCertificateDto(remoteCertId, session.userId, cert.title, cert.category.name, cert.matchId))
                }
            }
        }
        PitchXResult.Success(Unit)
    }

    override suspend fun exportUserDataJson(): PitchXResult<String> = withContext(dispatchers.io) {
        val p = myProfile.value
        val prefs = settingsRepository.getPreferences()
        val stats = queries.selectCareerStatRecordsForUser(p.userId).executeAsList()
        val certs = queries.selectCertificatesForUser(p.userId).executeAsList()
        val jsonOut = buildString {
            appendLine("{")
            appendLine("""  "profile": {"userId": "${p.userId}", "username": "${p.username}", "displayName": "${p.displayName}", "city": "${p.city}", "battingStyle": "${p.battingStyle}", "bowlingStyle": "${p.bowlingStyle}"},""")
            appendLine("""  "preferences": {"themeMode": "${prefs.themeMode.name}", "hapticScoring": ${prefs.hapticScoring}, "wifiOnlySync": ${prefs.autoSyncWifiOnly}},""")
            appendLine("""  "careerStatRecordsCount": ${stats.size},""")
            appendLine("""  "certificatesCount": ${certs.size}""")
            appendLine("}")
        }
        PitchXResult.Success(jsonOut)
    }

    private suspend fun pushProfileQuietly(p: UserProfile) {
        val session = activeSession() ?: return
        runCatching {
            httpClient.post("${config.url.trimEnd('/')}/rest/v1/user_profiles?on_conflict=user_id") {
                header("apikey", config.anonKey)
                header("Authorization", "Bearer ${session.accessToken}")
                header("Prefer", "resolution=merge-duplicates,return=minimal")
                contentType(ContentType.Application.Json)
                setBody(RemoteUserProfileDto(session.userId, p.username, p.displayName, p.bio, p.city, p.battingStyle, p.bowlingStyle, p.isProfilePublic, p.showImportedStats))
            }
        }
    }

    private suspend fun pushCareerStatQuietly(r: CareerStatRecord) {
        val session = activeSession() ?: return
        runCatching {
            httpClient.post("${config.url.trimEnd('/')}/rest/v1/career_stat_records?on_conflict=user_id,source,format") {
                header("apikey", config.anonKey)
                header("Authorization", "Bearer ${session.accessToken}")
                header("Prefer", "resolution=merge-duplicates,return=minimal")
                contentType(ContentType.Application.Json)
                setBody(
                    RemoteCareerStatRecordDto(
                        r.id, session.userId, r.source.name, r.format?.name ?: "ALL",
                        r.matches, r.innings, r.runsScored, r.highScore, r.fifties, r.hundreds,
                        r.fours, r.sixes, r.wicketsTaken, r.bestBowling, r.economyRate, r.catches
                    )
                )
            }
        }
    }

    private suspend fun activeUserId(): String =
        sessionStorage.loadSession()?.takeIf { !it.isOfflineGuest && it.userId.isNotBlank() }?.userId ?: "local_user"

    private suspend fun activeSession(): StoredSession? {
        if (!config.isConfigured) return null
        return sessionStorage.loadSession()?.takeIf { !it.isOfflineGuest && it.accessToken.isNotBlank() && it.userId.isNotBlank() }
    }

    private fun defaultProfile(
        userId: String,
        displayName: String = "PitchX Cricketer",
        username: String = "pitchx_player"
    ) = UserProfile(
        userId = userId,
        username = username,
        displayName = displayName
    )
}
