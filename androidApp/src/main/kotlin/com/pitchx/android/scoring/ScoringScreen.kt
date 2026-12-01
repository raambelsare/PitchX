package com.pitchx.android.scoring

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.LocalPitchXHapticsEnabled
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.shared.domain.model.scoring.WicketType

@Composable
fun ScoringScreen(
    uiState: ScoringUiState,
    onIntent: (ScoringIntent) -> Unit,
    modifier: Modifier = Modifier,
    onOpenScorecard: () -> Unit = {}
) {
    Box(modifier = modifier.fillMaxSize().background(PitchXColors.PitchXOledBlack).systemBarsPadding()) {
        if (uiState.isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = PitchXColors.PitchXVoltGreen)
        } else {
            ScoringMainColumn(uiState, onIntent, onOpenScorecard)
        }
        ScoringDialogHost(dialogState = uiState.pendingDialog, onIntent = onIntent)
        uiState.errorMessage?.let { msg ->
            ScoringErrorSnackbar(msg, onDismiss = { onIntent(ScoringIntent.DismissError) }, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun ScoringMainColumn(uiState: ScoringUiState, onIntent: (ScoringIntent) -> Unit, onOpenScorecard: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
        ScoreboardHeader(uiState, onIntent, onOpenScorecard)
        BattersAndBowlerSection(uiState)
        CurrentOverStrip(uiState)
        ScoringKeypad(isEnabled = uiState.isKeypadEnabled, canUndo = uiState.canUndo, onIntent = onIntent)
    }
}

@Composable
private fun ScoringErrorSnackbar(message: String, onDismiss: () -> Unit, modifier: Modifier) {
    Snackbar(
        modifier = modifier.padding(16.dp),
        action = { TextButton(onClick = onDismiss) { Text("DISMISS", color = PitchXColors.PitchXVoltGreen, fontWeight = FontWeight.Bold) } },
        containerColor = PitchXColors.PitchXCardSurface,
        contentColor = PitchXColors.PitchXAccentRed
    ) { Text(message, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun CurrentOverStrip(uiState: ScoringUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("THIS OVER:", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
            if (uiState.currentOverBalls.isEmpty()) {
                Text("Yet to begin", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
            } else {
                OverBallsRow(uiState.currentOverBalls)
            }
        }
    }
}

@Composable
private fun OverBallsRow(balls: List<BallSummaryUiModel>) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        balls.forEach { ball ->
            val bg = when {
                ball.isWicket -> PitchXColors.PitchXAccentRed
                ball.isBoundary -> PitchXColors.PitchXVoltGreen
                ball.isExtra -> PitchXColors.PitchXWarningAmber
                else -> PitchXColors.PitchXCardElevated
            }
            val txtColor = when {
                ball.isBoundary -> Color.Black
                ball.isWicket || ball.isExtra -> Color.White
                else -> PitchXColors.PitchXTextPrimary
            }
            Box(modifier = Modifier.size(28.dp).background(bg, CircleShape), contentAlignment = Alignment.Center) {
                Text(ball.displayLabel, color = txtColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 1, 2, 3).forEach { r ->
                KeypadButton("$r", modifier = Modifier.weight(1f), isEnabled = isEnabled) { onIntent(ScoringIntent.RecordRuns(r)) }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeypadButton("4", modifier = Modifier.weight(1f), isEnabled = isEnabled, textColor = PitchXColors.PitchXVoltGreen) { onIntent(ScoringIntent.RecordRuns(4)) }
            KeypadButton("6", modifier = Modifier.weight(1f), isEnabled = isEnabled, textColor = PitchXColors.PitchXVoltGreen) { onIntent(ScoringIntent.RecordRuns(6)) }
            KeypadButton("WIDE", modifier = Modifier.weight(1f), isEnabled = isEnabled, textColor = PitchXColors.PitchXWarningAmber) { onIntent(ScoringIntent.RecordWide) }
            KeypadButton("NO BALL", modifier = Modifier.weight(1f), isEnabled = isEnabled, textColor = PitchXColors.PitchXWarningAmber) { onIntent(ScoringIntent.RecordNoBall) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeypadButton("BYE/LB", modifier = Modifier.weight(1f), isEnabled = isEnabled) { onIntent(ScoringIntent.PromptCustomRuns(ExtraTypePrompt.BYE)) }
            KeypadButton("WICKET", modifier = Modifier.weight(1.5f), isEnabled = isEnabled, textColor = PitchXColors.PitchXAccentRed) { onIntent(ScoringIntent.PromptWicket(WicketType.BOWLED)) }
            KeypadButton("UNDO", modifier = Modifier.weight(1f), isEnabled = canUndo, textColor = if (PitchXColors.PitchXIsDark) Color(0xFF90CAF9) else Color(0xFF1D4ED8)) { onIntent(ScoringIntent.UndoLastAction) }
        }
    }
}

@Composable
fun KeypadButton(
    text: String,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    textColor: Color? = null,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalPitchXHapticsEnabled.current
    val resolvedColor = textColor ?: PitchXColors.PitchXTextPrimary
    Button(
        onClick = {
            if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = modifier.height(54.dp),
        enabled = isEnabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = PitchXColors.PitchXCardElevated,
            disabledContainerColor = PitchXColors.PitchXCardSurface
        ),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(16.dp)
    ) {
        Text(
            text = text,
            color = if (isEnabled) resolvedColor else PitchXColors.PitchXTextSecondary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
