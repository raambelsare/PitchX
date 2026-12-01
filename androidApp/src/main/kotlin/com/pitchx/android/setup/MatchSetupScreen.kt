package com.pitchx.android.setup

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchSetupScreen(
    uiState: MatchSetupUiState,
    onIntent: (MatchSetupIntent) -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = PitchXColors.PitchXDarkBg,
        topBar = {
            TopAppBar(
                title = { Text("New Match Setup", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("←", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXOledBlack)
            )
        }
    ) { padding ->
        MatchSetupFormBody(uiState, onIntent, Modifier.padding(padding))
    }
}

@Composable
private fun MatchSetupFormBody(
    uiState: MatchSetupUiState,
    onIntent: (MatchSetupIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    val draft = uiState.draft
    val errors = uiState.errors
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PresetSelectorSection(draft.preset) { onIntent(MatchSetupIntent.SelectPreset(it)) }
        RulesEditorSection(draft, errors, onIntent)
        TeamSquadEditor(
            "Team A", true, draft.teamAName, errors.teamANameError,
            draft.teamAPlayers, errors.teamASquadError, uiState.existingPlayers, onIntent
        )
        TeamSquadEditor(
            "Team B", false, draft.teamBName, errors.teamBNameError,
            draft.teamBPlayers, errors.teamBSquadError, uiState.existingPlayers, onIntent
        )
        TossSelectorSection(draft, errors.tossWinnerError, onIntent)
        uiState.submissionError?.let {
            Text(it, color = PitchXColors.PitchXAccentRed, fontWeight = FontWeight.SemiBold)
        }
        Button(
            onClick = { onIntent(MatchSetupIntent.SubmitMatch) },
            enabled = !uiState.isSubmitting,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen)
        ) {
            Text("Start Match", color = Color.Black, fontWeight = FontWeight.ExtraBold)
        }
    }
}
