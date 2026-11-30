package com.pitchx.android.scoring

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pitchx.android.ui.theme.PitchXColors

@Composable
fun RetireBatterDialog(
    state: ScoringDialogState.RetireBatterPrompt,
    onIntent: (ScoringIntent) -> Unit
) {
    var selectedId by remember { mutableStateOf(state.strikerId) }
    var isOut by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = { onIntent(ScoringIntent.DismissDialog) }) {
        Card(colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Retire Batter", color = PitchXColors.PitchXTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = selectedId == state.strikerId, onClick = { selectedId = state.strikerId }, label = { Text(state.strikerName) })
                    if (state.nonStrikerId.isNotEmpty()) {
                        FilterChip(selected = selectedId == state.nonStrikerId, onClick = { selectedId = state.nonStrikerId }, label = { Text(state.nonStrikerName) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !isOut, onClick = { isOut = false }, label = { Text("Retired Hurt (Not Out)") })
                    FilterChip(selected = isOut, onClick = { isOut = true }, label = { Text("Retired Out") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onIntent(ScoringIntent.DismissDialog) }, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(
                        onClick = { onIntent(ScoringIntent.SubmitRetireBatter(selectedId, isOut)) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXNeonGreen)
                    ) { Text("Confirm", color = Color.Black, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun AdjustRulesDialog(
    state: ScoringDialogState.AdjustRulesPrompt,
    onIntent: (ScoringIntent) -> Unit
) {
    var oversText by remember { mutableStateOf(state.currentMaxOvers.toString()) }
    var targetText by remember { mutableStateOf(state.currentTargetRuns?.toString() ?: "") }

    Dialog(onDismissRequest = { onIntent(ScoringIntent.DismissDialog) }) {
        Card(colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Adjust Overs / Target", color = PitchXColors.PitchXTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = oversText,
                    onValueChange = { oversText = it.filter(Char::isDigit) },
                    label = { Text("Max Overs") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                if (state.currentTargetRuns != null) {
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it.filter(Char::isDigit) },
                        label = { Text("Revised Target Runs") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onIntent(ScoringIntent.DismissDialog) }, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(
                        onClick = {
                            onIntent(ScoringIntent.SubmitAdjustRules(oversText.toIntOrNull(), targetText.toIntOrNull(), "Rain / DLS"))
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXNeonGreen)
                    ) { Text("Apply", color = Color.Black, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
