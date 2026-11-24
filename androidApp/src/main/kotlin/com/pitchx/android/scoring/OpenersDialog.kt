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
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
