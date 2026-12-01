package com.pitchx.android.scoring

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors

@Composable
fun ScoreboardHeader(
    uiState: ScoringUiState,
    onIntent: (ScoringIntent) -> Unit,
    onOpenScorecard: () -> Unit = {}
) {
    val mesh = Brush.linearGradient(listOf(PitchXColors.PitchXMeshEmerald, PitchXColors.PitchXMeshTeal, PitchXColors.PitchXMeshEnd))
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(mesh)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            ScoreboardTopActions(uiState, onIntent, onOpenScorecard)
            Spacer(modifier = Modifier.height(8.dp))
            ScoreboardRunsAndRates(uiState)
            uiState.completionSummary?.let { ScoreboardCompletionBanner(uiState, it, onIntent, onOpenScorecard) }
        }
    }
}

@Composable
private fun ScoreboardTopActions(uiState: ScoringUiState, onIntent: (ScoringIntent) -> Unit, onOpenScorecard: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("${uiState.battingTeamName.uppercase()} (Inn ${uiState.inningsNumber})", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xCCFFFFFF))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (uiState.isFreeHitActive) {
                Surface(color = Color(0x3300E676), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, Color(0xFF00E676))) {
                    Text("FREE HIT", modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), color = Color(0xFF00E676), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            TextButton(onClick = onOpenScorecard, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                Text("SCORECARD", color = Color(0xFF00E676), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            ScoringOverflowMenu(onIntent)
        }
    }
}

@Composable
private fun ScoreboardRunsAndRates(uiState: ScoringUiState) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${uiState.totalRuns}/${uiState.wicketsFallen}", fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Spacer(modifier = Modifier.width(12.dp))
            Text("(${uiState.oversFormatted} ov)", fontSize = 16.sp, color = Color(0xB3FFFFFF), modifier = Modifier.padding(bottom = 6.dp))
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("CRR: ${uiState.runRate}", fontSize = 13.sp, color = Color.White)
            uiState.targetRuns?.let { target ->
                Text("Target: $target (Req: ${uiState.requiredRunRate ?: "-"})", fontSize = 12.sp, color = Color(0xFF00E676), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ScoreboardCompletionBanner(
    uiState: ScoringUiState,
    summary: MatchCompletionUiModel,
    onIntent: (ScoringIntent) -> Unit,
    onOpenScorecard: () -> Unit
) {
    val green = Color(0xFF00E676)
    Spacer(modifier = Modifier.height(12.dp))
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF0A2418)), shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(summary.title, color = green, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            Text(summary.resultDescription, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(modifier = Modifier.height(8.dp))
            if (uiState.inningsNumber == 1) {
                Button(onClick = { onIntent(ScoringIntent.StartSecondInnings) }, colors = ButtonDefaults.buttonColors(containerColor = green)) {
                    Text("Start 2nd Innings", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            } else {
                if (summary.isTie) {
                    Button(onClick = { onIntent(ScoringIntent.StartSuperOver) }, colors = ButtonDefaults.buttonColors(containerColor = green)) {
                        Text("Start Super Over", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                OutlinedButton(onClick = onOpenScorecard) { Text("View Full Scorecard", color = green, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun BattersAndBowlerSection(uiState: ScoringUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            BatterTableSection(uiState)
            HorizontalDivider(color = PitchXColors.PitchXHairlineBorder, modifier = Modifier.padding(vertical = 10.dp))
            BowlerTableSection(uiState)
        }
    }
}

@Composable
private fun BatterTableSection(uiState: ScoringUiState) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text("BATTER", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2.5f))
        listOf("R", "B", "4s", "6s").forEach { col ->
            Text(col, color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        Text("SR", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
    }
    Spacer(modifier = Modifier.height(6.dp))
    uiState.striker?.let { BatterStatRow(it, isStriker = true) }
    Spacer(modifier = Modifier.height(4.dp))
    uiState.nonStriker?.let { BatterStatRow(it, isStriker = false) }
        ?: if (uiState.striker != null) Text("  Last Man Standing (Single Batter)", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp) else Unit
}

@Composable
private fun BatterStatRow(batter: BatterDisplayUiModel, isStriker: Boolean) {
    val label = if (isStriker) "* ${batter.name}" else "  ${batter.name}"
    val labelColor = if (isStriker) PitchXColors.PitchXVoltGreen else PitchXColors.PitchXTextPrimary
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = labelColor, fontSize = 13.sp, fontWeight = if (isStriker) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(2.5f))
        Text(batter.runs.toString(), color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        Text(batter.balls.toString(), color = PitchXColors.PitchXTextSecondary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        Text(batter.fours.toString(), color = PitchXColors.PitchXTextSecondary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        Text(batter.sixes.toString(), color = PitchXColors.PitchXTextSecondary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        Text(batter.strikeRate, color = PitchXColors.PitchXTextSecondary, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
    }
}

@Composable
private fun BowlerTableSection(uiState: ScoringUiState) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text("BOWLER", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2.5f))
        listOf("O", "M", "R", "W").forEach { col ->
            Text(col, color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        Text("ECON", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
    }
    Spacer(modifier = Modifier.height(4.dp))
    uiState.currentBowler?.let { bowler ->
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(bowler.name, color = PitchXColors.PitchXTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(2.5f))
            Text(bowler.overs, color = PitchXColors.PitchXTextSecondary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text(bowler.maidens.toString(), color = PitchXColors.PitchXTextSecondary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text(bowler.runsConceded.toString(), color = PitchXColors.PitchXTextSecondary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text(bowler.wickets.toString(), color = PitchXColors.PitchXVoltGreen, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text(bowler.economy, color = PitchXColors.PitchXTextSecondary, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
        }
    } ?: Text("No active bowler", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
}

@Composable
private fun ScoringOverflowMenu(onIntent: (ScoringIntent) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
            Text("⋮", color = Color(0xCCFFFFFF), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Retire Batter (Hurt / Out)") },
                onClick = { expanded = false; onIntent(ScoringIntent.PromptRetireBatter) }
            )
            DropdownMenuItem(
                text = { Text("Adjust Overs / Target") },
                onClick = { expanded = false; onIntent(ScoringIntent.PromptAdjustRules) }
            )
        }
    }
}
