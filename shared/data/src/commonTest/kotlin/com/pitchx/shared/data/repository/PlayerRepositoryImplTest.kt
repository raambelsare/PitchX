package com.pitchx.shared.data.repository

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.local.serialization.TeamRosterDto
import com.pitchx.shared.data.local.serialization.scoringJson
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.util.IdGenerator
import com.pitchx.shared.domain.util.TimeProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class PlayerRepositoryImplTest {

    private lateinit var database: PitchXDatabase
    private lateinit var playerRepository: PlayerRepositoryImpl
    private lateinit var matchRepository: MatchScoringRepositoryImpl
    private lateinit var eventStore: EventStoreImpl

    private var idCounter = 0
    private var timeCounter = 5000L

    private val testIdGenerator = object : IdGenerator {
        override fun generate(): String = "uuid_${++idCounter}"
    }

    private val testTimeProvider = object : TimeProvider {
        override fun nowEpochMs(): Long = ++timeCounter
    }

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val io: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val default: CoroutineDispatcher get() = Dispatchers.Unconfined
        override val unconfined: CoroutineDispatcher get() = Dispatchers.Unconfined
    }

    @Before
    fun setUp() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PitchXDatabase.Schema.create(driver)
        database = PitchXDatabase(driver)
        playerRepository = PlayerRepositoryImpl(database, testIdGenerator, testTimeProvider, testDispatchers)
        matchRepository = MatchScoringRepositoryImpl(database, testDispatchers, testTimeProvider)
        eventStore = EventStoreImpl(database, testIdGenerator, testTimeProvider, testDispatchers)
    }

    @Test
    fun resolveOrCreatePlayers_deduplicatesCaseInsensitivelyAndReusesIds() = runTest {
        val firstBatch = (playerRepository.resolveOrCreatePlayers(listOf("  Virat Kohli ", "Rohit Sharma")) as ScoringResult.Success).value
        assertEquals(2, firstBatch.size)
        assertEquals("Virat Kohli", firstBatch[0].name)

        // Second call with different casing and extra whitespace should reuse exact same IDs
        val secondBatch = (playerRepository.resolveOrCreatePlayers(listOf("virat kohli", "ROHIT SHARMA  ", "Jasprit Bumrah")) as ScoringResult.Success).value
        assertEquals(3, secondBatch.size)
        assertEquals(firstBatch[0].id, secondBatch[0].id)
        assertEquals(firstBatch[1].id, secondBatch[1].id)
        assertNotEquals(firstBatch[0].id, secondBatch[2].id)

        val allPlayers = (playerRepository.getAllPlayers() as ScoringResult.Success).value
        assertEquals(3, allPlayers.size)
    }

    @Test
    fun legacyListStringSquad_deserializesToPlayerObjectsWithIdAsName() {
        val legacyJson = """{"teamId":"t1","teamName":"Legacy XI","squad":["p1","p2"],"battingOrder":["p1","p2"]}"""
        val roster = scoringJson.decodeFromString(TeamRosterDto.serializer(), legacyJson).toDomain()
        assertEquals(listOf("p1", "p2"), roster.squad)
        assertEquals(listOf(Player("p1", "p1"), Player("p2", "p2")), roster.players)
        assertEquals("p1", roster.playerName("p1"))
    }

    @Test
    fun appendEvent_atomicallyUpdatesInningsSummaryAndMatchListFlow() = runTest {
        val teamA = TeamRoster.fromPlayers("tA", "Alpha", listOf(Player("p1", "Alice"), Player("p2", "Amy")))
        val teamB = TeamRoster.fromPlayers("tB", "Beta", listOf(Player("p3", "Bob"), Player("p4", "Ben")))
        val match = MatchState(
            matchId = "m_atomic",
            rules = MatchPreset.TENNIS.defaultRules,
            teamA = teamA,
            teamB = teamB,
            tossResult = TossResult("tA", true)
        )
        matchRepository.saveMatchState(match)

        // Before any events: NOT_STARTED
        var summaries = matchRepository.observeMatchSummaries().first()
        assertEquals(1, summaries.size)
        assertEquals(MatchStatus.NOT_STARTED, summaries[0].status)

        // Start innings + select bowler + score 4 runs
        eventStore.appendEvent("m_atomic", 1, MatchEventDraft.InningsStarted(1, "tA", "tB", "p1", "p2"))
        eventStore.appendEvent("m_atomic", 1, MatchEventDraft.BowlerSelected("p3"))
        eventStore.appendEvent("m_atomic", 1, MatchEventDraft.Delivery(DeliveryOutcome.Runs(4), 4))

        summaries = matchRepository.observeMatchSummaries().first()
        assertEquals(MatchStatus.IN_PROGRESS, summaries[0].status)
        assertEquals(4, summaries[0].currentRuns)
        assertEquals(0, summaries[0].wicketsFallen)
        assertEquals("0.1", summaries[0].oversFormatted)
        assertEquals("Alpha", summaries[0].battingTeamName)

        // Delete match removes it from summary list
        matchRepository.deleteMatch("m_atomic")
        summaries = matchRepository.observeMatchSummaries().first()
        assertTrue(summaries.isEmpty())
    }

    @Test
    fun migrationFromV2ToV3CreatesPlayerRecordTableAndPreservesV2Matches() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PitchXDatabase.Schema.migrate(driver, oldVersion = 0, newVersion = 2)
        driver.execute(
            null,
            "INSERT INTO match_record(id, title, match_format, overs, created_at, synced) VALUES ('m_v2', 'V2 Match', 'T20', 20, 1000, 0)",
            0
        )

        PitchXDatabase.Schema.migrate(driver, oldVersion = 2, newVersion = PitchXDatabase.Schema.version)
        val db = PitchXDatabase(driver)
        assertNotNull(db.pitchXDatabaseQueries.selectMatchById("m_v2").executeAsOneOrNull())
        db.pitchXDatabaseQueries.insertPlayer("p_1", "Test Player", 2000L)
        val players = db.pitchXDatabaseQueries.selectAllPlayers().executeAsList()
        assertEquals(1, players.size)
        assertEquals("Test Player", players[0].name)
    }
}
