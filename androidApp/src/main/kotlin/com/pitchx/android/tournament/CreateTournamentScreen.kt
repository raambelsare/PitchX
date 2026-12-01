package com.pitchx.android.tournament

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.tournament.TournamentFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTournamentScreen(
    uiState: CreateTournamentUiState,
    onNameChange: (String) -> Unit,
    onFormatSelect: (TournamentFormat) -> Unit,
    onPresetSelect: (MatchPreset) -> Unit,
    onTeamChange: (Int, String) -> Unit,
    onAddTeam: () -> Unit,
    onRemoveTeam: (Int) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = PitchXColors.PitchXOledBlack,
        topBar = {
            TopAppBar(
                title = { Text("New Tournament", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
                navigationIcon = { TextButton(onClick = onBack) { Text("←", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXOledBlack)
            )
        }
    ) { padding ->
        CreateTournamentBody(uiState, onNameChange, onFormatSelect, onPresetSelect, onTeamChange, onAddTeam, onRemoveTeam, onSubmit, Modifier.fillMaxSize().padding(padding))
    }
}

@Composable
private fun CreateTournamentBody(
    uiState: CreateTournamentUiState,
    onNameChange: (String) -> Unit,
    onFormatSelect: (TournamentFormat) -> Unit,
    onPresetSelect: (MatchPreset) -> Unit,
    onTeamChange: (Int, String) -> Unit,
    onAddTeam: () -> Unit,
    onRemoveTeam: (Int) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(value = uiState.name, onValueChange = onNameChange, label = { Text("Tournament Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        FormatSelectorRow(uiState.format, onFormatSelect)
        PresetSelectorRow(uiState.preset, onPresetSelect)
        TeamSlotsSection(uiState.teams, onTeamChange, onAddTeam, onRemoveTeam)
        uiState.error?.let { Text(it, color = PitchXColors.PitchXAccentRed, fontSize = 13.sp) }
        Button(
            onClick = onSubmit,
            enabled = !uiState.isSubmitting,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text("Create & Generate Fixtures", color = Color.Black, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun FormatSelectorRow(selected: TournamentFormat, onSelect: (TournamentFormat) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TournamentFormat.entries.forEach { fmt ->
            FilterChip(
                selected = selected == fmt,
                onClick = { onSelect(fmt) },
                label = { Text(fmt.name.replace('_', ' ')) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PitchXColors.PitchXNeonGreen, selectedLabelColor = Color.Black)
            )
        }
    }
}

@Composable
private fun PresetSelectorRow(selected: MatchPreset, onSelect: (MatchPreset) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(MatchPreset.LEATHER, MatchPreset.TENNIS, MatchPreset.BOX).forEach { preset ->
            FilterChip(
                selected = selected == preset,
                onClick = { onSelect(preset) },
                label = { Text(preset.displayName) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PitchXColors.PitchXNeonGreen, selectedLabelColor = Color.Black)
            )
        }
    }
}

@Composable
private fun TeamSlotsSection(
    teams: List<String>,
    onTeamChange: (Int, String) -> Unit,
    onAddTeam: () -> Unit,
    onRemoveTeam: (Int) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Teams (${teams.size}/12)", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold)
        TextButton(onClick = onAddTeam, enabled = teams.size < 12) { Text("+ Add Team", color = PitchXColors.PitchXNeonGreen) }
    }
    teams.forEachIndexed { idx, team ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = team, onValueChange = { onTeamChange(idx, it) }, label = { Text("Team ${idx + 1}") }, singleLine = true, modifier = Modifier.weight(1f))
            if (teams.size > 2) {
                TextButton(onClick = { onRemoveTeam(idx) }) { Text("✕", color = PitchXColors.PitchXAccentRed) }
            }
        }
    }
}
