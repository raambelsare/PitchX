package com.pitchx.android.scorecard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.shared.domain.engine.BatterStatus
import com.pitchx.shared.domain.engine.InningsScorecardUiModel
import com.pitchx.shared.domain.engine.ScorecardBatterRow
import com.pitchx.shared.domain.engine.ScorecardBowlerRow
import kotlin.math.round

@Composable
fun ScorecardBattingCard(innings: InningsScorecardUiModel, onPlayerClick: (String) -> Unit = {}) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            BattingHeaderRow()
            Spacer(modifier = Modifier.height(8.dp))
            innings.batters.filter { it.status != BatterStatus.DID_NOT_BAT }.forEach { row ->
                BattingBatterRow(row, onPlayerClick)
                HorizontalDivider(color = PitchXColors.PitchXDivider, modifier = Modifier.padding(vertical = 6.dp))
            }
            ExtrasAndTotalSection(innings)
            if (innings.didNotBatNames.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Did not bat: ${innings.didNotBatNames.joinToString(", ")}",
                    color = PitchXColors.PitchXTextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun BattingHeaderRow() {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text("BATTER", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2.6f))
        Text("R", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("B", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("4s", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("6s", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("SR", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.3f), textAlign = TextAlign.End)
    }
}

@Composable
private fun BattingBatterRow(row: ScorecardBatterRow, onPlayerClick: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onPlayerClick(row.playerId) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(2.6f)) {
            val nameColor = if (row.status == BatterStatus.NOT_OUT) PitchXColors.PitchXNeonGreen else PitchXColors.PitchXTextPrimary
            Text(row.name, color = nameColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(row.statusLabel, color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp)
        }
        Text("${row.runs}", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("${row.balls}", color = PitchXColors.PitchXTextSecondary, fontSize = 13.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("${row.fours}", color = PitchXColors.PitchXTextSecondary, fontSize = 13.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("${row.sixes}", color = PitchXColors.PitchXTextSecondary, fontSize = 13.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text(formatOneDecimal(row.strikeRate), color = PitchXColors.PitchXTextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1.3f), textAlign = TextAlign.End)
    }
}

@Composable
private fun ExtrasAndTotalSection(innings: InningsScorecardUiModel) {
    val ext = innings.extras
    Text(
        text = "Extras: ${ext.totalExtras} (wd ${ext.wides}, nb ${ext.noBalls}, b ${ext.byes}, lb ${ext.legByes})",
        color = PitchXColors.PitchXTextSecondary,
        fontSize = 12.sp
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = "Total: ${innings.totalRuns}/${innings.wicketsFallen} (${innings.oversFormatted} ov)",
        color = PitchXColors.PitchXTextPrimary,
        fontSize = 15.sp,
        fontWeight = FontWeight.ExtraBold
    )
}

@Composable
fun ScorecardBowlingCard(innings: InningsScorecardUiModel, onPlayerClick: (String) -> Unit = {}) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            BowlingHeaderRow()
            Spacer(modifier = Modifier.height(8.dp))
            innings.bowlers.forEach { row ->
                BowlingRow(row, onPlayerClick)
                HorizontalDivider(color = PitchXColors.PitchXDivider, modifier = Modifier.padding(vertical = 6.dp))
            }
        }
    }
}

@Composable
private fun BowlingHeaderRow() {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text("BOWLER", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2.6f))
        Text("O", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("M", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("R", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("W", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("ECON", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.3f), textAlign = TextAlign.End)
    }
}

@Composable
private fun BowlingRow(row: ScorecardBowlerRow, onPlayerClick: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onPlayerClick(row.playerId) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(row.name, color = PitchXColors.PitchXTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(2.6f))
        Text(row.overs, color = PitchXColors.PitchXTextSecondary, fontSize = 13.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("${row.maidens}", color = PitchXColors.PitchXTextSecondary, fontSize = 13.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("${row.runs}", color = PitchXColors.PitchXTextSecondary, fontSize = 13.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text("${row.wickets}", color = PitchXColors.PitchXNeonGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
        Text(formatTwoDecimals(row.economy), color = PitchXColors.PitchXTextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1.3f), textAlign = TextAlign.End)
    }
}

private fun formatOneDecimal(value: Double): String {
    val tenths = round(value * 10.0).toLong()
    return "${tenths / 10}.${tenths % 10}"
}

private fun formatTwoDecimals(value: Double): String {
    val hundredths = round(value * 100.0).toLong()
    val frac = (hundredths % 100).toString().padStart(2, '0')
    return "${hundredths / 100}.$frac"
}
