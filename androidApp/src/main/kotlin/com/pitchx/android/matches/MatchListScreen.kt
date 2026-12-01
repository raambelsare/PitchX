package com.pitchx.android.matches

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.android.ui.theme.PitchXIcons
import com.pitchx.shared.domain.model.scoring.MatchStatus
import com.pitchx.shared.domain.repository.AuthState
import com.pitchx.shared.domain.repository.SyncStatus

@Composable
fun MatchListScreen(
    uiState: MatchListUiState,
    onCreateMatch: () -> Unit,
    onOpenMatch: (String, MatchStatus) -> Unit,
    onRequestDelete: (String, String) -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onRetry: () -> Unit,
    syncStatus: SyncStatus = SyncStatus(),
    authState: AuthState = AuthState.SignedOut,
    syncMessage: String? = null,
    showWatchDialog: Boolean = false,
    onOpenAuth: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onOpenWatchDialog: () -> Unit = {},
    onDismissWatchDialog: () -> Unit = {},
    onWatchPublicMatch: (String) -> Unit = {},
    onOpenTournaments: () -> Unit = {},
    onOpenPlayers: () -> Unit = {}
) {
    Scaffold(
        containerColor = PitchXColors.PitchXDarkBg,
        topBar = { MatchListTopBar(authState, onOpenTournaments, onOpenPlayers, onOpenAuth, onOpenWatchDialog) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateMatch,
                containerColor = PitchXColors.PitchXVoltGreen,
                contentColor = Color.Black,
                shape = androidx.compose.foundation.shape.CircleShape,
                modifier = Modifier.padding(bottom = 80.dp)
            ) { Text("+", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        }
    ) { padding ->
        MatchListBody(
            uiState = uiState,
            syncStatus = syncStatus,
            authState = authState,
            syncMessage = syncMessage,
            showWatchDialog = showWatchDialog,
            onCreateMatch = onCreateMatch,
            onOpenMatch = onOpenMatch,
            onRequestDelete = onRequestDelete,
            onConfirmDelete = onConfirmDelete,
            onDismissDelete = onDismissDelete,
            onRetry = onRetry,
            onSyncNow = onSyncNow,
            onDismissWatchDialog = onDismissWatchDialog,
            onWatchPublicMatch = onWatchPublicMatch,
            modifier = Modifier.fillMaxSize().padding(padding)
        )
    }
}

@Composable
private fun MatchListBody(
    uiState: MatchListUiState,
    syncStatus: SyncStatus,
    authState: AuthState,
    syncMessage: String?,
    showWatchDialog: Boolean,
    onCreateMatch: () -> Unit,
    onOpenMatch: (String, MatchStatus) -> Unit,
    onRequestDelete: (String, String) -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onRetry: () -> Unit,
    onSyncNow: () -> Unit,
    onDismissWatchDialog: () -> Unit,
    onWatchPublicMatch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        SyncStatusBanner(syncStatus, authState, syncMessage, onSyncNow)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (uiState) {
                MatchListUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = PitchXColors.PitchXNeonGreen)
                MatchListUiState.Empty -> MatchListEmptyState(onCreateMatch, Modifier.align(Alignment.Center))
                is MatchListUiState.Error -> MatchListErrorState(uiState.message, onRetry, Modifier.align(Alignment.Center))
                is MatchListUiState.Content -> {
                    MatchListContent(uiState.matches, onOpenMatch, onRequestDelete)
                    uiState.pendingDelete?.let { DeleteMatchDialog(it.title, onConfirmDelete, onDismissDelete) }
                }
            }
        }
    }
    if (showWatchDialog) {
        WatchPublicMatchDialog(onWatchPublicMatch, onDismissWatchDialog)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MatchListTopBar(
    authState: AuthState,
    onOpenTournaments: () -> Unit,
    onOpenPlayers: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenWatchDialog: () -> Unit
) {
    val authLabel = when (authState) {
        is AuthState.SignedIn -> "Account"
        AuthState.OfflineGuest -> "Offline"
        AuthState.SignedOut -> "Sign In"
    }
    TopAppBar(
        title = { Text("PitchX", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.ExtraBold) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXCardBg),
        actions = {
            TextButton(onClick = onOpenTournaments, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("Cups", color = PitchXColors.PitchXNeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onOpenPlayers, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("Players", color = PitchXColors.PitchXTextPrimary, fontSize = 12.sp)
            }
            TextButton(onClick = onOpenWatchDialog, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("Watch", color = PitchXColors.PitchXTextPrimary, fontSize = 12.sp)
            }
            TextButton(onClick = onOpenAuth, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text(authLabel, color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
            }
        }
    )
}

@Composable
private fun SyncStatusBanner(
    syncStatus: SyncStatus,
    authState: AuthState,
    syncMessage: String?,
    onSyncNow: () -> Unit
) {
    val label = when {
        !syncStatus.isConfigured -> "Offline Mode (Local Only)"
        authState !is AuthState.SignedIn -> "Offline • Sign in to sync"
        syncStatus.isSyncing -> "Syncing..."
        syncStatus.totalPending > 0 -> "Pending sync: ${syncStatus.totalPending} items"
        else -> "Synced"
    }
    Surface(color = PitchXColors.PitchXCardBg, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
                syncMessage?.let { Text(it, color = PitchXColors.PitchXNeonGreen, fontSize = 11.sp) }
            }
            if (syncStatus.isConfigured && authState is AuthState.SignedIn) {
                TextButton(onClick = onSyncNow, enabled = !syncStatus.isSyncing) {
                    Text("Sync Now", color = PitchXColors.PitchXNeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun WatchPublicMatchDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PitchXColors.PitchXCardBg,
        title = { Text("Watch Live Match", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Match ID / Spectator Code") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { if (code.isNotBlank()) onConfirm(code) }) {
                Text("Watch", color = PitchXColors.PitchXNeonGreen, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = PitchXColors.PitchXTextPrimary) }
        }
    )
}

@Composable
private fun MatchListEmptyState(onCreateMatch: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(PitchXIcons.CricketMatch, contentDescription = null, tint = PitchXColors.PitchXNeonGreen, modifier = Modifier.size(44.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text("No matches yet", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Text("Tap Create Match to set up teams, rules, and start scoring.", color = PitchXColors.PitchXTextSecondary)
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onCreateMatch,
            colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXNeonGreen),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.height(48.dp)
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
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
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(24.dp)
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
    val isDark = PitchXColors.PitchXIsDark
    val (label, bgColor, txtColor) = when (status) {
        MatchStatus.NOT_STARTED -> Triple("NOT STARTED", PitchXColors.PitchXCardElevated, PitchXColors.PitchXTextSecondary)
        MatchStatus.IN_PROGRESS -> Triple("IN PROGRESS", PitchXColors.PitchXVoltGreen.copy(alpha = 0.16f), PitchXColors.PitchXVoltGreen)
        MatchStatus.COMPLETED -> Triple("COMPLETED", if (isDark) Color(0xFF1A2530) else Color(0xFFE3F2FD), if (isDark) Color(0xFF90CAF9) else Color(0xFF1565C0))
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
