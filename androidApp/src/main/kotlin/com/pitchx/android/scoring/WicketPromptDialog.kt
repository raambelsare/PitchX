package com.pitchx.android.scoring

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.shared.domain.model.scoring.PitchEnd
import com.pitchx.shared.domain.model.scoring.WicketType

@Composable
fun DismissalPromptDialog(state: ScoringDialogState.DismissalDetailsPrompt, onIntent: (ScoringIntent) -> Unit) {
    var dismissedBatterId by remember { mutableStateOf(state.strikerId) }
    var brokenEnd by remember { mutableStateOf(PitchEnd.STRIKER_END) }
    var runsRan by remember { mutableStateOf(0) }
    Dialog(onDismissRequest = { onIntent(ScoringIntent.DismissDialog) }) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
            border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Wicket Details: ${state.outcomeType.name}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PitchXColors.PitchXTextPrimary)
                Spacer(modifier = Modifier.height(14.dp))
                if (state.outcomeType == WicketType.RUN_OUT) {
                    RunOutFields(state, dismissedBatterId, brokenEnd, runsRan, { dismissedBatterId = it }, { brokenEnd = it }, { runsRan = it })
                } else {
                    Text("Batter Out: ${state.strikerName}", color = PitchXColors.PitchXVoltGreen, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(18.dp))
                DismissalActionButtons(onDismiss = { onIntent(ScoringIntent.DismissDialog) }) {
                    val end = if (state.outcomeType == WicketType.RUN_OUT) brokenEnd else PitchEnd.STRIKER_END
                    onIntent(ScoringIntent.SubmitDismissal(state.outcomeType, dismissedBatterId, end, runsRan, null))
                }
            }
        }
    }
}

@Composable
private fun RunOutFields(
    state: ScoringDialogState.DismissalDetailsPrompt,
    dismissedBatterId: String,
    brokenEnd: PitchEnd,
    runsRan: Int,
    onSelectBatter: (String) -> Unit,
    onSelectEnd: (PitchEnd) -> Unit,
    onSelectRuns: (Int) -> Unit
) {
    Text("Dismissed Batter:", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.SemiBold)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = dismissedBatterId == state.strikerId, onClick = { onSelectBatter(state.strikerId) }, label = { Text("Striker (${state.strikerName})") })
        FilterChip(selected = dismissedBatterId == state.nonStrikerId, onClick = { onSelectBatter(state.nonStrikerId) }, label = { Text("Non-Striker (${state.nonStrikerName})") })
    }
    Spacer(modifier = Modifier.height(10.dp))
    Text("Broken End:", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.SemiBold)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = brokenEnd == PitchEnd.STRIKER_END, onClick = { onSelectEnd(PitchEnd.STRIKER_END) }, label = { Text("Striker's End") })
        FilterChip(selected = brokenEnd == PitchEnd.NON_STRIKER_END, onClick = { onSelectEnd(PitchEnd.NON_STRIKER_END) }, label = { Text("Bowler's End") })
    }
    Spacer(modifier = Modifier.height(10.dp))
    Text("Completed Physical Runs: $runsRan", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (0..3).forEach { r -> FilterChip(selected = runsRan == r, onClick = { onSelectRuns(r) }, label = { Text(r.toString()) }) }
    }
}

@Composable
private fun DismissalActionButtons(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
            Text("Cancel", color = PitchXColors.PitchXTextPrimary)
        }
        Button(onClick = onConfirm, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen)) {
            Text("Confirm Wicket", color = Color.Black, fontWeight = FontWeight.Bold)
        }
    }
}
