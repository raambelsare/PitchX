package com.pitchx.android.scorecard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.shared.domain.engine.*

@Composable
fun MvpBannerCard(mvp: MvpCandidate, topContributors: List<MvpCandidate>) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1F2B22)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("PLAYER OF THE MATCH (MVP)", color = PitchXColors.PitchXNeonGreen, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(modifier = Modifier.height(2.dp))
            Text("${mvp.playerName} (${mvp.teamName}) • ${mvp.summary}", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            if (topContributors.size > 1) {
                val others = topContributors.drop(1).joinToString(" | ") { "${it.playerName}: ${it.summary}" }
                Text("Top: $others", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun FallOfWicketsCard(fows: List<FallOfWicketUiModel>) {
    if (fows.isEmpty()) return
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("FALL OF WICKETS", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            val text = fows.joinToString("  •  ") { "${it.wicketNumber}-${it.scoreAtFall} (${it.dismissedBatterName}, ${it.overNotation})" }
            Text(text, color = PitchXColors.PitchXTextPrimary, fontSize = 12.sp)
        }
    }
}

@Composable
fun PartnershipsCard(partnerships: List<PartnershipUiModel>) {
    if (partnerships.isEmpty()) return
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("PARTNERSHIPS", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            partnerships.forEach { p ->
                val unbrokenTag = if (p.isUnbroken) "*" else ""
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${p.batter1Name} (${p.batter1Runs}) & ${p.batter2Name} (${p.batter2Runs})", color = PitchXColors.PitchXTextPrimary, fontSize = 12.sp)
                    Text("${p.totalRuns}$unbrokenTag (${p.totalBalls}b)", color = PitchXColors.PitchXNeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ManhattanChartCard(analytics: InningsAnalyticsUiModel) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("MANHATTAN — ${analytics.battingTeamName.uppercase()}", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))
            if (analytics.manhattan.isEmpty()) {
                Text("No overs bowled yet", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
            } else {
                ManhattanCanvas(analytics.manhattan)
            }
        }
    }
}

@Composable
private fun ManhattanCanvas(points: List<OverBarPoint>) {
    val maxRuns = (points.maxOfOrNull { it.runsInOver } ?: 1).coerceAtLeast(6)
    val neonGreen = PitchXColors.PitchXNeonGreen
    val accentRed = PitchXColors.PitchXAccentRed
    Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
        val barSlot = size.width / points.size.coerceAtLeast(1)
        val barWidth = (barSlot * 0.6f).coerceAtLeast(6f)
        val chartHeight = size.height - 20f
        points.forEachIndexed { idx, pt ->
            val ratio = (pt.runsInOver.coerceAtLeast(0).toFloat() / maxRuns.toFloat()).coerceIn(0f, 1f)
            val barH = ratio * chartHeight
            val left = idx * barSlot + (barSlot - barWidth) / 2f
            val top = size.height - barH
            drawRect(color = neonGreen, topLeft = Offset(left, top), size = Size(barWidth, barH))
            if (pt.wicketsInOver > 0) {
                drawCircle(color = accentRed, radius = 6f, center = Offset(left + barWidth / 2f, (top - 10f).coerceAtLeast(8f)))
            }
        }
    }
}

@Composable
fun WormChartCard(inningsList: List<InningsAnalyticsUiModel>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("WORM COMPARISON", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            WormLegend(inningsList)
            Spacer(modifier = Modifier.height(10.dp))
            WormCanvas(inningsList)
        }
    }
}

@Composable
private fun WormLegend(inningsList: List<InningsAnalyticsUiModel>) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        inningsList.forEachIndexed { idx, inn ->
            val color = if (idx % 2 == 0) PitchXColors.PitchXNeonGreen else Color(0xFF40C4FF)
            Text("● ${inn.battingTeamName}", color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun WormCanvas(inningsList: List<InningsAnalyticsUiModel>) {
    val maxOvers = (inningsList.maxOfOrNull { it.worm.size } ?: 1).coerceAtLeast(1)
    val maxRuns = (inningsList.flatMap { it.worm }.maxOfOrNull { it.cumulativeRuns } ?: 10).coerceAtLeast(10)
    val neonGreen = PitchXColors.PitchXNeonGreen
    val accentRed = PitchXColors.PitchXAccentRed
    Canvas(modifier = Modifier.fillMaxWidth().height(160.dp)) {
        inningsList.forEachIndexed { idx, inn ->
            val color = if (idx % 2 == 0) neonGreen else Color(0xFF40C4FF)
            drawWormLine(inn.worm, maxOvers, maxRuns, color, accentRed)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWormLine(
    points: List<WormPoint>,
    maxOvers: Int,
    maxRuns: Int,
    lineColor: Color,
    wicketColor: Color
) {
    if (points.isEmpty()) return
    val path = Path().apply { moveTo(0f, size.height) }
    points.forEach { pt ->
        val x = (pt.overNumber.toFloat() / maxOvers.toFloat()) * size.width
        val y = size.height - ((pt.cumulativeRuns.coerceAtLeast(0).toFloat() / maxRuns.toFloat()) * size.height)
        path.lineTo(x, y)
        if (pt.wicketsInOver > 0) drawCircle(wicketColor, radius = 5f, center = Offset(x, y))
    }
    drawPath(path = path, color = lineColor, style = Stroke(width = 4f))
}
