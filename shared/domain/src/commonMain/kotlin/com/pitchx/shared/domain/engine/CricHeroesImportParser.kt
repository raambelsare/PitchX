package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.MatchState
import com.pitchx.shared.domain.model.scoring.MatchStatus
import com.pitchx.shared.domain.model.social.*

object CricHeroesImportParser {

    fun parse(
        rawInput: String?,
        manualFallback: CareerStatRecord?,
        userId: String,
        nowEpochMs: Long
    ): Result<CricHeroesImportPreview> {
        val trimmed = rawInput?.trim().orEmpty()
        if (trimmed.isNotEmpty()) {
            val records = if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
                parseJsonObjects(trimmed, userId, nowEpochMs)
            } else {
                parseCsv(trimmed, userId, nowEpochMs)
            }
            if (records.isEmpty()) {
                return Result.failure(IllegalArgumentException("No valid stat rows found in CricHeroes export"))
            }
            val certs = deriveCertificates(records, userId, nowEpochMs)
            return Result.success(CricHeroesImportPreview(records, certs, toSummaryJson(records)))
        }
        val manual = manualFallback?.copy(
            id = "ch_${manualFallback.format?.name ?: "ALL"}",
            userId = userId,
            source = CareerStatSource.CRICHEROES_IMPORT,
            updatedAt = nowEpochMs
        ) ?: return Result.failure(IllegalArgumentException("Paste CricHeroes JSON/CSV or enter stats"))
        val records = listOf(manual)
        val certs = deriveCertificates(records, userId, nowEpochMs)
        return Result.success(CricHeroesImportPreview(records, certs, toSummaryJson(records)))
    }

    fun deriveCertificates(
        records: List<CareerStatRecord>,
        userId: String,
        nowEpochMs: Long
    ): List<PlayerCertificate> {
        val list = mutableListOf<PlayerCertificate>()
        val total50s = records.sumOf { it.fifties }
        val maxScore = records.maxOfOrNull { it.highScore } ?: 0
        val total100s = records.sumOf { it.hundreds }
        val maxWkts = records.maxOfOrNull { parseBestWickets(it.bestBowling) } ?: 0
        if (total50s > 0 || maxScore >= 50) {
            list += PlayerCertificate("cert_ch_50", userId, "50+ Knock", CertificateCategory.CRICHEROES, null, nowEpochMs, "Imported CricHeroes milestone (HS $maxScore)")
        }
        if (total100s > 0 || maxScore >= 100) {
            list += PlayerCertificate("cert_ch_100", userId, "Century Club", CertificateCategory.CRICHEROES, null, nowEpochMs, "Imported $total100s century(s)")
        }
        if (maxWkts >= 5) {
            list += PlayerCertificate("cert_ch_5w", userId, "5-Wicket Haul", CertificateCategory.CRICHEROES, null, nowEpochMs, "Best bowling $maxWkts wickets in an innings")
        }
        return list
    }

    fun deriveVerifiedCertificates(
        matches: List<MatchState>,
        userId: String,
        nowEpochMs: Long
    ): List<PlayerCertificate> {
        val completed = matches.filter { it.status == MatchStatus.COMPLETED }
        if (completed.isEmpty()) return emptyList()
        val certs = mutableListOf<PlayerCertificate>()
        var hasFifty = false
        var hasCentury = false
        var hasFiveWicket = false
        for (match in completed) {
            for (inn in match.inningsList) {
                for (b in inn.batterScorecards.values) {
                    if (b.runsScored >= 100) hasCentury = true
                    else if (b.runsScored >= 50) hasFifty = true
                }
                for (bw in inn.bowlerFigures.values) {
                    if (bw.wicketsTaken >= 5) hasFiveWicket = true
                }
            }
        }
        if (hasFifty) certs += PlayerCertificate("cert_px_50", userId, "50+ Knock", CertificateCategory.BATTING, null, nowEpochMs, "PitchX verified half-century")
        if (hasCentury) certs += PlayerCertificate("cert_px_100", userId, "Century Club", CertificateCategory.MILESTONE, null, nowEpochMs, "PitchX verified century")
        if (hasFiveWicket) certs += PlayerCertificate("cert_px_5w", userId, "5-Wicket Haul", CertificateCategory.BOWLING, null, nowEpochMs, "PitchX verified 5W innings")
        return certs
    }

    private fun parseJsonObjects(raw: String, userId: String, nowMs: Long): List<CareerStatRecord> {
        val objects = Regex("\\{[^{}]*\\}").findAll(raw).map { it.value }.toList()
        return objects.mapNotNull { block ->
            val fmt = parseFormat(extractJsonString(block, "format") ?: extractJsonString(block, "preset"))
            val runs = extractJsonInt(block, "runs", "runs_scored", "runsScored")
            val matches = extractJsonInt(block, "matches", "mat")
            val wickets = extractJsonInt(block, "wickets", "wickets_taken", "wicketsTaken", "wkts")
            if (matches == 0 && runs == 0 && wickets == 0) return@mapNotNull null
            CareerStatRecord(
                id = "ch_${fmt?.name ?: "ALL"}",
                userId = userId,
                source = CareerStatSource.CRICHEROES_IMPORT,
                format = fmt,
                matches = matches,
                innings = extractJsonInt(block, "innings", "inns").coerceAtLeast(if (runs > 0) 1 else 0),
                runsScored = runs,
                highScore = extractJsonInt(block, "highScore", "high_score", "hs"),
                fifties = extractJsonInt(block, "fifties", "50s"),
                hundreds = extractJsonInt(block, "hundreds", "100s"),
                fours = extractJsonInt(block, "fours", "4s"),
                sixes = extractJsonInt(block, "sixes", "6s"),
                wicketsTaken = wickets,
                bestBowling = extractJsonString(block, "bestBowling") ?: extractJsonString(block, "best_bowling") ?: "0/0",
                economyRate = extractJsonDouble(block, "economy", "economy_rate", "economyRate", "econ"),
                catches = extractJsonInt(block, "catches", "ct"),
                updatedAt = nowMs
            )
        }.distinctBy { it.format }
    }

    private fun parseCsv(raw: String, userId: String, nowMs: Long): List<CareerStatRecord> {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 2) return emptyList()
        val headers = lines.first().split(",").map { it.trim().lowercase() }
        return lines.drop(1).mapNotNull { row ->
            val cols = row.split(",").map { it.trim() }
            if (cols.size < 2) return@mapNotNull null
            fun col(vararg names: String): String {
                val idx = headers.indexOfFirst { h -> names.any { it == h } }
                return if (idx in cols.indices) cols[idx] else ""
            }
            val fmt = parseFormat(col("format", "preset"))
            CareerStatRecord(
                id = "ch_${fmt?.name ?: "ALL"}",
                userId = userId,
                source = CareerStatSource.CRICHEROES_IMPORT,
                format = fmt,
                matches = col("matches", "mat").toIntOrNull() ?: 0,
                innings = col("innings", "inns").toIntOrNull() ?: 0,
                runsScored = col("runs", "runs_scored").toIntOrNull() ?: 0,
                highScore = col("high_score", "highscore", "hs").toIntOrNull() ?: 0,
                fifties = col("fifties", "50s").toIntOrNull() ?: 0,
                hundreds = col("hundreds", "100s").toIntOrNull() ?: 0,
                fours = col("fours", "4s").toIntOrNull() ?: 0,
                sixes = col("sixes", "6s").toIntOrNull() ?: 0,
                wicketsTaken = col("wickets", "wickets_taken", "wkts").toIntOrNull() ?: 0,
                bestBowling = col("best_bowling", "best").ifBlank { "0/0" },
                economyRate = col("economy", "economy_rate", "econ").toDoubleOrNull() ?: 0.0,
                catches = col("catches", "ct").toIntOrNull() ?: 0,
                updatedAt = nowMs
            )
        }.distinctBy { it.format }
    }

    private fun parseFormat(raw: String?): MatchPreset? = when (raw?.trim()?.uppercase()) {
        "LEATHER" -> MatchPreset.LEATHER
        "TENNIS" -> MatchPreset.TENNIS
        "BOX" -> MatchPreset.BOX
        else -> null
    }

    private fun parseBestWickets(best: String): Int =
        best.substringBefore('/').trim().toIntOrNull() ?: 0

    private fun extractJsonString(block: String, key: String): String? {
        val m = Regex("\"$key\"\\s*:\\s*\"([^\"]*)\"", RegexOption.IGNORE_CASE).find(block)
        return m?.groupValues?.getOrNull(1)
    }

    private fun extractJsonInt(block: String, vararg keys: String): Int {
        for (k in keys) {
            val m = Regex("\"$k\"\\s*:\\s*(\\d+)", RegexOption.IGNORE_CASE).find(block)
            if (m != null) return m.groupValues[1].toIntOrNull() ?: 0
        }
        return 0
    }

    private fun extractJsonDouble(block: String, vararg keys: String): Double {
        for (k in keys) {
            val m = Regex("\"$k\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)", RegexOption.IGNORE_CASE).find(block)
            if (m != null) return m.groupValues[1].toDoubleOrNull() ?: 0.0
        }
        return 0.0
    }

    private fun toSummaryJson(records: List<CareerStatRecord>): String =
        records.joinToString(prefix = "[", postfix = "]") { r ->
            """{"format":"${r.format?.name ?: "ALL"}","matches":${r.matches},"runs":${r.runsScored},"wickets":${r.wicketsTaken}}"""
        }
}
