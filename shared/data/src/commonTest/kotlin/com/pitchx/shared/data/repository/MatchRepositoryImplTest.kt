package com.pitchx.shared.data.repository

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.domain.model.Match
import com.pitchx.shared.domain.model.MatchFormat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MatchRepositoryImplTest {

    private lateinit var database: PitchXDatabase
    private lateinit var repository: MatchRepositoryImpl

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val io: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val default: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val unconfined: CoroutineDispatcher get() = Dispatchers.Unconfined
    }

    @BeforeTest
    fun setUp() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PitchXDatabase.Schema.create(driver)
        database = PitchXDatabase(driver)
        repository = MatchRepositoryImpl(database, testDispatchers)
    }

    @Test
    fun `saveMatch inserts match and getMatchById retrieves it`() = runTest {
        val match = Match(
            id = "m1",
            title = "Finals: Team A vs Team B",
            format = MatchFormat.LEATHER_BALL,
            overs = 20,
            createdAt = 1700000000L,
            isSynced = false
        )

        val saveResult = repository.saveMatch(match)
        assertTrue(saveResult.isSuccess)

        val retrieved = repository.getMatchById("m1")
        assertNotNull(retrieved)
        assertEquals("m1", retrieved.id)
        assertEquals("Finals: Team A vs Team B", retrieved.title)
        assertEquals(MatchFormat.LEATHER_BALL, retrieved.format)
        assertEquals(20, retrieved.overs)
        assertEquals(false, retrieved.isSynced)
    }

    @Test
    fun `deleteMatch removes the match from store`() = runTest {
        val match = Match(
            id = "m2",
            title = "Semi: Team C vs Team D",
            format = MatchFormat.BOX_CRICKET,
            overs = 50,
            createdAt = 1700000010L
        )
        repository.saveMatch(match)
        assertNotNull(repository.getMatchById("m2"))

        val deleteResult = repository.deleteMatch("m2")
        assertTrue(deleteResult.isSuccess)
        assertNull(repository.getMatchById("m2"))
    }

    @Test
    fun `markMatchSynced sets synced flag to true`() = runTest {
        val match = Match(
            id = "m3",
            title = "Gully Cricket Match",
            format = MatchFormat.TENNIS_BALL,
            overs = 8,
            createdAt = 1700000020L,
            isSynced = false
        )
        repository.saveMatch(match)

        val syncResult = repository.markMatchSynced("m3")
        assertTrue(syncResult.isSuccess)

        val retrieved = repository.getMatchById("m3")
        assertNotNull(retrieved)
        assertTrue(retrieved.isSynced)
    }

    @Test
    fun `observeAllMatches emits updated list on change`() = runTest {
        val match1 = Match("m4", "Match 4", MatchFormat.LEATHER_BALL, 20, 100L)
        val match2 = Match("m5", "Match 5", MatchFormat.CUSTOM, 10, 200L)

        repository.saveMatch(match1)
        repository.saveMatch(match2)

        val matches = repository.observeAllMatches().first()
        assertEquals(2, matches.size)
        // Ordered by created_at DESC
        assertEquals("m5", matches[0].id)
        assertEquals("m4", matches[1].id)
    }
}
