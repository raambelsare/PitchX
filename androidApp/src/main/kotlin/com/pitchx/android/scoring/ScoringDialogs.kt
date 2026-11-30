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
            onIntent(ScoringIntent.DismissDialog)
        }
        is ScoringDialogState.RetireBatterPrompt -> {
            RetireBatterDialog(dialogState, onIntent)
        }
        is ScoringDialogState.AdjustRulesPrompt -> {
            AdjustRulesDialog(dialogState, onIntent)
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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

                LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(state.availableBowlers) { bowler ->
                        val isSelected = bowler.playerId == selectedBowler
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(
                                    if (isSelected) Color(0xFF2C3240) else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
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
                                    text = bowler.playerName,
                                    color = if (bowler.isEnabled) Color.White else Color.Gray,
                                    fontWeight = if (bowler.isEnabled) FontWeight.SemiBold else FontWeight.Normal
                                )
                                bowler.subtitle?.let {
                                    Text(it, fontSize = 11.sp, color = Color.Gray)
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
        mutableStateOf(state.availableBatters.firstOrNull()?.playerId ?: "")
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
