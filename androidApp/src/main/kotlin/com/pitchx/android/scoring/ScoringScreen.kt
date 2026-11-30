package com.pitchx.android.scoring

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.shared.domain.model.scoring.WicketType

val PitchXDarkBg = PitchXColors.PitchXDarkBg
val PitchXCardBg = PitchXColors.PitchXCardBg
val PitchXNeonGreen = PitchXColors.PitchXNeonGreen
val PitchXAccentRed = PitchXColors.PitchXAccentRed
val PitchXKeypadBg = PitchXColors.PitchXKeypadBg

@Composable
fun ScoringScreen(
    uiState: ScoringUiState,
    onIntent: (ScoringIntent) -> Unit,
    modifier: Modifier = Modifier,
    onOpenScorecard: () -> Unit = {}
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
                ScoreboardHeader(uiState, onIntent, onOpenScorecard)
                BattersAndBowlerSection(uiState)
                CurrentOverStrip(uiState)
                ScoringKeypad(
                    isEnabled = uiState.isKeypadEnabled,
                    canUndo = uiState.canUndo,
                    onIntent = onIntent
                )
            }
        }

        ScoringDialogHost(
            dialogState = uiState.pendingDialog,
            onIntent = onIntent
        )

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
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeypadButton("0", modifier = Modifier.weight(1f), isEnabled = isEnabled) { onIntent(ScoringIntent.RecordRuns(0)) }
            KeypadButton("1", modifier = Modifier.weight(1f), isEnabled = isEnabled) { onIntent(ScoringIntent.RecordRuns(1)) }
            KeypadButton("2", modifier = Modifier.weight(1f), isEnabled = isEnabled) { onIntent(ScoringIntent.RecordRuns(2)) }
            KeypadButton("3", modifier = Modifier.weight(1f), isEnabled = isEnabled) { onIntent(ScoringIntent.RecordRuns(3)) }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeypadButton("4", modifier = Modifier.weight(1f), isEnabled = isEnabled, textColor = PitchXNeonGreen) { onIntent(ScoringIntent.RecordRuns(4)) }
            KeypadButton("6", modifier = Modifier.weight(1f), isEnabled = isEnabled, textColor = PitchXNeonGreen) { onIntent(ScoringIntent.RecordRuns(6)) }
            KeypadButton("WIDE", modifier = Modifier.weight(1f), isEnabled = isEnabled, textColor = Color(0xFFFFA000)) { onIntent(ScoringIntent.RecordWide) }
            KeypadButton("NO BALL", modifier = Modifier.weight(1f), isEnabled = isEnabled, textColor = Color(0xFFFFA000)) { onIntent(ScoringIntent.RecordNoBall) }
        }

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
