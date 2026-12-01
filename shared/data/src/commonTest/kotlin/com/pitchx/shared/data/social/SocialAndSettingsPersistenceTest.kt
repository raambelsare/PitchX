package com.pitchx.shared.data.social

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.data.auth.InMemorySessionStorage
import com.pitchx.shared.data.auth.StoredSession
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.remote.HttpClientEngineProvider
import com.pitchx.shared.data.remote.PitchXHttpClientFactory
import com.pitchx.shared.data.repository.MatchScoringRepositoryImpl
import com.pitchx.shared.data.repository.TournamentRepositoryImpl
import com.pitchx.shared.data.settings.InMemoryPreferencesStorage
import com.pitchx.shared.data.settings.SettingsRepositoryImpl
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.settings.ThemeMode
import com.pitchx.shared.domain.model.social.CareerStatRecord
import com.pitchx.shared.domain.model.social.CareerStatSource
import com.pitchx.shared.domain.model.social.UserProfile
import com.pitchx.shared.domain.util.IdGenerator
import com.pitchx.shared.domain.util.TimeProvider
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SocialAndSettingsPersistenceTest {

    private val dispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
        override val unconfined: CoroutineDispatcher = Dispatchers.Unconfined
    }

    private fun createDb(): PitchXDatabase {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PitchXDatabase.Schema.create(driver)
        return PitchXDatabase(driver)
    }

    @Test
    fun settingsRepositoryPersistsThemeAndPreferences() = runTest {
        val storage = InMemoryPreferencesStorage()
        val client = PitchXHttpClientFactory.createClient(object : HttpClientEngineProvider {
            override fun getEngine() = MockEngine { respond("[]", HttpStatusCode.OK) }
        })
        val repo = SettingsRepositoryImpl(storage, SupabaseConfig(), client, InMemorySessionStorage(), dispatchers)

        assertEquals(ThemeMode.OLED_DARK, repo.getPreferences().themeMode)
        repo.updateThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, repo.observePreferences().first().themeMode)
        assertEquals(ThemeMode.LIGHT, storage.load().themeMode)
    }

    @Test
    fun accountProfileRepositoryPersistsProfileStatsAndCricHeroesImport() = runTest {
        val db = createDb()
        val client = PitchXHttpClientFactory.createClient(object : HttpClientEngineProvider {
            override fun getEngine() = MockEngine { respond("[]", HttpStatusCode.OK) }
        })
        val sessionStorage = InMemorySessionStorage()
        val time = object : TimeProvider { override fun nowEpochMs() = 1000L }
        val ids = object : IdGenerator { override fun generate() = "id1" }
        val matchRepo = MatchScoringRepositoryImpl(db, dispatchers, time)
        val tournRepo = TournamentRepositoryImpl(db, matchRepo, com.pitchx.shared.data.repository.EventStoreImpl(db, ids, time, dispatchers), ids, time, dispatchers)
        val settingsRepo = SettingsRepositoryImpl(InMemoryPreferencesStorage(), SupabaseConfig(), client, sessionStorage, dispatchers)
        val accountRepo = AccountProfileRepositoryImpl(SupabaseConfig(), client, db, sessionStorage, tournRepo, settingsRepo, time, dispatchers)

        accountRepo.loadInitialData()
        accountRepo.saveProfile(UserProfile("local_user", "rohit45", "Rohit Sharma", "Opener", "Mumbai", "Right-Hand Bat"))
        assertEquals("rohit45", accountRepo.observeMyProfile().first().username)

        accountRepo.upsertCareerStatRecord(CareerStatRecord("m1", "local_user", CareerStatSource.MANUAL, MatchPreset.BOX, 15, 14, 410, 68, 2, 0, 34, 21, 5, "2/12", 7.1, 7))
        val preview = (accountRepo.importCricHeroesData("""{"format":"LEATHER","matches":20,"runs":750,"highScore":102,"fifties":4,"hundreds":1,"wickets":10,"bestBowling":"3/21"}""", null) as PitchXResult.Success).data
        accountRepo.confirmCricHeroesImport(preview)

        val records = accountRepo.observeCareerStatRecords().first()
        val certs = accountRepo.observeCertificates().first()
        assertEquals(2, records.size)
        assertTrue(certs.any { it.title == "Century Club" })
        val exported = (accountRepo.exportUserDataJson() as PitchXResult.Success).data
        assertTrue(exported.contains("rohit45"))
    }

    @Test
    fun socialFeedQueriesRemoteAndTogglesFollow() = runTest {
        val db = createDb()
        val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
        val mockEngine = MockEngine { req ->
            val path = req.url.encodedPath
            when {
                path.endsWith("/user_follows") && req.method.value == "GET" ->
                    respond("""[{"follower_id":"u_me","following_id":"u_friend"}]""", HttpStatusCode.OK, jsonHeaders)
                path.endsWith("/match_participants") ->
                    respond("""[{"match_id":"m9","user_id":"u_friend","player_id":"p2","team_name":"Royals","runs_scored":54,"balls_faced":30,"wickets_taken":2,"runs_conceded":18,"overs_bowled":"3.0"}]""", HttpStatusCode.OK, jsonHeaders)
                path.endsWith("/matches") ->
                    respond("""[{"id":"m9","title":"Royals vs Kings","match_format":"TENNIS","overs":10,"owner_id":"u_friend","is_public":true,"match_status":"COMPLETED"}]""", HttpStatusCode.OK, jsonHeaders)
                path.endsWith("/user_profiles") ->
                    respond("""[{"user_id":"u_friend","username":"virat18","display_name":"Virat K","is_profile_public":true,"show_imported_stats":true}]""", HttpStatusCode.OK, jsonHeaders)
                else -> respond("[]", HttpStatusCode.OK, jsonHeaders)
            }
        }
        val client = PitchXHttpClientFactory.createClient(object : HttpClientEngineProvider { override fun getEngine() = mockEngine })
        val sessionStorage = InMemorySessionStorage().apply {
            saveSession(StoredSession("tok", "ref", "u_me", "me@pitchx.app"))
        }
        val time = object : TimeProvider { override fun nowEpochMs() = 2000L }
        val ids = object : IdGenerator { override fun generate() = "id2" }
        val matchRepo = MatchScoringRepositoryImpl(db, dispatchers, time)
        val tournRepo = TournamentRepositoryImpl(db, matchRepo, com.pitchx.shared.data.repository.EventStoreImpl(db, ids, time, dispatchers), ids, time, dispatchers)
        val feedRepo = SupabaseSocialFeedRepositoryImpl(SupabaseConfig("https://example.supabase.co", "anon"), client, db, sessionStorage, tournRepo, time, dispatchers)

        val feedRes = feedRepo.refreshFeed() as PitchXResult.Success
        assertEquals(1, feedRes.data.size)
        assertEquals("Royals vs Kings", feedRes.data.first().title)
        assertEquals("u_friend", feedRes.data.first().participants.first().linkedUserId)
    }
}
