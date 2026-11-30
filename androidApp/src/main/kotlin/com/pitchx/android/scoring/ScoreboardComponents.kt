package com.pitchx.android.scoring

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ScoreboardHeader(
    uiState: ScoringUiState,
    onIntent: (ScoringIntent) -> Unit,
    onOpenScorecard: () -> Unit = {}
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PitchXCardBg),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${uiState.battingTeamName.uppercase()} (Inn ${uiState.inningsNumber})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.LightGray
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (uiState.isFreeHitActive) {
                        Surface(
                            color = Color(0x3300E676),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, PitchXNeonGreen)
                        ) {
                            Text(
                                text = "FREE HIT",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                color = PitchXNeonGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    TextButton(onClick = onOpenScorecard, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                        Text("SCORECARD", color = PitchXNeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    ScoringOverflowMenu(onIntent)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${uiState.totalRuns}/${uiState.wicketsFallen}",
                        fontSize = 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "(${uiState.oversFormatted} ov)",
                        fontSize = 18.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text("CRR: ${uiState.runRate}", fontSize = 13.sp, color = Color.White)
                    if (uiState.targetRuns != null) {
                        Text(
                            text = "Target: ${uiState.targetRuns} (Req: ${uiState.requiredRunRate ?: "-"})",
                            fontSize = 13.sp,
                            color = PitchXNeonGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Completion Banner if innings/match is complete
            if (uiState.completionSummary != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1F2B22))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = uiState.completionSummary.title,
                            color = PitchXNeonGreen,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = uiState.completionSummary.resultDescription,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        if (uiState.inningsNumber == 1) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { onIntent(ScoringIntent.StartSecondInnings) },
                                colors = ButtonDefaults.buttonColors(containerColor = PitchXNeonGreen)
                            ) {
                                Text("Start 2nd Innings", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            if (uiState.completionSummary.isTie) {
                                Button(
                                    onClick = { onIntent(ScoringIntent.StartSuperOver) },
                                    colors = ButtonDefaults.buttonColors(containerColor = PitchXNeonGreen)
                                ) {
                                    Text("Start Super Over", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            OutlinedButton(onClick = onOpenScorecard) {
                                Text("View Full Scorecard", color = PitchXNeonGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BattersAndBowlerSection(uiState: ScoringUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PitchXCardBg),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header Row
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("BATTER", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2.5f))
                Text("R", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("B", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("4s", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("6s", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("SR", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
            }
            Spacer(modifier = Modifier.height(6.dp))

            // Striker
            uiState.striker?.let { striker ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "* ${striker.name}",
                        color = PitchXNeonGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(2.5f)
                    )
                    Text(striker.runs.toString(), color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(striker.balls.toString(), color = Color.LightGray, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(striker.fours.toString(), color = Color.LightGray, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(striker.sixes.toString(), color = Color.LightGray, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(striker.strikeRate, color = Color.LightGray, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Non-Striker
            uiState.nonStriker?.let { nonStriker ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "  ${nonStriker.name}",
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(2.5f)
                    )
                    Text(nonStriker.runs.toString(), color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(nonStriker.balls.toString(), color = Color.LightGray, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(nonStriker.fours.toString(), color = Color.LightGray, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(nonStriker.sixes.toString(), color = Color.LightGray, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(nonStriker.strikeRate, color = Color.LightGray, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
                }
            } ?: if (uiState.striker != null) {
                Text("  Last Man Standing (Single Batter)", color = Color.Gray, fontSize = 12.sp)
            } else Unit

            HorizontalDivider(color = Color(0xFF2C3240), modifier = Modifier.padding(vertical = 10.dp))

            // Bowler
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("BOWLER", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2.5f))
                Text("O", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("M", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("R", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("W", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("ECON", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
            }
            Spacer(modifier = Modifier.height(4.dp))
            uiState.currentBowler?.let { bowler ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(bowler.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(2.5f))
                    Text(bowler.overs, color = Color.LightGray, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(bowler.maidens.toString(), color = Color.LightGray, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(bowler.runsConceded.toString(), color = Color.LightGray, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(bowler.wickets.toString(), color = PitchXNeonGreen, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(bowler.economy, color = Color.LightGray, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
                }
            } ?: Text("No active bowler", color = Color.Gray, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ScoringOverflowMenu(onIntent: (ScoringIntent) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
            Text("⋮", color = Color.LightGray, fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
