package com.pitchx.android.scoring

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pitchx.shared.domain.model.scoring.PitchEnd
import com.pitchx.shared.domain.model.scoring.WicketType

@Composable
fun DismissalPromptDialog(
    state: ScoringDialogState.DismissalDetailsPrompt,
    onIntent: (ScoringIntent) -> Unit
) {
    var dismissedBatterId by remember { mutableStateOf(state.strikerId) }
    var brokenEnd by remember { mutableStateOf(PitchEnd.STRIKER_END) }
    var runsRan by remember { mutableStateOf(0) }
    var assistedById by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = { onIntent(ScoringIntent.DismissDialog) }) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E222A)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Wicket Details: ${state.outcomeType.name}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(16.dp))

                if (state.outcomeType == WicketType.RUN_OUT) {
                    Text("Dismissed Batter:", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = dismissedBatterId == state.strikerId,
                            onClick = { dismissedBatterId = state.strikerId },
                            label = { Text("Striker (${state.strikerName})") }
                        )
                        FilterChip(
                            selected = dismissedBatterId == state.nonStrikerId,
                            onClick = { dismissedBatterId = state.nonStrikerId },
                            label = { Text("Non-Striker (${state.nonStrikerName})") }
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Broken End:", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = brokenEnd == PitchEnd.STRIKER_END,
                            onClick = { brokenEnd = PitchEnd.STRIKER_END },
                            label = { Text("Striker's End") }
                        )
                        FilterChip(
                            selected = brokenEnd == PitchEnd.NON_STRIKER_END,
                            onClick = { brokenEnd = PitchEnd.NON_STRIKER_END },
                            label = { Text("Bowler's End") }
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Completed Physical Runs: $runsRan", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (0..3).forEach { r ->
                            FilterChip(
                                selected = runsRan == r,
                                onClick = { runsRan = r },
                                label = { Text(r.toString()) }
                            )
                        }
                    }
                } else {
                    Text("Batter Out: ${state.strikerName}", color = Color(0xFF00E676), fontWeight = FontWeight.SemiBold)
                }

                Spacer(modifier = Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onIntent(ScoringIntent.DismissDialog) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel", color = Color.White)
                    }
                    Button(
                        onClick = {
                            val end = if (state.outcomeType == WicketType.RUN_OUT) brokenEnd else PitchEnd.STRIKER_END
                            onIntent(
                                ScoringIntent.SubmitDismissal(
                                    type = state.outcomeType,
                                    dismissedBatterId = dismissedBatterId,
                                    dismissedAtEnd = end,
                                    runsRan = runsRan,
                                    assistedById = assistedById
                                )
                            )
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                    ) {
                        Text("Confirm Wicket", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
