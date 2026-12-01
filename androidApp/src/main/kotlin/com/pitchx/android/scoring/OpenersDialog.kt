package com.pitchx.android.scoring

import androidx.compose.foundation.BorderStroke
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
import com.pitchx.android.ui.theme.PitchXColors

@Composable
fun SelectOpenersDialog(state: ScoringDialogState.SelectOpeners, onIntent: (ScoringIntent) -> Unit) {
    var strikerId by remember { mutableStateOf(state.availableBatters.getOrNull(0)?.playerId ?: "") }
    var nonStrikerId by remember { mutableStateOf(state.availableBatters.getOrNull(1)?.playerId ?: "") }
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
            border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
            shape = RoundedCornerShape(24.dp)
        ) {
            SelectOpenersBody(
                innings = state.inningsNumber,
                batters = state.availableBatters,
                strikerId = strikerId,
                nonStrikerId = nonStrikerId,
                onSelectStriker = { strikerId = it },
                onSelectNonStriker = { nonStrikerId = it },
                onConfirm = { if (strikerId.isNotEmpty() && nonStrikerId.isNotEmpty() && strikerId != nonStrikerId) onIntent(ScoringIntent.SubmitOpeners(strikerId, nonStrikerId)) }
            )
        }
    }
}

@Composable
private fun SelectOpenersBody(
    innings: Int,
    batters: List<PlayerSelectionUiModel>,
    strikerId: String,
    nonStrikerId: String,
    onSelectStriker: (String) -> Unit,
    onSelectNonStriker: (String) -> Unit,
    onConfirm: () -> Unit
) {
    Column(modifier = Modifier.padding(20.dp)) {
        Text("Select Opening Batters (Innings $innings)", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PitchXColors.PitchXTextPrimary)
        Spacer(modifier = Modifier.height(14.dp))
        Text("Striker (Takes Strike):", color = PitchXColors.PitchXVoltGreen, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(6.dp))
        OpenerList(batters.filter { it.playerId != nonStrikerId }, strikerId, onSelectStriker)
        Spacer(modifier = Modifier.height(10.dp))
        Text("Non-Striker:", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(6.dp))
        OpenerList(batters.filter { it.playerId != strikerId }, nonStrikerId, onSelectNonStriker)
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onConfirm, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen)) {
            Text("Confirm Openers", color = Color.Black, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun OpenerList(items: List<PlayerSelectionUiModel>, selectedId: String, onSelect: (String) -> Unit) {
    LazyColumn(modifier = Modifier.height(115.dp)) {
        items(items) { batter ->
            val selected = batter.playerId == selectedId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .background(if (selected) PitchXColors.PitchXCardElevated else Color.Transparent, RoundedCornerShape(10.dp))
                    .clickable { onSelect(batter.playerId) }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = selected, onClick = { onSelect(batter.playerId) })
                Spacer(modifier = Modifier.width(8.dp))
                Text(batter.playerName, color = PitchXColors.PitchXTextPrimary)
            }
        }
    }
}
