package com.pitchx.android.scoring

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.shared.domain.model.scoring.WicketType

val PitchXDarkBg = Color(0xFF0F1115)
val PitchXCardBg = Color(0xFF1A1D24)
val PitchXNeonGreen = Color(0xFF00E676)
val PitchXAccentRed = Color(0xFFFF5252)
val PitchXKeypadBg = Color(0xFF242933)

@Composable
fun ScoringScreen(
    uiState: ScoringUiState,
    onIntent: (ScoringIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PitchXDarkBg)
    ) {
        if (uiState.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = PitchXNeonGreen
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. Top Scoreboard Header
                ScoreboardHeader(uiState, onIntent)

                // 2. Batters & Bowler Summary Cards
                BattersAndBowlerSection(uiState)

                // 3. Current Over Strip
                CurrentOverStrip(uiState)

                // 4. Bottom Scoring Keypad
                ScoringKeypad(
                    isEnabled = uiState.isKeypadEnabled,
                    canUndo = uiState.canUndo,
                    onIntent = onIntent
                )
            }
        }

        // Dialog Host (Openers, Bowler, New Batter, Wickets)
        ScoringDialogHost(
            dialogState = uiState.pendingDialog,
            onIntent = onIntent
        )

        // Error Snackbar / Dialog
        if (uiState.errorMessage != null) {
            Snackbar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                action = {
                    TextButton(onClick = { onIntent(ScoringIntent.DismissError) }) {
                        Text("DISMISS", color = PitchXNeonGreen, fontWeight = FontWeight.Bold)
                    }
                },
                containerColor = Color(0xFF2C1E20),
                contentColor = PitchXAccentRed
            ) {
                Text(uiState.errorMessage, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun ScoreboardHeader(
    uiState: ScoringUiState,
    onIntent: (ScoringIntent) -> Unit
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
            }

            Divider(color = Color(0xFF2C3240), modifier = Modifier.padding(vertical = 10.dp))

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
fun CurrentOverStrip(uiState: ScoringUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PitchXCardBg),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "THIS OVER:",
                color = Color.LightGray,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(end = 8.dp)
            )

            if (uiState.currentOverBalls.isEmpty()) {
                Text("Yet to begin", color = Color.Gray, fontSize = 12.sp)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    uiState.currentOverBalls.forEach { ball ->
                        val bg = when {
                            ball.isWicket -> PitchXAccentRed
                            ball.isBoundary -> PitchXNeonGreen
                            ball.isExtra -> Color(0xFFFFA000)
                            else -> Color(0xFF2C3240)
                        }
                        val txtColor = when {
                            ball.isBoundary -> Color.Black
                            else -> Color.White
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(bg, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ball.displayLabel,
                                color = txtColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScoringKeypad(
    isEnabled: Boolean,
    canUndo: Boolean,
    onIntent: (ScoringIntent) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Row 1: 0, 1, 2, 3
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeypadButton("0", modifier = Modifier.weight(1f), isEnabled = isEnabled) { onIntent(ScoringIntent.RecordRuns(0)) }
            KeypadButton("1", modifier = Modifier.weight(1f), isEnabled = isEnabled) { onIntent(ScoringIntent.RecordRuns(1)) }
            KeypadButton("2", modifier = Modifier.weight(1f), isEnabled = isEnabled) { onIntent(ScoringIntent.RecordRuns(2)) }
            KeypadButton("3", modifier = Modifier.weight(1f), isEnabled = isEnabled) { onIntent(ScoringIntent.RecordRuns(3)) }
        }

        // Row 2: 4, 6, WIDE, NO-BALL
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeypadButton("4", modifier = Modifier.weight(1f), isEnabled = isEnabled, textColor = PitchXNeonGreen) { onIntent(ScoringIntent.RecordRuns(4)) }
            KeypadButton("6", modifier = Modifier.weight(1f), isEnabled = isEnabled, textColor = PitchXNeonGreen) { onIntent(ScoringIntent.RecordRuns(6)) }
            KeypadButton("WIDE", modifier = Modifier.weight(1f), isEnabled = isEnabled, textColor = Color(0xFFFFA000)) { onIntent(ScoringIntent.RecordWide) }
            KeypadButton("NO BALL", modifier = Modifier.weight(1f), isEnabled = isEnabled, textColor = Color(0xFFFFA000)) { onIntent(ScoringIntent.RecordNoBall) }
        }

        // Row 3: BYE, WICKET, UNDO
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeypadButton("BYE/LB", modifier = Modifier.weight(1f), isEnabled = isEnabled) {
                onIntent(ScoringIntent.PromptCustomRuns(ExtraTypePrompt.BYE))
            }
            KeypadButton("WICKET", modifier = Modifier.weight(1.5f), isEnabled = isEnabled, textColor = PitchXAccentRed) {
                onIntent(ScoringIntent.PromptWicket(WicketType.BOWLED))
            }
            KeypadButton("UNDO", modifier = Modifier.weight(1f), isEnabled = canUndo, textColor = Color(0xFF90CAF9)) {
                onIntent(ScoringIntent.UndoLastAction)
            }
        }
    }
}

@Composable
fun KeypadButton(
    text: String,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    textColor: Color = Color.White,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(54.dp),
        enabled = isEnabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = PitchXKeypadBg,
            disabledContainerColor = Color(0xFF181B22)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            text = text,
            color = if (isEnabled) textColor else Color.DarkGray,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
