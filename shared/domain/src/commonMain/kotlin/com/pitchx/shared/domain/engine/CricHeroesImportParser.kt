package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.MatchState
import com.pitchx.shared.domain.model.scoring.MatchStatus
import com.pitchx.shared.domain.model.social.*

object CricHeroesImportParser {

    fun isValidCricHeroesUrl(url: String): Boolean {
        val normalized = url.trim().lowercase()
        return Regex("^https?://([a-z0-9-]+\\.)*cricheroes\\.(com|in)(:\\d+)?(/.*|\\?.*|#.*)?$")
            .matches(normalized)
    }

    fun parse(
        rawInput: String?,
        manualFallback: CareerStatRecord?,
        userId: String,
        nowEpochMs: Long
    ): Result<CricHeroesImportPreview> {
        val trimmed = rawInput?.trim().orEmpty()
        if (trimmed.isNotEmpty()) {
            val records = parseRecords(trimmed, userId, nowEpochMs)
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
        ) ?: return Result.failure(IllegalArgumentException("Paste CricHeroes link/text or enter stats"))
        val records = listOf(manual)
        val certs = deriveCertificates(records, userId, nowEpochMs)
        return Result.success(CricHeroesImportPreview(records, certs, toSummaryJson(records)))
    }

    private fun parseRecords(raw: String, userId: String, nowMs: Long): List<CareerStatRecord> {
        val structured = if (raw.startsWith("{") || raw.startsWith("[")) {
            parseJsonObjects(raw, userId, nowMs)
        } else {
            parseCsv(raw, userId, nowMs)
        }
        return structured.ifEmpty { parseRawPageText(raw, userId, nowMs) }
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
        val knownHeaders = setOf("matches", "mat", "runs", "runs_scored", "wickets", "wickets_taken", "wkts")
        if (headers.size < 2 || headers.none { it in knownHeaders }) return emptyList()
        return lines.drop(1).mapNotNull { row ->
            val cols = row.split(",").map { it.trim() }
            if (cols.size < 2) return@mapNotNull null
            fun col(vararg names: String): String {
                val idx = headers.indexOfFirst { h -> names.any { it == h } }
                return if (idx in cols.indices) cols[idx] else ""
            }
            val matches = col("matches", "mat").toIntOrNull() ?: 0
            val runs = col("runs", "runs_scored").toIntOrNull() ?: 0
            val wickets = col("wickets", "wickets_taken", "wkts").toIntOrNull() ?: 0
            val catches = col("catches", "ct").toIntOrNull() ?: 0
            if (matches == 0 && runs == 0 && wickets == 0 && catches == 0) return@mapNotNull null
            val fmt = parseFormat(col("format", "preset"))
            CareerStatRecord(
                id = "ch_${fmt?.name ?: "ALL"}", userId = userId, source = CareerStatSource.CRICHEROES_IMPORT, format = fmt,
                matches = matches, innings = col("innings", "inns").toIntOrNull() ?: 0, runsScored = runs,
                highScore = col("high_score", "highscore", "hs").toIntOrNull() ?: 0,
                fifties = col("fifties", "50s").toIntOrNull() ?: 0, hundreds = col("hundreds", "100s").toIntOrNull() ?: 0,
                fours = col("fours", "4s").toIntOrNull() ?: 0, sixes = col("sixes", "6s").toIntOrNull() ?: 0,
                wicketsTaken = wickets, bestBowling = col("best_bowling", "best").ifBlank { "0/0" },
                economyRate = col("economy", "economy_rate", "econ").toDoubleOrNull() ?: 0.0,
                catches = catches, updatedAt = nowMs
            )
        }.distinctBy { it.format }
    }

    private fun parseRawPageText(raw: String, userId: String, nowMs: Long): List<CareerStatRecord> {
        val stats = extractRawStatMap(raw)
        val matches = cleanInt(stats["matches"])
        val runs = cleanInt(stats["runs"])
        val wickets = cleanInt(stats["wickets"])
        val catches = cleanInt(stats["catches"])
        if (matches == 0 && runs == 0 && wickets == 0 && catches == 0) return emptyList()
        val fmt = detectSingleFormat(raw)
        return listOf(
            CareerStatRecord(
                id = "ch_${fmt?.name ?: "ALL"}",
                userId = userId,
                source = CareerStatSource.CRICHEROES_IMPORT,
                format = fmt,
                matches = matches,
                innings = cleanInt(stats["innings"]).coerceAtLeast(if (runs > 0) 1 else 0),
                runsScored = runs,
                highScore = cleanInt(stats["hs"]),
                fifties = cleanInt(stats["50s"]),
                hundreds = cleanInt(stats["100s"]),
                fours = cleanInt(stats["4s"]),
                sixes = cleanInt(stats["6s"]),
                wicketsTaken = wickets,
                bestBowling = cleanBest(stats["best"]),
                economyRate = stats["economy"]?.replace(",", "")?.toDoubleOrNull() ?: 0.0,
                catches = catches,
                updatedAt = nowMs
            )
        )
    }

    private fun extractRawStatMap(raw: String): Map<String, String> {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val stats = mutableMapOf<String, String>()
        collectTabularStats(lines, stats)
        collectLinePairStats(lines, stats)
        collectInlineStats(lines, stats)
        return stats
    }

    private fun collectTabularStats(lines: List<String>, out: MutableMap<String, String>) {
        val splitter = Regex("\\t+|\\s{2,}")
        for (i in 0 until lines.size - 1) {
            val headers = lines[i].split(splitter).mapNotNull { normalizeStatKey(it) }
            if (headers.size < 3) continue
            val rawCells = lines[i].split(splitter)
            val values = lines[i + 1].split(splitter).map { it.trim() }
            if (rawCells.size != values.size) continue
            rawCells.forEachIndexed { idx, cell ->
                val key = normalizeStatKey(cell)
                val valToken = values.getOrNull(idx).orEmpty()
                if (key != null && isStatValueToken(valToken) && key !in out) out[key] = valToken
            }
        }
    }

    private fun collectLinePairStats(lines: List<String>, out: MutableMap<String, String>) {
        val fwd = lines.indices.count { i ->
            normalizeStatKey(lines[i]) != null && isStatValueToken(lines.getOrNull(i + 1).orEmpty())
        }
        val bwd = lines.indices.count { i ->
            normalizeStatKey(lines[i]) != null && isStatValueToken(lines.getOrNull(i - 1).orEmpty())
        }
        val delta = if (bwd > fwd) -1 else 1
        for (i in lines.indices) {
            val key = normalizeStatKey(lines[i]) ?: continue
            val neighbor = lines.getOrNull(i + delta).orEmpty()
            if (isStatValueToken(neighbor) && key !in out) out[key] = neighbor
        }
    }

    private fun collectInlineStats(lines: List<String>, out: MutableMap<String, String>) {
        val labelPattern = "matches played|high score|highest score|best bowling|economy rate|runs scored|wickets taken|matches|innings|highest|wickets|economy|hundreds|fifties|catches|100s|50s|inns|wkts|econ|runs|mat|inn|hs|4s|6s|bbi|best|eco|ct"
        val rx = Regex("\\b($labelPattern)\\b[ \\t]*[:=\\-]?[ \\t]*([0-9]+(?:[,./-][0-9]+)*\\*?)(?![a-zA-Z0-9])", RegexOption.IGNORE_CASE)
        for (line in lines) {
            rx.findAll(line).forEach { m ->
                val key = normalizeStatKey(m.groupValues[1]) ?: return@forEach
                if (key !in out) out[key] = m.groupValues[2]
            }
        }
    }

    private fun normalizeStatKey(token: String): String? = when (token.trim().lowercase().replace(Regex("\\s+"), " ")) {
        "matches", "mat", "matches played" -> "matches"
        "innings", "inn", "inns" -> "innings"
        "runs", "runs scored" -> "runs"
        "highest", "high score", "highest score", "hs" -> "hs"
        "50s", "fifties" -> "50s"
        "100s", "hundreds" -> "100s"
        "4s", "fours" -> "4s"
        "6s", "sixes" -> "6s"
        "wickets", "wkts", "wickets taken" -> "wickets"
        "best", "bbi", "best bowling" -> "best"
        "economy", "econ", "eco", "economy rate" -> "economy"
        "catches", "ct" -> "catches"
        else -> null
    }

    private fun detectSingleFormat(raw: String): MatchPreset? {
        val found = listOf(
            MatchPreset.LEATHER to Regex("\\bleather\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw),
            MatchPreset.TENNIS to Regex("\\btennis\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw),
            MatchPreset.BOX to Regex("\\bbox\\s*(cricket)?\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw)
        ).filter { it.second }.map { it.first }
        return if (found.size == 1) found.first() else null
    }

    private fun isStatValueToken(s: String): Boolean = Regex("^[0-9]+(?:[,./-][0-9]+)*\\*?$").matches(s.trim())

    private fun cleanInt(raw: String?): Int = raw?.replace(",", "")?.trimEnd('*')?.toIntOrNull() ?: 0

    private fun cleanBest(raw: String?): String {
        val m = raw?.let { Regex("(\\d+)\\s*[/\\-]\\s*(\\d+)").find(it) } ?: return "0/0"
        return "${m.groupValues[1]}/${m.groupValues[2]}"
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
