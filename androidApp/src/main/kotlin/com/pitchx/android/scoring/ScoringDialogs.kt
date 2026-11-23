package com.pitchx.android.scoring

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
fun ScoringDialogHost(
    dialogState: ScoringDialogState,
    onIntent: (ScoringIntent) -> Unit
) {
    when (dialogState) {
        ScoringDialogState.None -> Unit
        is ScoringDialogState.SelectOpeners -> {
            SelectOpenersDialog(dialogState, onIntent)
        }
        is ScoringDialogState.SelectBowler -> {
            SelectBowlerDialog(dialogState, onIntent)
        }
        is ScoringDialogState.SelectNewBatter -> {
            SelectNewBatterDialog(dialogState, onIntent)
        }
        is ScoringDialogState.DismissalDetailsPrompt -> {
            DismissalPromptDialog(dialogState, onIntent)
        }
        is ScoringDialogState.CustomExtrasPrompt -> {
            // Can be extended for complex extras; dismiss on click for vertical slice
            onIntent(ScoringIntent.DismissDialog)
        }
    }
}

@Composable
fun SelectOpenersDialog(
    state: ScoringDialogState.SelectOpeners,
    onIntent: (ScoringIntent) -> Unit
) {
    var strikerId by remember { mutableStateOf(state.availableBatters.getOrNull(0)?.playerId ?: "") }
    var nonStrikerId by remember { mutableStateOf(state.availableBatters.getOrNull(1)?.playerId ?: "") }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E222A)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Select Opening Batters (Innings ${state.inningsNumber})",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(16.dp))

                Text("Striker (Takes Strike):", color = Color(0xFF00E676), fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(120.dp)) {
                    items(state.availableBatters.filter { it.playerId != nonStrikerId }) { batter ->
                        val isSelected = batter.playerId == strikerId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(if (isSelected) Color(0xFF2C3240) else Color.Transparent, RoundedCornerShape(8.dp))
                                .clickable { strikerId = batter.playerId }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = isSelected, onClick = { strikerId = batter.playerId })
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(batter.playerName, color = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Non-Striker:", color = Color.White, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(120.dp)) {
                    items(state.availableBatters.filter { it.playerId != strikerId }) { batter ->
                        val isSelected = batter.playerId == nonStrikerId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(if (isSelected) Color(0xFF2C3240) else Color.Transparent, RoundedCornerShape(8.dp))
                                .clickable { nonStrikerId = batter.playerId }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = isSelected, onClick = { nonStrikerId = batter.playerId })
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(batter.playerName, color = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (strikerId.isNotEmpty() && nonStrikerId.isNotEmpty() && strikerId != nonStrikerId) {
                            onIntent(ScoringIntent.SubmitOpeners(strikerId, nonStrikerId))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                ) {
                    Text("Confirm Openers", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SelectBowlerDialog(
    state: ScoringDialogState.SelectBowler,
    onIntent: (ScoringIntent) -> Unit
) {
    var selectedBowler by remember {
        mutableStateOf(state.availableBowlers.firstOrNull { it.isEnabled }?.playerId ?: "")
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E222A)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Select Bowler for Next Over",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(16.dp))

                LazyColumn(modifier = Modifier.height(240.dp)) {
                    items(state.availableBowlers) { bowler ->
                        val isSelected = bowler.playerId == selectedBowler
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(if (isSelected) Color(0xFF2C3240) else Color.Transparent, RoundedCornerShape(8.dp))
                                .clickable(enabled = bowler.isEnabled) { selectedBowler = bowler.playerId }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedBowler = bowler.playerId },
                                enabled = bowler.isEnabled
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    bowler.playerName,
                                    color = if (bowler.isEnabled) Color.White else Color.Gray,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                                if (bowler.subtitle != null) {
                                    Text(bowler.subtitle, color = Color(0xFFFF5252), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (selectedBowler.isNotEmpty()) {
                            onIntent(ScoringIntent.SubmitBowlerSelection(selectedBowler))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = selectedBowler.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                ) {
                    Text("Confirm Bowler", color = Color.Black, fontWeight = FontWeight.Bold)
                }

                if (state.canUndoLastBall) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onIntent(ScoringIntent.UndoLastAction) },
                        modifier = Modifier.fillMaxWidth(),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF5252))
                    ) {
                        Text("Undo Last Ball", color = Color(0xFFFF5252), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun SelectNewBatterDialog(
    state: ScoringDialogState.SelectNewBatter,
    onIntent: (ScoringIntent) -> Unit
) {
    var selectedBatter by remember {
        mutableStateOf(state.availableBatters.firstOrNull { it.isEnabled }?.playerId ?: "")
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E222A)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "New Batter Required",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Taking crease at: ${state.targetEndLabel}",
                    fontSize = 14.sp,
                    color = Color(0xFF00E676),
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(16.dp))

                LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(state.availableBatters) { batter ->
                        val isSelected = batter.playerId == selectedBatter
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(if (isSelected) Color(0xFF2C3240) else Color.Transparent, RoundedCornerShape(8.dp))
                                .clickable { selectedBatter = batter.playerId }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = isSelected, onClick = { selectedBatter = batter.playerId })
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(batter.playerName, color = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (selectedBatter.isNotEmpty()) {
                            onIntent(ScoringIntent.SubmitNewBatter(selectedBatter))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = selectedBatter.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                ) {
                    Text("Confirm Batter", color = Color.Black, fontWeight = FontWeight.Bold)
                }

                if (state.canUndoLastBall) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onIntent(ScoringIntent.UndoLastAction) },
                        modifier = Modifier.fillMaxWidth(),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF5252))
                    ) {
                        Text("Undo Last Ball", color = Color(0xFFFF5252), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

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
            modifier = Modifier.fillMaxWidth().padding(16.dp),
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
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
