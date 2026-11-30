package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.engine.internal.DeliveryRunsProcessor
import com.pitchx.shared.domain.engine.internal.StrikeRotationProcessor
import com.pitchx.shared.domain.model.scoring.*

data class FallOfWicketUiModel(
    val wicketNumber: Int,
    val scoreAtFall: Int,
    val overNotation: String,
    val dismissedBatterName: String
)

data class PartnershipUiModel(
    val batter1Name: String,
    val batter1Runs: Int,
    val batter2Name: String,
    val batter2Runs: Int,
    val totalRuns: Int,
    val totalBalls: Int,
    val isUnbroken: Boolean = false
)

data class OverBarPoint(
    val overNumber: Int,
    val runsInOver: Int,
    val wicketsInOver: Int
)

data class WormPoint(
    val overNumber: Int,
    val cumulativeRuns: Int,
    val wicketsInOver: Int
)

data class InningsAnalyticsUiModel(
    val inningsNumber: Int,
    val battingTeamName: String,
    val fallOfWickets: List<FallOfWicketUiModel>,
    val partnerships: List<PartnershipUiModel>,
    val manhattan: List<OverBarPoint>,
    val worm: List<WormPoint>
)

data class MvpCandidate(
    val playerId: String,
    val playerName: String,
    val teamName: String,
    val points: Double,
    val summary: String
)

data class MatchAnalyticsUiModel(
    val inningsAnalytics: List<InningsAnalyticsUiModel>,
    val mvp: MvpCandidate?,
    val topContributors: List<MvpCandidate>
)

private data class PartnershipTracker(
    var p1: String,
    var p2: String,
    var r1: Int = 0,
    var r2: Int = 0,
    var totalRuns: Int = 0,
    var totalBalls: Int = 0,
    var striker: String = p1,
    var nonStriker: String = p2,
    var legalInOver: Int = 0
)

private data class SeriesTracker(
    var overNum: Int = 1,
    var legalInOver: Int = 0,
    var overRuns: Int = 0,
    var overWickets: Int = 0,
    var cumRuns: Int = 0
)

object MatchAnalyticsProjector {

    fun projectAnalytics(
        matchState: MatchState,
        eventsByInnings: Map<Int, List<MatchEvent>>
    ): MatchAnalyticsUiModel {
        val inningsList = matchState.inningsList.map { inn ->
            projectInningsAnalytics(matchState, inn, eventsByInnings[inn.inningsNumber].orEmpty())
        }
        val contributors = computeMvpRankings(matchState, eventsByInnings)
        return MatchAnalyticsUiModel(inningsList, contributors.firstOrNull(), contributors.take(3))
    }

    private fun projectInningsAnalytics(
        matchState: MatchState,
        innings: InningsState,
        events: List<MatchEvent>
    ): InningsAnalyticsUiModel {
        val battingTeam = if (innings.battingTeamId == matchState.teamA.teamId) matchState.teamA else matchState.teamB
        val fowModels = innings.fallOfWickets.map { fow ->
            val overStr = if (fow.ballInOver >= innings.overState.rules.ballsPerOver) {
                "${fow.overNumber}.0"
            } else {
                "${fow.overNumber - 1}.${fow.ballInOver}"
            }
            FallOfWicketUiModel(fow.wicketNumber, fow.runsAtFall, overStr, battingTeam.playerName(fow.dismissedBatterId))
        }
        val activeEvents = filterActiveEvents(events)
        val partnerships = extractPartnerships(activeEvents, battingTeam, matchState.rules)
        val (manhattan, worm) = extractOverSeries(activeEvents, matchState.rules)
        return InningsAnalyticsUiModel(innings.inningsNumber, battingTeam.teamName, fowModels, partnerships, manhattan, worm)
    }

    private fun filterActiveEvents(events: List<MatchEvent>): List<MatchEvent> {
        val voided = events.filterIsInstance<MatchEvent.EventVoided>().map { it.targetEventId }.toSet()
        return events.filterNot { it.id in voided || it is MatchEvent.EventVoided }
    }

    private fun extractPartnerships(
        events: List<MatchEvent>,
        battingTeam: TeamRoster,
        baseRules: MatchRules
    ): List<PartnershipUiModel> {
        val start = events.filterIsInstance<MatchEvent.InningsStarted>().firstOrNull() ?: return emptyList()
        var rules = if (start.inningsNumber >= 3) baseRules.forSuperOver() else baseRules
        val list = mutableListOf<PartnershipUiModel>()
        val t = PartnershipTracker(start.strikerId, start.nonStrikerId)

        for (ev in events.drop(1)) {
            when (ev) {
                is MatchEvent.RulesAdjusted -> rules = rules.copy(maxOvers = ev.newMaxOvers ?: rules.maxOvers)
                is MatchEvent.BowlerSelected -> t.legalInOver = 0
                is MatchEvent.NewBatter -> resetPartnershipForNewBatter(t, ev.batterId)
                is MatchEvent.Delivery -> applyDeliveryToPartnership(t, ev, rules, battingTeam, list)
                else -> Unit
            }
        }
        if (t.striker.isNotEmpty() && t.nonStriker.isNotEmpty() && (t.totalBalls > 0 || t.totalRuns > 0 || list.isEmpty())) {
            list.add(PartnershipUiModel(battingTeam.playerName(t.p1), t.r1, battingTeam.playerName(t.p2), t.r2, t.totalRuns, t.totalBalls, true))
        }
        return list
    }

    private fun resetPartnershipForNewBatter(t: PartnershipTracker, batterId: String) {
        val survivor = if (t.striker.isNotEmpty()) t.striker else t.nonStriker
        t.p1 = survivor; t.p2 = batterId; t.r1 = 0; t.r2 = 0; t.totalRuns = 0; t.totalBalls = 0
        t.striker = survivor; t.nonStriker = batterId
    }

    private fun applyDeliveryToPartnership(
        t: PartnershipTracker,
        ev: MatchEvent.Delivery,
        rules: MatchRules,
        battingTeam: TeamRoster,
        list: MutableList<PartnershipUiModel>
    ) {
        val attr = DeliveryRunsProcessor.calculateAttribution(ev.outcome, rules)
        val delta = attr.teamRunsAdded - if (ev.dismissal != null) rules.runsDeductedOnWicket else 0
        t.totalRuns += delta
        if (attr.isLegalBall) { t.totalBalls += 1; t.legalInOver += 1 }
        if (t.striker == t.p1) t.r1 += attr.batterRunsAdded else if (t.striker == t.p2) t.r2 += attr.batterRunsAdded
        if (ev.dismissal != null) {
            list.add(PartnershipUiModel(battingTeam.playerName(t.p1), t.r1, battingTeam.playerName(t.p2), t.r2, t.totalRuns, t.totalBalls, false))
            t.striker = if (ev.dismissal.dismissedBatterId == t.striker) "" else t.striker
            t.nonStriker = if (ev.dismissal.dismissedBatterId == t.nonStriker) "" else t.nonStriker
        } else {
            val rot = StrikeRotationProcessor.rotateStrike(t.striker, t.nonStriker, ev.runsRan, t.legalInOver >= rules.ballsPerOver)
            t.striker = rot.currentStriker; t.nonStriker = rot.currentNonStriker
        }
    }

    private fun extractOverSeries(events: List<MatchEvent>, baseRules: MatchRules): Pair<List<OverBarPoint>, List<WormPoint>> {
        val start = events.filterIsInstance<MatchEvent.InningsStarted>().firstOrNull() ?: return emptyList<OverBarPoint>() to emptyList()
        var rules = if (start.inningsNumber >= 3) baseRules.forSuperOver() else baseRules
        val bars = mutableListOf<OverBarPoint>()
        val worm = mutableListOf<WormPoint>()
        val s = SeriesTracker()

        for (ev in events.drop(1)) {
            when (ev) {
                is MatchEvent.RulesAdjusted -> rules = rules.copy(maxOvers = ev.newMaxOvers ?: rules.maxOvers)
                is MatchEvent.BatterRetired -> if (ev.isOut) {
                    s.overWickets += 1; s.overRuns -= rules.runsDeductedOnWicket; s.cumRuns -= rules.runsDeductedOnWicket
                }
                is MatchEvent.Delivery -> applyDeliveryToSeries(s, ev, rules, bars, worm)
                else -> Unit
            }
        }
        if (s.legalInOver > 0 || s.overRuns != 0 || s.overWickets > 0) {
            bars.add(OverBarPoint(s.overNum, s.overRuns, s.overWickets))
            worm.add(WormPoint(s.overNum, s.cumRuns, s.overWickets))
        }
        return bars to worm
    }

    private fun applyDeliveryToSeries(
        s: SeriesTracker,
        ev: MatchEvent.Delivery,
        rules: MatchRules,
        bars: MutableList<OverBarPoint>,
        worm: MutableList<WormPoint>
    ) {
        val attr = DeliveryRunsProcessor.calculateAttribution(ev.outcome, rules)
        val delta = attr.teamRunsAdded - if (ev.dismissal != null) rules.runsDeductedOnWicket else 0
        s.overRuns += delta; s.cumRuns += delta
        if (ev.dismissal != null) s.overWickets += 1
        if (attr.isLegalBall) s.legalInOver += 1
        if (s.legalInOver >= rules.ballsPerOver) {
            bars.add(OverBarPoint(s.overNum, s.overRuns, s.overWickets))
            worm.add(WormPoint(s.overNum, s.cumRuns, s.overWickets))
            s.overNum += 1; s.legalInOver = 0; s.overRuns = 0; s.overWickets = 0
        }
    }

    private fun computeMvpRankings(matchState: MatchState, eventsByInnings: Map<Int, List<MatchEvent>>): List<MvpCandidate> {
        val pointsMap = mutableMapOf<String, Double>()
        countFieldingAssists(eventsByInnings).forEach { (id, count) ->
            pointsMap[id] = (pointsMap[id] ?: 0.0) + count * 10.0
        }
        for (inn in matchState.inningsList) {
            scoreBattingForMvp(inn, pointsMap)
            scoreBowlingForMvp(inn, matchState.rules.ballsPerOver, pointsMap)
        }
        return pointsMap.entries
            .map { (id, pts) -> buildMvpCandidate(matchState, id, pts) }
            .sortedWith(compareByDescending<MvpCandidate> { it.points }.thenBy { it.playerName })
    }

    private fun countFieldingAssists(eventsByInnings: Map<Int, List<MatchEvent>>): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        eventsByInnings.values.forEach { list ->
            filterActiveEvents(list).filterIsInstance<MatchEvent.Delivery>().forEach { d ->
                val fielder = d.dismissal?.assistedById
                if (!fielder.isNullOrEmpty()) counts[fielder] = (counts[fielder] ?: 0) + 1
            }
        }
        return counts
    }

    private fun scoreBattingForMvp(inn: InningsState, pointsMap: MutableMap<String, Double>) {
        inn.batterScorecards.values.forEach { c ->
            var pts = c.runsScored.toDouble() + c.fours * 1.0 + c.sixes * 2.0
            if (c.ballsFaced >= 5) {
                pts += when {
                    c.strikeRate >= 150.0 -> 5.0
                    c.strikeRate >= 120.0 -> 2.0
                    else -> 0.0
                }
            }
            if (pts > 0.0) pointsMap[c.playerId] = (pointsMap[c.playerId] ?: 0.0) + pts
        }
    }

    private fun scoreBowlingForMvp(inn: InningsState, ballsPerOver: Int, pointsMap: MutableMap<String, Double>) {
        inn.bowlerFigures.values.forEach { b ->
            var pts = b.wicketsTaken * 20.0 + b.maidens * 5.0
            if (b.legalDeliveriesBowled >= ballsPerOver) {
                val econ = b.economyRate(ballsPerOver)
                pts += when {
                    econ <= 6.0 -> 5.0
                    econ <= 7.5 -> 2.0
                    else -> 0.0
                }
            }
            if (pts > 0.0) pointsMap[b.playerId] = (pointsMap[b.playerId] ?: 0.0) + pts
        }
    }

    private fun buildMvpCandidate(matchState: MatchState, playerId: String, pts: Double): MvpCandidate {
        val inTeamA = matchState.teamA.players.any { it.id == playerId }
        val team = if (inTeamA) matchState.teamA else matchState.teamB
        val name = team.playerName(playerId)
        val runs = matchState.inningsList.sumOf { it.batterScorecards[playerId]?.runsScored ?: 0 }
        val wkts = matchState.inningsList.sumOf { it.bowlerFigures[playerId]?.wicketsTaken ?: 0 }
        val summary = buildList {
            if (runs > 0) add("$runs runs")
            if (wkts > 0) add("$wkts wkts")
        }.joinToString(" • ").ifEmpty { "${pts.toInt()} pts" }
        return MvpCandidate(playerId, name, team.teamName, pts, summary)
    }
}
