package com.pitchx.android.tournament

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.android.ui.theme.PitchXIcons
import com.pitchx.shared.domain.model.tournament.Tournament

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentListScreen(
    uiState: TournamentListUiState,
    onCreateClick: () -> Unit,
    onTournamentClick: (String) -> Unit,
    onRequestDelete: (Tournament) -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = PitchXColors.PitchXDarkBg,
        topBar = {
            TopAppBar(
                title = { Text("Tournaments", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
                navigationIcon = { TextButton(onClick = onBack) { Text("←", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXCardBg)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateClick,
                containerColor = PitchXColors.PitchXVoltGreen,
                contentColor = Color.Black,
                shape = androidx.compose.foundation.shape.CircleShape,
                modifier = Modifier.padding(bottom = 80.dp)
            ) { Text("+", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (uiState) {
                TournamentListUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = PitchXColors.PitchXNeonGreen)
                TournamentListUiState.Empty -> EmptyTournaments(onCreateClick, Modifier.align(Alignment.Center))
                is TournamentListUiState.Content -> {
                    TournamentListBody(uiState.tournaments, onTournamentClick, onRequestDelete)
                    uiState.pendingDelete?.let { DeleteTournamentDialog(it.name, onConfirmDelete, onDismissDelete) }
                }
            }
        }
    }
}

@Composable
private fun EmptyTournaments(onCreateClick: () -> Unit, modifier: Modifier) {
    Column(modifier = modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(PitchXIcons.Trophy, contentDescription = null, tint = PitchXColors.PitchXNeonGreen, modifier = Modifier.size(44.dp))
        Spacer(Modifier.height(12.dp))
        Text("No tournaments yet", color = PitchXColors.PitchXTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onCreateClick, colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXNeonGreen), shape = RoundedCornerShape(14.dp), modifier = Modifier.height(48.dp)) {
            Text("Create Tournament", color = Color.Black, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TournamentListBody(list: List<Tournament>, onClick: (String) -> Unit, onDelete: (Tournament) -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(list, key = { it.id }) { t ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onClick(t.id) },
                colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
                border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
                shape = RoundedCornerShape(24.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t.name, color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("${t.format.name.replace('_', ' ')} • ${t.preset.displayName} • ${t.teams.size} teams", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
                    }
                    TextButton(onClick = { onDelete(t) }) { Text("Delete", color = PitchXColors.PitchXAccentRed, fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
private fun DeleteTournamentDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PitchXColors.PitchXCardBg,
        title = { Text("Delete Tournament?", color = PitchXColors.PitchXTextPrimary) },
        text = { Text("Delete \"$name\" and its fixtures?", color = PitchXColors.PitchXTextSecondary) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Delete", color = PitchXColors.PitchXAccentRed) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = PitchXColors.PitchXTextPrimary) } }
    )
}
