package com.pitchx.android.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.social.CricHeroesImportPreview

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CareerStatsUploadSheet(
    draft: StatDraftState,
    onSelectFormat: (MatchPreset) -> Unit,
    onUpdateDraft: ((StatDraftState) -> StatDraftState) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = PitchXColors.PitchXCardSurface) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Upload Career Stats", color = PitchXColors.PitchXTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            FormatChipBar(draft.format, onSelectFormat)
            StatDraftFieldsGrid(draft, onUpdateDraft)
            Button(
                onClick = onSave,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Save Career Stats", color = Color.Black, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FormatChipBar(selected: MatchPreset, onSelect: (MatchPreset) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(MatchPreset.LEATHER, MatchPreset.TENNIS, MatchPreset.BOX).forEach { fmt ->
            FilterChip(
                selected = selected == fmt,
                onClick = { onSelect(fmt) },
                label = { Text(fmt.displayName) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PitchXColors.PitchXVoltGreen, selectedLabelColor = Color.Black)
            )
        }
    }
}

@Composable
private fun StatDraftFieldsGrid(draft: StatDraftState, onUpdate: ((StatDraftState) -> StatDraftState) -> Unit) {
    StatFieldPair("Matches", draft.matches, { v -> onUpdate { it.copy(matches = v) } }, "Innings", draft.innings, { v -> onUpdate { it.copy(innings = v) } })
    StatFieldPair("Runs Scored", draft.runs, { v -> onUpdate { it.copy(runs = v) } }, "High Score", draft.highScore, { v -> onUpdate { it.copy(highScore = v) } })
    StatFieldPair("50s", draft.fifties, { v -> onUpdate { it.copy(fifties = v) } }, "100s", draft.hundreds, { v -> onUpdate { it.copy(hundreds = v) } })
    StatFieldPair("4s", draft.fours, { v -> onUpdate { it.copy(fours = v) } }, "6s", draft.sixes, { v -> onUpdate { it.copy(sixes = v) } })
    StatFieldPair("Wickets", draft.wickets, { v -> onUpdate { it.copy(wickets = v) } }, "Best Bowling", draft.bestBowling, { v -> onUpdate { it.copy(bestBowling = v) } })
    StatFieldPair("Economy", draft.economy, { v -> onUpdate { it.copy(economy = v) } }, "Catches", draft.catches, { v -> onUpdate { it.copy(catches = v) } })
}

@Composable
private fun StatFieldPair(
    l1: String, v1: String, c1: (String) -> Unit,
    l2: String, v2: String, c2: (String) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = v1, onValueChange = c1, label = { Text(l1, fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(value = v2, onValueChange = c2, label = { Text(l2, fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CricHeroesImportSheet(
    rawText: String,
    draft: StatDraftState,
    preview: CricHeroesImportPreview?,
    statusMessage: String?,
    onRawChange: (String) -> Unit,
    onDraftChange: ((StatDraftState) -> StatDraftState) -> Unit,
    onParsePreview: () -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = PitchXColors.PitchXCardSurface) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Import from CricHeroes", color = PitchXColors.PitchXTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Paste JSON/CSV export or quick-enter totals below.", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
            OutlinedTextField(value = rawText, onValueChange = onRawChange, label = { Text("JSON or CSV export (optional)") }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth())
            if (rawText.isBlank()) StatDraftFieldsGrid(draft, onDraftChange)
            statusMessage?.let { Text(it, color = PitchXColors.PitchXAccentRed, fontSize = 12.sp) }
            preview?.let { CricHeroesPreviewCard(it, onConfirmImport) }
            Button(
                onClick = onParsePreview,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (preview == null) PitchXColors.PitchXVoltGreen else PitchXColors.PitchXCardElevated),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Parse & Preview Import", color = if (preview == null) Color.Black else PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CricHeroesPreviewCard(preview: CricHeroesImportPreview, onConfirm: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardElevated),
        border = BorderStroke(1.dp, PitchXColors.PitchXVoltGreen),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("IMPORT PREVIEW", color = PitchXColors.PitchXVoltGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            preview.records.forEach { r ->
                Text("${r.format?.displayName ?: "All"}: ${r.matches} Mat, ${r.runsScored} Runs, ${r.wicketsTaken} Wkts", color = PitchXColors.PitchXTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            if (preview.certificates.isNotEmpty()) {
                Text("${preview.certificates.size} milestone certificate(s) detected", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
            }
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen),
                modifier = Modifier.fillMaxWidth().height(44.dp)
            ) { Text("Confirm Import", color = Color.Black, fontWeight = FontWeight.Bold) }
        }
    }
}
