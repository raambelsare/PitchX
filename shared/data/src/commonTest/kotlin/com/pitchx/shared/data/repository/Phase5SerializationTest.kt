package com.pitchx.shared.data.repository

import com.pitchx.shared.data.local.serialization.MatchEventPayloadDto
import com.pitchx.shared.data.local.serialization.MatchRulesDto
import com.pitchx.shared.data.local.serialization.scoringJson
import com.pitchx.shared.domain.model.scoring.MatchEvent
import org.junit.Assert.*
import org.junit.Test

class Phase5SerializationTest {

    @Test
    fun legacyMatchRulesJson_deserializesWithPhase5Defaults() {
        val legacyRulesJson = """{"maxOvers":20,"ballsPerOver":6,"maxOversPerBowler":4,"playersPerSide":11,"allOutWickets":10,"widePenaltyRuns":1,"noBallPenaltyRuns":1,"hasFreeHitOnNoBall":true,"fourBoundaryRuns":4,"sixBoundaryRuns":6}"""
        val rules = scoringJson.decodeFromString(MatchRulesDto.serializer(), legacyRulesJson).toDomain()
        assertFalse(rules.allowLastManStanding)
        assertEquals(0, rules.runsDeductedOnWicket)
        assertTrue(rules.rebowlWide)
        assertTrue(rules.rebowlNoBall)
    }

    @Test
    fun rulesAdjustedEvent_roundTripsThroughSerialization() {
        val dto = MatchEventPayloadDto.RulesAdjusted(newMaxOvers = 12, newTargetRuns = 98, reason = "Rain delay")
        val json = scoringJson.encodeToString(MatchEventPayloadDto.serializer(), dto)
        val decoded = scoringJson.decodeFromString(MatchEventPayloadDto.serializer(), json).toDomain("e1", 5L, 1234L)
        assertTrue(decoded is MatchEvent.RulesAdjusted)
        val adj = decoded as MatchEvent.RulesAdjusted
        assertEquals(12, adj.newMaxOvers)
        assertEquals(98, adj.newTargetRuns)
        assertEquals("Rain delay", adj.reason)
    }
}
