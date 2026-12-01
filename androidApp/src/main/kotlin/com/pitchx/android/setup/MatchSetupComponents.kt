package com.pitchx.android.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.shared.domain.engine.MatchSetupValidationErrors
import com.pitchx.shared.domain.engine.TossWinnerSide
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.Player

@Composable
fun PresetSelectorSection(
    selectedPreset: MatchPreset,
    onSelectPreset: (MatchPreset) -> Unit
) {
    Text("Match Preset", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    Spacer(modifier = Modifier.height(8.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MatchPreset.entries.forEach { preset ->
            FilterChip(
                selected = selectedPreset == preset,
                onClick = { onSelectPreset(preset) },
                label = { Text(preset.displayName, fontSize = 12.sp) }
            )
        }
    }
}

@Composable
fun RulesEditorSection(
    draft: MatchSetupDraft,
    errors: MatchSetupValidationErrors,
    onIntent: (MatchSetupIntent) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberInputField("Overs", draft.maxOvers, errors.maxOversError, Modifier.weight(1f)) {
            onIntent(MatchSetupIntent.UpdateMaxOvers(it))
        }
        NumberInputField("Balls/Ov", draft.ballsPerOver, errors.ballsPerOverError, Modifier.weight(1f)) {
            onIntent(MatchSetupIntent.UpdateBallsPerOver(it))
        }
        NumberInputField("Max/Bowler", draft.maxOversPerBowler, errors.maxOversPerBowlerError, Modifier.weight(1f)) {
            onIntent(MatchSetupIntent.UpdateMaxOversPerBowler(it))
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
    LocalRulesToggleSection(draft, onIntent)
}

@Composable
private fun LocalRulesToggleSection(draft: MatchSetupDraft, onIntent: (MatchSetupIntent) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(
            selected = draft.allowLastManStanding,
            onClick = { onIntent(MatchSetupIntent.ToggleLastManStanding(!draft.allowLastManStanding)) },
            label = { Text("Last Man", fontSize = 11.sp) }
        )
        FilterChip(
            selected = draft.rebowlWide,
            onClick = { onIntent(MatchSetupIntent.ToggleRebowlWide(!draft.rebowlWide)) },
            label = { Text("Rebowl Wd", fontSize = 11.sp) }
        )
        FilterChip(
            selected = draft.rebowlNoBall,
            onClick = { onIntent(MatchSetupIntent.ToggleRebowlNoBall(!draft.rebowlNoBall)) },
            label = { Text("Rebowl Nb", fontSize = 11.sp) }
        )
    }
    NumberInputField("Runs Deducted on Wicket", draft.runsDeductedOnWicket, null, Modifier.fillMaxWidth()) {
        onIntent(MatchSetupIntent.UpdateRunsDeductedOnWicket(it))
    }
}

@Composable
private fun NumberInputField(
    label: String,
    value: String,
    error: String?,
    modifier: Modifier,
    onValueChange: (String) -> Unit
) {
    Column(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(it.filter(Char::isDigit)) },
            label = { Text(label, fontSize = 12.sp) },
            isError = error != null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        error?.let { Text(it, color = PitchXColors.PitchXAccentRed, fontSize = 11.sp) }
    }
}

@Composable
fun TeamSquadEditor(
    teamLabel: String,
    isTeamA: Boolean,
    teamName: String,
    teamNameError: String?,
    players: List<String>,
    squadError: String?,
    existingPlayers: List<Player>,
    onIntent: (MatchSetupIntent) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            OutlinedTextField(
                value = teamName,
                onValueChange = {
                    val intent = if (isTeamA) MatchSetupIntent.UpdateTeamAName(it) else MatchSetupIntent.UpdateTeamBName(it)
                    onIntent(intent)
                },
                label = { Text("$teamLabel Name") },
                isError = teamNameError != null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            teamNameError?.let { Text(it, color = PitchXColors.PitchXAccentRed, fontSize = 12.sp) }
            Spacer(modifier = Modifier.height(10.dp))
            SquadPlayersList(teamLabel, isTeamA, players, squadError, existingPlayers, onIntent)
        }
    }
}

@Composable
private fun SquadPlayersList(
    teamLabel: String,
    isTeamA: Boolean,
    players: List<String>,
    squadError: String?,
    existingPlayers: List<Player>,
    onIntent: (MatchSetupIntent) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("$teamLabel Players (${players.size})", color = PitchXColors.PitchXTextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        TextButton(onClick = { onIntent(MatchSetupIntent.AddPlayerSlot(isTeamA)) }) {
            Text("+ Add", color = PitchXColors.PitchXNeonGreen, fontWeight = FontWeight.Bold)
        }
    }
    squadError?.let { Text(it, color = PitchXColors.PitchXAccentRed, fontSize = 12.sp) }
    players.forEachIndexed { idx, playerName ->
        PlayerRowInput(isTeamA, idx, playerName, players.size > 2, existingPlayers, onIntent)
    }
}

@Composable
private fun PlayerRowInput(
    isTeamA: Boolean,
    index: Int,
    value: String,
    canRemove: Boolean,
    existingPlayers: List<Player>,
    onIntent: (MatchSetupIntent) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = value,
            onValueChange = { onIntent(MatchSetupIntent.UpdatePlayerName(isTeamA, index, it)) },
            label = { Text("Player ${index + 1}", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        if (canRemove) {
            TextButton(onClick = { onIntent(MatchSetupIntent.RemovePlayerSlot(isTeamA, index)) }) {
                Text("×", color = PitchXColors.PitchXAccentRed, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    val suggestions = existingPlayers.filter {
        value.isNotBlank() && it.name.contains(value.trim(), ignoreCase = true) && !it.name.equals(value.trim(), ignoreCase = true)
    }.take(3)
    if (suggestions.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            suggestions.forEach { s ->
                SuggestionChip(
                    onClick = { onIntent(MatchSetupIntent.UpdatePlayerName(isTeamA, index, s.name)) },
                    label = { Text(s.name, fontSize = 11.sp) }
                )
            }
        }
    }
}

@Composable
fun TossSelectorSection(
    draft: MatchSetupDraft,
    tossError: String?,
    onIntent: (MatchSetupIntent) -> Unit
) {
    Text("Toss", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    tossError?.let { Text(it, color = PitchXColors.PitchXAccentRed, fontSize = 12.sp) }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = draft.tossWinnerSide == TossWinnerSide.TEAM_A,
            onClick = { onIntent(MatchSetupIntent.SelectTossWinner(TossWinnerSide.TEAM_A)) },
            label = { Text(draft.teamAName.ifBlank { "Team A" }) }
        )
        FilterChip(
            selected = draft.tossWinnerSide == TossWinnerSide.TEAM_B,
            onClick = { onIntent(MatchSetupIntent.SelectTossWinner(TossWinnerSide.TEAM_B)) },
            label = { Text(draft.teamBName.ifBlank { "Team B" }) }
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = draft.electedToBat, onClick = { onIntent(MatchSetupIntent.SelectTossDecision(true)) }, label = { Text("Elected to Bat") })
        FilterChip(selected = !draft.electedToBat, onClick = { onIntent(MatchSetupIntent.SelectTossDecision(false)) }, label = { Text("Elected to Bowl") })
    }
}
