package com.pitchx.shared.data.repository

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.ScoringResult
import com.pitchx.shared.domain.model.tournament.TournamentFormat
import com.pitchx.shared.domain.util.IdGenerator
import com.pitchx.shared.domain.util.TimeProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TournamentRepositoryImplTest {

    private var seq = 0
    private val idGen = object : IdGenerator {
        override fun generate(): String = "t_id_${++seq}"
    }
    private val timeProvider = object : TimeProvider {
        override fun nowEpochMs(): Long = 9000L
    }
    private val dispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val io: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val default: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val unconfined: CoroutineDispatcher get() = Dispatchers.Unconfined
    }

    private fun createRepo(): Pair<PitchXDatabase, TournamentRepositoryImpl> {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PitchXDatabase.Schema.create(driver)
        val db = PitchXDatabase(driver)
        val matchRepo = MatchScoringRepositoryImpl(db, dispatchers, timeProvider)
        val eventStore = EventStoreImpl(db, idGen, timeProvider, dispatchers)
        return db to TournamentRepositoryImpl(db, matchRepo, eventStore, idGen, timeProvider, dispatchers)
    }

    @Test
    fun migrationFromV4ToV5CreatesTournamentTablesAndPreservesMatches() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PitchXDatabase.Schema.migrate(driver, oldVersion = 0, newVersion = 4)
        driver.execute(
            null,
            "INSERT INTO match_record(id, title, match_format, overs, created_at, synced) VALUES ('m_v4', 'V4 Match', 'T20', 20, 1000, 0)",
            0
        )

        PitchXDatabase.Schema.migrate(driver, oldVersion = 4, newVersion = PitchXDatabase.Schema.version)
        val db = PitchXDatabase(driver)
        val match = db.pitchXDatabaseQueries.selectMatchById("m_v4").executeAsOneOrNull()
        assertNotNull(match)
        assertNull(match.tournament_id)
    }

    @Test
    fun createLinkAndDeleteTournament() = runTest {
        val (db, repo) = createRepo()
        val res = repo.createTournament(
            name = "Box Bash",
            format = TournamentFormat.ROUND_ROBIN,
            preset = MatchPreset.BOX,
            teams = listOf("Titans", "Royals", "Strikers")
        )
        assertIs<ScoringResult.Success<*>>(res)
        val tournament = (res as ScoringResult.Success).value

        val fixtures = repo.observeFixtures(tournament.id).first()
        assertEquals(3, fixtures.size)

        db.pitchXDatabaseQueries.insertMatch("m1", "Titans vs Royals", "Box", 8L, 1000L, 0L)
        repo.linkFixtureToMatch(fixtures[0].id, tournament.id, "m1")

        val updatedFixtures = repo.observeFixtures(tournament.id).first()
        assertEquals("m1", updatedFixtures[0].matchId)
        assertEquals(tournament.id, db.pitchXDatabaseQueries.selectMatchById("m1").executeAsOne().tournament_id)

        repo.deleteTournament(tournament.id)
        assertEquals(0, repo.observeTournaments().first().size)
    }
}
