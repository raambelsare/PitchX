package com.pitchx.shared.data.sync

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.auth.InMemorySessionStorage
import com.pitchx.shared.data.auth.StoredSession
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.remote.HttpClientEngineProvider
import com.pitchx.shared.data.remote.PitchXHttpClientFactory
import com.pitchx.shared.domain.repository.SyncResult
import com.pitchx.shared.domain.util.TimeProvider
import io.ktor.client.engine.HttpClientEngine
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MatchSyncEngineTest {

    private val configured = SupabaseConfig("https://example.supabase.co", "anon-key-123")
    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val io: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val default: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val unconfined: CoroutineDispatcher get() = Dispatchers.Unconfined
    }
    private val testTime = object : TimeProvider {
        override fun nowEpochMs(): Long = 5000L
    }

    private fun createDb(): PitchXDatabase {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PitchXDatabase.Schema.create(driver)
        return PitchXDatabase(driver)
    }

    private fun buildClient(engine: MockEngine) = PitchXHttpClientFactory.createClient(
        object : HttpClientEngineProvider {
            override fun getEngine(): HttpClientEngine = engine
        }
    )

    @Test
    fun unconfiguredConfigReturnsOfflineOrUnconfigured() = runTest {
        val db = createDb()
        val engine = MockEngine { error("No network when unconfigured") }
        val sync = MatchSyncEngine(SupabaseConfig(), buildClient(engine), db, InMemorySessionStorage(), testTime, testDispatchers)

        assertEquals(SyncResult.OfflineOrUnconfigured, sync.pushPendingChanges())
        assertEquals(SyncResult.OfflineOrUnconfigured, sync.pullMatchEvents("m1"))
    }

    @Test
    fun offlineGuestReturnsOfflineOrUnconfiguredOnPush() = runTest {
        val db = createDb()
        val storage = InMemorySessionStorage().apply {
            saveSession(StoredSession(isOfflineGuest = true))
        }
        val engine = MockEngine { error("No network for offline guest") }
        val sync = MatchSyncEngine(configured, buildClient(engine), db, storage, testTime, testDispatchers)

        assertEquals(SyncResult.OfflineOrUnconfigured, sync.pushPendingChanges())
    }

    @Test
    fun pushPendingChangesUpsertsMatchesAndEventsAndMarksSyncedAt() = runTest {
        val db = createDb()
        val q = db.pitchXDatabaseQueries
        q.insertMatch("m1", "Match 1", "T20", 20L, 1000L, 0L)
        q.insertEvent("e1", "m1", 1L, 1L, 1001L, "MatchStarted", """{"type":"MatchStarted"}""", 0L, null)

        val storage = InMemorySessionStorage().apply {
            saveSession(StoredSession(accessToken = "tok", userId = "owner-1"))
        }
        val requestedPaths = mutableListOf<String>()
        val engine = MockEngine { req ->
            requestedPaths.add(req.url.encodedPath)
            assertEquals("Bearer tok", req.headers["Authorization"])
            respond("", HttpStatusCode.Created)
        }
        val sync = MatchSyncEngine(configured, buildClient(engine), db, storage, testTime, testDispatchers)

        val result = sync.pushPendingChanges()
        assertIs<SyncResult.Success>(result)
        assertEquals(1, result.pushedMatches)
        assertEquals(1, result.pushedEvents)
        assertEquals(listOf("/rest/v1/matches", "/rest/v1/match_events"), requestedPaths)
        assertNotNull(q.selectMatchById("m1").executeAsOne().synced_at)
        assertEquals(0, sync.observeSyncStatus().first().totalPending)

        // Second push is a clean no-op
        val second = sync.pushPendingChanges()
        assertEquals(SyncResult.Success(0, 0, 0), second)
    }

    @Test
    fun pullMatchEventsRestoresPublicMatchAndEventsIdempotently() = runTest {
        val db = createDb()
        val engine = MockEngine { req ->
            when (req.url.encodedPath) {
                "/rest/v1/matches" -> respond(
                    content = """[{"id":"m-pub","title":"Finals","match_format":"T20","overs":20,"owner_id":"u1","is_public":true,"match_status":"IN_PROGRESS","client_created_at":1234}]""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
                "/rest/v1/match_events" -> respond(
                    content = """[{"id":"ev-1","match_id":"m-pub","owner_id":"u1","innings_number":1,"sequence_number":1,"timestamp_epoch_ms":2000,"event_type":"MatchStarted","event_payload_json":{"type":"MatchStarted"}}]""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
                else -> respond("[]", HttpStatusCode.NotFound)
            }
        }
        val sync = MatchSyncEngine(configured, buildClient(engine), db, InMemorySessionStorage(), testTime, testDispatchers)

        val first = sync.pullMatchEvents("m-pub")
        assertEquals(SyncResult.Success(pulledEvents = 1), first)
        val second = sync.pullMatchEvents("m-pub")
        assertEquals(SyncResult.Success(pulledEvents = 1), second)

        val matchRow = db.pitchXDatabaseQueries.selectMatchById("m-pub").executeAsOneOrNull()
        assertNotNull(matchRow)
        assertEquals(1L, matchRow.is_public)
        val events = db.pitchXDatabaseQueries.selectAllEventsForInnings("m-pub", 1L).executeAsList()
        assertEquals(1, events.size)
    }

    @Test
    fun setMatchPublicMarksMatchUnsyncedAndUpdatesVisibility() = runTest {
        val db = createDb()
        val q = db.pitchXDatabaseQueries
        q.insertMatch("m2", "Match 2", "BOX", 8L, 1000L, 1L)
        q.markMatchSyncedAt(4000L, "m2")

        val sync = MatchSyncEngine(configured, buildClient(MockEngine { respond("") }), db, InMemorySessionStorage(), testTime, testDispatchers)
        assertFalse(sync.isMatchPublic("m2"))

        sync.setMatchPublic("m2", true)
        assertTrue(sync.isMatchPublic("m2"))
        assertNull(q.selectMatchById("m2").executeAsOne().synced_at)
    }

    @Test
    fun migrationFromV3ToV4AddsSyncAndPublicColumnsAndPreservesMatches() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PitchXDatabase.Schema.migrate(driver, oldVersion = 0, newVersion = 3)
        driver.execute(
            null,
            "INSERT INTO match_record(id, title, match_format, overs, created_at, synced) VALUES ('m_v3', 'V3 Match', 'T20', 20, 1000, 0)",
            0
        )

        PitchXDatabase.Schema.migrate(driver, oldVersion = 3, newVersion = PitchXDatabase.Schema.version)
        val db = PitchXDatabase(driver)
        val match = db.pitchXDatabaseQueries.selectMatchById("m_v3").executeAsOneOrNull()
        assertNotNull(match)
        assertNull(match.synced_at)
        assertEquals(0L, match.is_public)
    }
}
