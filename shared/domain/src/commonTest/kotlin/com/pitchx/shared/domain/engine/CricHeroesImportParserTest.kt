package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.social.CareerStatRecord
import com.pitchx.shared.domain.model.social.CareerStatSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CricHeroesImportParserTest {

    @Test
    fun parsesJsonExportAndDerivesMilestoneCertificates() {
        val raw = """
            {
              "format": "TENNIS",
              "matches": 32,
              "innings": 30,
              "runs": 1120,
              "highScore": 108,
              "fifties": 6,
              "hundreds": 1,
              "fours": 94,
              "sixes": 48,
              "wickets": 24,
              "bestBowling": "5/18",
              "economy": 6.45,
              "catches": 14
            }
        """.trimIndent()

        val result = CricHeroesImportParser.parse(raw, null, "u1", 5000L)
        assertTrue(result.isSuccess)
        val preview = result.getOrThrow()
        assertEquals(1, preview.records.size)
        val r = preview.records.first()
        assertEquals(MatchPreset.TENNIS, r.format)
        assertEquals(32, r.matches)
        assertEquals(1120, r.runsScored)
        assertEquals(108, r.highScore)
        assertEquals("5/18", r.bestBowling)
        assertEquals(3, preview.certificates.size)
    }

    @Test
    fun parsesMultiRowCsvExport() {
        val csv = """
            format,matches,innings,runs,high_score,fifties,hundreds,fours,sixes,wickets,best_bowling,economy,catches
            LEATHER,12,11,420,76,3,0,41,11,9,3/22,5.8,6
            BOX,18,16,380,62,2,0,30,22,12,4/14,7.2,8
        """.trimIndent()

        val result = CricHeroesImportParser.parse(csv, null, "u2", 6000L)
        assertTrue(result.isSuccess)
        val preview = result.getOrThrow()
        assertEquals(2, preview.records.size)
        assertEquals(MatchPreset.LEATHER, preview.records[0].format)
        assertEquals(MatchPreset.BOX, preview.records[1].format)
        assertEquals(1, preview.certificates.size)
    }

    @Test
    fun supportsManualFallbackAndRejectsEmptyInput() {
        assertTrue(CricHeroesImportParser.parse("", null, "u1", 100L).isFailure)
        val fallback = CareerStatRecord("m1", "u1", CareerStatSource.MANUAL, MatchPreset.BOX, 10, 9, 250, 55, 1, 0, 20, 12, 8, "3/16", 6.5, 4)
        val preview = CricHeroesImportParser.parse("", fallback, "u1", 200L).getOrThrow()
        assertEquals(CareerStatSource.CRICHEROES_IMPORT, preview.records.first().source)
        assertEquals("50+ Knock", preview.certificates.first().title)
    }
}
