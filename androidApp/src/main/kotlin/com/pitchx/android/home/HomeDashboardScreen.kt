package com.pitchx.android.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.android.ui.theme.PitchXIcons
import com.pitchx.shared.domain.engine.DashboardStats
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.MatchSummary
import com.pitchx.shared.domain.model.tournament.Tournament
import com.pitchx.shared.domain.repository.AuthState
import com.pitchx.shared.domain.repository.SyncStatus

private val CardBorderColor = Color(0xFF262B33)

@Composable
fun HomeDashboardScreen(
    uiState: HomeDashboardScreenState,
    onStartMatch: (MatchPreset?) -> Unit,
    onNewTournament: () -> Unit,
    onOpenWatchDialog: () -> Unit,
    onDismissWatchDialog: () -> Unit,
    onWatchPublicMatch: (String) -> Unit,
    onResumeMatch: (String) -> Unit,
    onOpenScorecard: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    onOpenAuth: () -> Unit,
    onSyncNow: () -> Unit
) {
    Scaffold(
        containerColor = PitchXColors.PitchXDarkBg,
        topBar = { HomeTopBar(uiState.syncStatus, uiState.authState, onSyncNow, onOpenAuth) }
    ) { padding ->
        HomeDashboardBody(
            uiState = uiState,
            onStartMatch = onStartMatch,
            onNewTournament = onNewTournament,
            onOpenWatchDialog = onOpenWatchDialog,
            onResumeMatch = onResumeMatch,
            onOpenScorecard = onOpenScorecard,
            onOpenTournament = onOpenTournament,
            modifier = Modifier.fillMaxSize().padding(padding)
        )
        if (uiState.showWatchDialog) {
            WatchMatchCodeDialog(onWatchPublicMatch, onDismissWatchDialog)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(
    syncStatus: SyncStatus,
    authState: AuthState,
    onSyncNow: () -> Unit,
    onOpenAuth: () -> Unit
) {
    val syncLabel = when {
        !syncStatus.isConfigured -> "Offline"
        syncStatus.isSyncing -> "Syncing..."
        syncStatus.totalPending > 0 -> "Sync (${syncStatus.totalPending})"
        else -> "Synced"
    }
    val authLabel = if (authState is AuthState.SignedIn) "Account" else "Sign In"
    TopAppBar(
        title = { HomeBrandTitle() },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXCardBg),
        actions = {
            AssistChip(
                onClick = onSyncNow,
                leadingIcon = { Icon(PitchXIcons.Sync, contentDescription = null, tint = PitchXColors.PitchXNeonGreen, modifier = Modifier.size(14.dp)) },
                label = { Text(syncLabel, fontSize = 11.sp, color = PitchXColors.PitchXNeonGreen) }
            )
            TextButton(onClick = onOpenAuth) { Text(authLabel, color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp) }
        }
    )
}

@Composable
private fun HomeBrandTitle() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("PitchX", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        Box(
            modifier = Modifier
                .background(PitchXColors.PitchXKeypadBg, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text("2.0", color = PitchXColors.PitchXNeonGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HomeDashboardBody(
    uiState: HomeDashboardScreenState,
    onStartMatch: (MatchPreset?) -> Unit,
    onNewTournament: () -> Unit,
    onOpenWatchDialog: () -> Unit,
    onResumeMatch: (String) -> Unit,
    onOpenScorecard: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val dash = uiState.dashboard
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        uiState.syncMessage?.let { Text(it, color = PitchXColors.PitchXNeonGreen, fontSize = 12.sp) }
        QuickActionsRow({ onStartMatch(null) }, onNewTournament, onOpenWatchDialog)
        if (dash.liveMatches.isNotEmpty()) LiveNowSection(dash.liveMatches, onResumeMatch)
        AtAGlanceStatsStrip(dash.quickStats)
        ActiveTournamentsSection(dash.activeTournaments, onOpenTournament)
        if (dash.liveMatches.isEmpty() && dash.recentCompletedMatches.isEmpty()) {
            QuickStartPresetsSection(onStartMatch)
        } else {
            RecentResultsSection(dash.recentCompletedMatches, onOpenScorecard)
        }
    }
}

@Composable
private fun QuickActionsRow(onStartMatch: () -> Unit, onNewTournament: () -> Unit, onWatchLive: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = onStartMatch,
            colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXNeonGreen),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(PitchXIcons.Play, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Start Match", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryActionCard("New Tournament", onNewTournament, Modifier.weight(1f))
            SecondaryActionCard("Watch Live", onWatchLive, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SecondaryActionCard(label: String, onClick: () -> Unit, modifier: Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg),
        border = BorderStroke(1.dp, CardBorderColor),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.height(48.dp).clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(label, color = PitchXColors.PitchXTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LiveNowSection(liveMatches: List<MatchSummary>, onResumeMatch: (String) -> Unit) {
    Text("LIVE NOW", color = PitchXColors.PitchXNeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(liveMatches, key = { it.matchId }) { match ->
            Card(
                colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.width(240.dp).clickable { onResumeMatch(match.matchId) }
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(match.title, color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    val score = "${match.battingTeamName ?: ""} ${match.currentRuns ?: 0}/${match.wicketsFallen ?: 0} (${match.oversFormatted ?: "0.0"})"
                    Text(score, color = PitchXColors.PitchXNeonGreen, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("Resume →", color = PitchXColors.PitchXNeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AtAGlanceStatsStrip(stats: DashboardStats) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatPill("Matches", "${stats.totalMatches}", Modifier.weight(1f))
        StatPill("Tournaments", "${stats.tournamentCount}", Modifier.weight(1f))
        StatPill("Players", "${stats.totalPlayers}", Modifier.weight(1f))
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg),
        border = BorderStroke(1.dp, CardBorderColor),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = PitchXColors.PitchXNeonGreen, style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"))
            Text(label, color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun QuickStartPresetsSection(onSelectPreset: (MatchPreset) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("QUICK START A MATCH", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        val presets = listOf(
            Triple(MatchPreset.LEATHER, "Leather Ball", "20 Overs • Official ICC Rules & Free Hit"),
            Triple(MatchPreset.TENNIS, "Tennis Ball", "10 Overs • Turf & Gully Cricket"),
            Triple(MatchPreset.BOX, "Box Cricket", "6 Overs • 5 Balls/Over • Last Man Standing")
        )
        presets.forEach { (preset, title, subtitle) ->
            Card(
                colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().clickable { onSelectPreset(preset) }
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(title, color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(subtitle, color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
                    }
                    Icon(PitchXIcons.Play, contentDescription = null, tint = PitchXColors.PitchXNeonGreen, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ActiveTournamentsSection(tournaments: List<Tournament>, onOpenTournament: (String) -> Unit) {
    if (tournaments.isEmpty()) return
    Text("ACTIVE TOURNAMENTS", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    tournaments.forEach { t ->
        Card(
            colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg),
            border = BorderStroke(1.dp, CardBorderColor),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().clickable { onOpenTournament(t.id) }
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(t.name, color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold)
                Text("${t.teams.size} teams →", color = PitchXColors.PitchXNeonGreen, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun RecentResultsSection(matches: List<MatchSummary>, onOpenScorecard: (String) -> Unit) {
    if (matches.isEmpty()) return
    Text("RECENT RESULTS", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    matches.forEach { m ->
        Card(
            colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg),
            border = BorderStroke(1.dp, CardBorderColor),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().clickable { onOpenScorecard(m.matchId) }
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(m.title, color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.SemiBold)
                Text("Scorecard →", color = PitchXColors.PitchXNeonGreen, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun WatchMatchCodeDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PitchXColors.PitchXCardBg,
        title = { Text("Watch Live Match", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
        text = { OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Match ID") }, singleLine = true) },
        confirmButton = { TextButton(onClick = { if (code.isNotBlank()) onConfirm(code) }) { Text("Watch", color = PitchXColors.PitchXNeonGreen) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = PitchXColors.PitchXTextPrimary) } }
    )
}
