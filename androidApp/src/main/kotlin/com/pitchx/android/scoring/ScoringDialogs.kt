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
fun ScoringDialogHost(dialogState: ScoringDialogState, onIntent: (ScoringIntent) -> Unit) {
    when (dialogState) {
        ScoringDialogState.None -> Unit
        is ScoringDialogState.SelectOpeners -> SelectOpenersDialog(dialogState, onIntent)
        is ScoringDialogState.SelectBowler -> SelectBowlerDialog(dialogState, onIntent)
        is ScoringDialogState.SelectNewBatter -> SelectNewBatterDialog(dialogState, onIntent)
        is ScoringDialogState.DismissalDetailsPrompt -> DismissalPromptDialog(dialogState, onIntent)
        is ScoringDialogState.CustomExtrasPrompt -> onIntent(ScoringIntent.DismissDialog)
        is ScoringDialogState.RetireBatterPrompt -> RetireBatterDialog(dialogState, onIntent)
        is ScoringDialogState.AdjustRulesPrompt -> AdjustRulesDialog(dialogState, onIntent)
    }
}

@Composable
fun SelectBowlerDialog(state: ScoringDialogState.SelectBowler, onIntent: (ScoringIntent) -> Unit) {
    var selectedId by remember { mutableStateOf(state.availableBowlers.firstOrNull { it.isEnabled }?.playerId ?: "") }
    PlayerSelectionDialog(
        title = "Select Bowler for Next Over",
        subtitle = null,
        items = state.availableBowlers,
        selectedId = selectedId,
        confirmLabel = "Confirm Bowler",
        canUndoLastBall = state.canUndoLastBall,
        onSelect = { selectedId = it },
        onConfirm = { if (selectedId.isNotEmpty()) onIntent(ScoringIntent.SubmitBowlerSelection(selectedId)) },
        onUndo = { onIntent(ScoringIntent.UndoLastAction) }
    )
}

@Composable
fun SelectNewBatterDialog(state: ScoringDialogState.SelectNewBatter, onIntent: (ScoringIntent) -> Unit) {
    var selectedId by remember { mutableStateOf(state.availableBatters.firstOrNull()?.playerId ?: "") }
    PlayerSelectionDialog(
        title = "New Batter Required",
        subtitle = "Taking crease at: ${state.targetEndLabel}",
        items = state.availableBatters,
        selectedId = selectedId,
        confirmLabel = "Confirm Batter",
        canUndoLastBall = state.canUndoLastBall,
        onSelect = { selectedId = it },
        onConfirm = { if (selectedId.isNotEmpty()) onIntent(ScoringIntent.SubmitNewBatter(selectedId)) },
        onUndo = { onIntent(ScoringIntent.UndoLastAction) }
    )
}

@Composable
private fun PlayerSelectionDialog(
    title: String,
    subtitle: String?,
    items: List<PlayerSelectionUiModel>,
    selectedId: String,
    confirmLabel: String,
    canUndoLastBall: Boolean,
    onSelect: (String) -> Unit,
    onConfirm: () -> Unit,
    onUndo: () -> Unit
) {
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
            border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PitchXColors.PitchXTextPrimary)
                subtitle?.let { Text(it, fontSize = 14.sp, color = PitchXColors.PitchXVoltGreen, fontWeight = FontWeight.SemiBold) }
                Spacer(modifier = Modifier.height(14.dp))
                PickerItemsList(items, selectedId, onSelect)
                Spacer(modifier = Modifier.height(14.dp))
                PickerActions(confirmLabel, canUndoLastBall, onConfirm, onUndo)
            }
        }
    }
}

@Composable
private fun PickerItemsList(items: List<PlayerSelectionUiModel>, selectedId: String, onSelect: (String) -> Unit) {
    LazyColumn(modifier = Modifier.height(220.dp)) {
        items(items) { item ->
            val selected = item.playerId == selectedId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .background(if (selected) PitchXColors.PitchXCardElevated else Color.Transparent, RoundedCornerShape(10.dp))
                    .clickable(enabled = item.isEnabled) { onSelect(item.playerId) }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = selected, onClick = { onSelect(item.playerId) }, enabled = item.isEnabled)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(item.playerName, color = if (item.isEnabled) PitchXColors.PitchXTextPrimary else PitchXColors.PitchXTextSecondary, fontWeight = if (item.isEnabled) FontWeight.SemiBold else FontWeight.Normal)
                    item.subtitle?.let { Text(it, fontSize = 11.sp, color = PitchXColors.PitchXTextSecondary) }
                }
            }
        }
    }
}

@Composable
private fun PickerActions(confirmLabel: String, canUndo: Boolean, onConfirm: () -> Unit, onUndo: () -> Unit) {
    Button(onClick = onConfirm, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen)) {
        Text(confirmLabel, color = Color.Black, fontWeight = FontWeight.Bold)
    }
    if (canUndo) {
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onUndo, modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, PitchXColors.PitchXAccentRed)) {
            Text("Undo Last Ball", color = PitchXColors.PitchXAccentRed, fontWeight = FontWeight.SemiBold)
        }
    }
}
