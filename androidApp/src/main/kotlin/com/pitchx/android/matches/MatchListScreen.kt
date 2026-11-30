package com.pitchx.android.matches

import androidx.compose.foundation.background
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
import com.pitchx.shared.domain.model.scoring.MatchStatus

@Composable
fun MatchListScreen(
    uiState: MatchListUiState,
    onCreateMatch: () -> Unit,
    onOpenMatch: (String, MatchStatus) -> Unit,
    onRequestDelete: (String, String) -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onRetry: () -> Unit
) {
    Scaffold(
        containerColor = PitchXColors.PitchXDarkBg,
        topBar = { MatchListTopBar(onCreateMatch) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateMatch,
                containerColor = PitchXColors.PitchXNeonGreen,
                contentColor = Color.Black
            ) { Text("+", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (uiState) {
                MatchListUiState.Loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = PitchXColors.PitchXNeonGreen
                )
                MatchListUiState.Empty -> MatchListEmptyState(onCreateMatch, Modifier.align(Alignment.Center))
                is MatchListUiState.Error -> MatchListErrorState(uiState.message, onRetry, Modifier.align(Alignment.Center))
                is MatchListUiState.Content -> {
                    MatchListContent(uiState.matches, onOpenMatch, onRequestDelete)
                    uiState.pendingDelete?.let {
                        DeleteMatchDialog(it.title, onConfirmDelete, onDismissDelete)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MatchListTopBar(onCreateMatch: () -> Unit) {
    TopAppBar(
        title = { Text("PitchX", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.ExtraBold) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXCardBg),
        actions = {
            TextButton(onClick = onCreateMatch) {
                Text("NEW MATCH", color = PitchXColors.PitchXNeonGreen, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun MatchListEmptyState(onCreateMatch: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("No matches yet", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Text("Tap New Match to set up teams, rules, and start scoring.", color = PitchXColors.PitchXTextSecondary)
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onCreateMatch,
            colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXNeonGreen)
        ) { Text("Create Match", color = Color.Black, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun MatchListErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(message, color = PitchXColors.PitchXAccentRed, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXKeypadBg)) {
            Text("Retry", color = PitchXColors.PitchXTextPrimary)
        }
    }
}

@Composable
private fun MatchListContent(
    matches: List<MatchSummaryUiModel>,
    onOpenMatch: (String, MatchStatus) -> Unit,
    onRequestDelete: (String, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(matches, key = { it.matchId }) { item ->
            MatchSummaryCard(item, { onOpenMatch(item.matchId, item.status) }, { onRequestDelete(item.matchId, item.title) })
        }
    }
}

@Composable
private fun MatchSummaryCard(
    item: MatchSummaryUiModel,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(item.status)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.formatLabel, color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
                    TextButton(onClick = onDeleteClick, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("Delete", color = PitchXColors.PitchXAccentRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(item.title, color = PitchXColors.PitchXTextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            item.scoreSummary?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Text(it, color = PitchXColors.PitchXNeonGreen, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("${item.actionLabel} →", color = PitchXColors.PitchXNeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StatusBadge(status: MatchStatus) {
    val (label, bgColor, txtColor) = when (status) {
        MatchStatus.NOT_STARTED -> Triple("NOT STARTED", Color(0xFF2C3240), PitchXColors.PitchXTextSecondary)
        MatchStatus.IN_PROGRESS -> Triple("IN PROGRESS", Color(0x3300E676), PitchXColors.PitchXNeonGreen)
        MatchStatus.COMPLETED -> Triple("COMPLETED", Color(0xFF263238), Color(0xFF90CAF9))
    }
    Box(
        modifier = Modifier.background(bgColor, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(label, color = txtColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DeleteMatchDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PitchXColors.PitchXCardBg,
        title = { Text("Delete Match?", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
        text = { Text("Are you sure you want to delete \"$title\"? This cannot be undone.", color = PitchXColors.PitchXTextSecondary) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = PitchXColors.PitchXAccentRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PitchXColors.PitchXTextPrimary)
            }
        }
    )
}
