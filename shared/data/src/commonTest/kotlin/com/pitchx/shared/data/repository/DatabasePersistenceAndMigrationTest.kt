package com.pitchx.shared.data.repository

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.domain.engine.ScoringEngine
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.util.IdGenerator
import com.pitchx.shared.domain.util.TimeProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class DatabasePersistenceAndMigrationTest {

    private var idCounter = 0
    private var timeCounter = 2000L

    private val testIdGenerator = object : IdGenerator {
        override fun generate(): String = "id_${++idCounter}"
    }

    private val testTimeProvider = object : TimeProvider {
        override fun nowEpochMs(): Long {
            timeCounter += 10L
            return timeCounter
        }
    }

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val io: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val default: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val unconfined: CoroutineDispatcher get() = Dispatchers.Unconfined
    }

    private val testRules = MatchRules.STANDARD_LEATHER_BALL
    private val testTeamA = TeamRoster(
        teamId = "team_a",
        teamName = "Team Alpha",
        squad = (1..11).map { "player_a_$it" },
        battingOrder = (1..11).map { "player_a_$it" }
    )
    private val testTeamB = TeamRoster(
        teamId = "team_b",
        teamName = "Team Beta",
        squad = (1..11).map { "player_b_$it" },
        battingOrder = (1..11).map { "player_b_$it" }
    )

    @Test
    fun migrationFromV1ToV2PreservesDataAndEnablesV2Tables() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)

        // 1. Build v1 database from 0.sqm (manually execute schema 0 / migrate oldVersion 0 to 1)
        PitchXDatabase.Schema.migrate(driver, oldVersion = 0, newVersion = 1)

        // 2. Insert match row into v1 match_record table
        driver.execute(
            null,
            """
            INSERT INTO match_record(id, title, match_format, overs, created_at, synced)
            VALUES ('match_v1', 'T20 Championship Final', 'T20', 20, 1600000000000, 0)
            """.trimIndent(),
            0
        )

        // Verify v1 row exists using raw query
        val count = driver.executeQuery(
            null,
            "SELECT count(*) FROM match_record WHERE id = 'match_v1'",
            { cursor ->
                app.cash.sqldelight.db.QueryResult.Value(if (cursor.next().value) cursor.getLong(0) else 0L)
            },
            0
        ).value
        assertEquals(1L, count)

        // 3. Migrate from v1 to latest schema version (1.sqm -> 2.sqm -> 3.sqm)
        PitchXDatabase.Schema.migrate(driver, oldVersion = 1, newVersion = PitchXDatabase.Schema.version)

        // 4. Verify v2 columns on match_record and read back original row
        val database = PitchXDatabase(driver)
        val matchQueries = database.pitchXDatabaseQueries
        val matchRecord = matchQueries.selectMatchById("match_v1").executeAsOneOrNull()
        assertNotNull(matchRecord)
        assertEquals("match_v1", matchRecord?.id)
        assertEquals("T20 Championship Final", matchRecord?.title)
        assertEquals(20L, matchRecord?.overs)
        // Check default v2 columns
        assertEquals("{}", matchRecord?.rules_json)
        assertEquals("NOT_STARTED", matchRecord?.match_status)

        // Verify innings_record and match_event_record tables exist by inserting/reading v2 data
        matchQueries.insertOrReplaceInnings(
            id = "inn_1",
            match_id = "match_v1",
            innings_number = 1L,
            batting_team_id = "team_a",
            bowling_team_id = "team_b",
            target_runs = null,
            current_runs = 45L,
            wickets_fallen = 2L,
            overs_bowled_legal = 30L,
            is_complete = 0L,
            completion_reason = null
        )

        val loadedInnings = matchQueries.selectInningsByNumber("match_v1", 1L).executeAsOneOrNull()
        assertNotNull(loadedInnings)
        assertEquals(45L, loadedInnings?.current_runs)
        assertEquals(2L, loadedInnings?.wickets_fallen)
    }

    @Test
    fun killAndReopenDriverReconstructsSameHalfScoredInnings() = runTest {
        val tempDbFile = File.createTempFile("pitchx_test_kill_reopen", ".db")
        tempDbFile.deleteOnExit()

        val jdbcUrl = "jdbc:sqlite:${tempDbFile.absolutePath}"

        // Phase A: Open driver 1, initialize schema and score half an innings
        val driver1 = JdbcSqliteDriver(jdbcUrl)
        PitchXDatabase.Schema.create(driver1)
        val database1 = PitchXDatabase(driver1)
        val eventStore1 = EventStoreImpl(database1, testIdGenerator, testTimeProvider, testDispatchers)
        val matchRepo1 = MatchScoringRepositoryImpl(database1, testDispatchers)

        val match = MatchState(
            matchId = "match_kill_reopen",
            rules = testRules,
            teamA = testTeamA,
            teamB = testTeamB,
            tossResult = TossResult(wonByTeamId = "team_a", electedToBat = true)
        )
        matchRepo1.saveMatchState(match)

        // Start Innings 1
        eventStore1.appendEvent(
            "match_kill_reopen", 1,
            MatchEventDraft.InningsStarted(1, "team_a", "team_b", "player_a_1", "player_a_2")
        )
        // Select Bowler
        eventStore1.appendEvent(
            "match_kill_reopen", 1,
            MatchEventDraft.BowlerSelected("player_b_1")
        )
        // Delivery 1: 4 runs
        eventStore1.appendEvent(
            "match_kill_reopen", 1,
            MatchEventDraft.Delivery(DeliveryOutcome.Runs(4), 4)
        )
        // Delivery 2: 1 run
        eventStore1.appendEvent(
            "match_kill_reopen", 1,
            MatchEventDraft.Delivery(DeliveryOutcome.Runs(1), 1)
        )
        // Delivery 3: wicket (bowled)
        eventStore1.appendEvent(
            "match_kill_reopen", 1,
            MatchEventDraft.Delivery(
                DeliveryOutcome.Wicket(WicketType.BOWLED),
                0,
                DismissalDetails("player_a_2", WicketType.BOWLED, null, PitchEnd.STRIKER_END)
            )
        )
        // New Batter enters
        eventStore1.appendEvent(
            "match_kill_reopen", 1,
            MatchEventDraft.NewBatter("player_a_3")
        )

        // Close driver 1 ("Kill app process")
        driver1.close()

        // Phase B: Open driver 2 on the exact same sqlite database file ("Reopen app")
        val driver2 = JdbcSqliteDriver(jdbcUrl)
        val database2 = PitchXDatabase(driver2)
        val eventStore2 = EventStoreImpl(database2, testIdGenerator, testTimeProvider, testDispatchers)
        val matchRepo2 = MatchScoringRepositoryImpl(database2, testDispatchers)

        val loadedMatch = (matchRepo2.getMatchState("match_kill_reopen") as ScoringResult.Success).value
        assertEquals("match_kill_reopen", loadedMatch.matchId)

        val activeEvents = (eventStore2.getActiveEvents("match_kill_reopen", 1) as ScoringResult.Success).value
        assertEquals(6, activeEvents.size)

        val replayedState = (ScoringEngine.deriveInningsState(activeEvents, loadedMatch.rules, loadedMatch.teamA) as ScoringResult.Success).value
        assertEquals(5, replayedState.currentRuns)
        assertEquals(1, replayedState.wicketsFallen)
        assertEquals(3, replayedState.overState.legalBallCount)
        assertEquals("player_a_3", replayedState.currentStrikerId)
        assertEquals("player_a_1", replayedState.currentNonStrikerId)
        assertFalse(replayedState.isInningsComplete)

        driver2.close()
    }

    @Test
    fun eventOrderingAfterUndoMaintainsStrictSequence() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PitchXDatabase.Schema.create(driver)
        val database = PitchXDatabase(driver)
        val eventStore = EventStoreImpl(database, testIdGenerator, testTimeProvider, testDispatchers)

        // Start Innings
        eventStore.appendEvent("m1", 1, MatchEventDraft.InningsStarted(1, "tA", "tB", "p1", "p2"))
        eventStore.appendEvent("m1", 1, MatchEventDraft.BowlerSelected("b1"))
        val ball1 = eventStore.appendEvent("m1", 1, MatchEventDraft.Delivery(DeliveryOutcome.Runs(1), 1))
        val ball2 = eventStore.appendEvent("m1", 1, MatchEventDraft.Delivery(DeliveryOutcome.Runs(2), 2))

        // All events so far: sequence 1, 2, 3, 4
        val allBeforeUndo = (eventStore.getAllEvents("m1", 1) as ScoringResult.Success).value
        assertEquals(listOf(1L, 2L, 3L, 4L), allBeforeUndo.map { it.sequenceNumber })

        // Undo ball 2 (sequence 4)
        val ball2Id = (ball2 as ScoringResult.Success).value.id
        eventStore.voidEvents("m1", 1, listOf(ball2Id))

        // All events now: sequence 1, 2, 3, 4 (delivery), 5 (EventVoided tombstone)
        val allAfterUndo = (eventStore.getAllEvents("m1", 1) as ScoringResult.Success).value
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), allAfterUndo.map { it.sequenceNumber })
        assertTrue(allAfterUndo.last() is MatchEvent.EventVoided)
        assertEquals(ball2Id, (allAfterUndo.last() as MatchEvent.EventVoided).targetEventId)

        // Active events strictly contain 1, 2, 3 in order
        val activeAfterUndo = (eventStore.getActiveEvents("m1", 1) as ScoringResult.Success).value
        assertEquals(listOf(1L, 2L, 3L), activeAfterUndo.map { it.sequenceNumber })

        // Now append a new delivery (should receive sequence 6)
        val newBall = eventStore.appendEvent("m1", 1, MatchEventDraft.Delivery(DeliveryOutcome.Runs(4), 4))
        assertEquals(6L, (newBall as ScoringResult.Success).value.sequenceNumber)

        val activeFinal = (eventStore.getActiveEvents("m1", 1) as ScoringResult.Success).value
        assertEquals(listOf(1L, 2L, 3L, 6L), activeFinal.map { it.sequenceNumber })
    }
}
