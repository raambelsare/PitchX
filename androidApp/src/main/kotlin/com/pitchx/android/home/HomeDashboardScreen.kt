package com.pitchx.android.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.R
import com.pitchx.android.ui.components.BentoHeroCard
import com.pitchx.android.ui.components.BentoSparklineStyle
import com.pitchx.android.ui.components.BentoStatTile
import com.pitchx.android.ui.components.BentoWideActionRow
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.android.ui.theme.PitchXIcons
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.MatchSummary
import com.pitchx.shared.domain.model.tournament.Tournament
import com.pitchx.shared.domain.repository.AuthState
import com.pitchx.shared.domain.repository.SyncStatus

@Composable
fun HomeDashboardScreen(
    uiState: HomeDashboardScreenState,
    onSelectTopTab: (HomeTopTab) -> Unit,
    onStartMatch: (MatchPreset?) -> Unit,
    onNewTournament: () -> Unit,
    onOpenWatchDialog: () -> Unit,
    onDismissWatchDialog: () -> Unit,
    onWatchPublicMatch: (String) -> Unit,
    onResumeMatch: (String) -> Unit,
    onOpenScorecard: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    onOpenMatchesTab: () -> Unit,
    onOpenTournamentsTab: () -> Unit,
    onOpenPlayersTab: () -> Unit,
    onOpenAuth: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenFindPlayers: () -> Unit = {},
    onDismissFindPlayers: () -> Unit = {},
    onPlayerSearchChange: (String) -> Unit = {},
    onToggleFollow: (String) -> Unit = {},
    onOpenLinkedProfile: (String) -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxSize().background(PitchXColors.PitchXOledBlack)) {
        HomeSingleRowHeader(uiState.syncStatus, uiState.authState, onSyncNow, onOpenAuth)
        HomeModeTogglePill(uiState.selectedTopTab, onSelectTopTab)
        HomeTabContent(uiState, onStartMatch, onNewTournament, onOpenWatchDialog, onResumeMatch, onOpenScorecard, onOpenTournament, onOpenMatchesTab, onOpenTournamentsTab, onOpenPlayersTab, onOpenFindPlayers, onOpenLinkedProfile)
    }
    HomeOverlays(uiState, onDismissWatchDialog, onWatchPublicMatch, onPlayerSearchChange, onToggleFollow, onOpenLinkedProfile, onDismissFindPlayers)
}

@Composable
private fun HomeTabContent(
    uiState: HomeDashboardScreenState,
    onStartMatch: (MatchPreset?) -> Unit,
    onNewTournament: () -> Unit,
    onOpenWatchDialog: () -> Unit,
    onResumeMatch: (String) -> Unit,
    onOpenScorecard: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    onOpenMatchesTab: () -> Unit,
    onOpenTournamentsTab: () -> Unit,
    onOpenPlayersTab: () -> Unit,
    onOpenFindPlayers: () -> Unit,
    onOpenLinkedProfile: (String) -> Unit
) {
    if (uiState.selectedTopTab == HomeTopTab.FEED) {
        HomeFeedBody(uiState, onOpenFindPlayers, onOpenScorecard, onOpenLinkedProfile)
    } else {
        HomeBentoBody(uiState, onStartMatch, onNewTournament, onOpenWatchDialog, onResumeMatch, onOpenScorecard, onOpenTournament, onOpenMatchesTab, onOpenTournamentsTab, onOpenPlayersTab)
    }
}

@Composable
private fun HomeOverlays(
    uiState: HomeDashboardScreenState,
    onDismissWatchDialog: () -> Unit,
    onWatchPublicMatch: (String) -> Unit,
    onPlayerSearchChange: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onOpenLinkedProfile: (String) -> Unit,
    onDismissFindPlayers: () -> Unit
) {
    if (uiState.showWatchDialog) WatchMatchCodeDialog(onWatchPublicMatch, onDismissWatchDialog)
    if (uiState.showFindPlayersSheet) {
        FindPlayersModalSheet(uiState.playerSearchQuery, uiState.playerSearchResults, uiState.followingIds, onPlayerSearchChange, onToggleFollow, { onDismissFindPlayers(); onOpenLinkedProfile(it) }, onDismissFindPlayers)
    }
}

@Composable
private fun HomeSingleRowHeader(syncStatus: SyncStatus, authState: AuthState, onSyncNow: () -> Unit, onOpenAuth: () -> Unit) {
    val syncText = if (!syncStatus.isConfigured) "Offline" else if (syncStatus.totalPending > 0) "Sync (${syncStatus.totalPending})" else "Synced"
    val authTint = if (authState is AuthState.SignedIn) PitchXColors.PitchXVoltGreen else PitchXColors.PitchXTextPrimary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .heightIn(min = 44.dp)
    ) {
        HeaderSyncBadge(syncText, onSyncNow, Modifier.align(Alignment.CenterStart))
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.pitchx_logo),
                contentDescription = "PitchX Logo",
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, PitchXColors.PitchXHairlineBorder, RoundedCornerShape(8.dp))
            )
            Text("PitchX", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(40.dp)
                .clip(CircleShape)
                .background(PitchXColors.PitchXCardSurface)
                .clickable(onClick = onOpenAuth),
            contentAlignment = Alignment.Center
        ) { Icon(PitchXIcons.Account, contentDescription = "Account", tint = authTint, modifier = Modifier.size(20.dp)) }
    }
}

@Composable
private fun HeaderSyncBadge(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(20.dp)).background(PitchXColors.PitchXCardSurface).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(PitchXIcons.Sync, contentDescription = label, tint = PitchXColors.PitchXVoltGreen, modifier = Modifier.size(14.dp))
        Text(label, color = PitchXColors.PitchXVoltGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun HomeBentoBody(
    uiState: HomeDashboardScreenState,
    onStartMatch: (MatchPreset?) -> Unit,
    onNewTournament: () -> Unit,
    onOpenWatchDialog: () -> Unit,
    onResumeMatch: (String) -> Unit,
    onOpenScorecard: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    onOpenMatchesTab: () -> Unit,
    onOpenTournamentsTab: () -> Unit,
    onOpenPlayersTab: () -> Unit
) {
    val dash = uiState.dashboard
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        uiState.syncMessage?.let { Text(it, color = PitchXColors.PitchXVoltGreen, fontSize = 12.sp) }
        HeroCardSlot(dash.liveMatches.firstOrNull(), onResumeMatch) { onStartMatch(null) }
        StatsBentoGrid(dash.quickStats.totalMatches, dash.quickStats.tournamentCount, dash.quickStats.totalPlayers, dash.quickStats.liveCount, onOpenMatchesTab, onOpenTournamentsTab, onOpenPlayersTab, onOpenWatchDialog)
        QuickStartSection(onStartMatch, onNewTournament)
        ActiveTournamentsSection(dash.activeTournaments, onOpenTournament)
        RecentResultsSection(dash.recentCompletedMatches, onOpenScorecard)
    }
}

@Composable
private fun HeroCardSlot(live: MatchSummary?, onResumeMatch: (String) -> Unit, onStartNew: () -> Unit) {
    if (live != null) {
        val score = "${live.battingTeamName ?: ""} ${live.currentRuns ?: 0}/${live.wicketsFallen ?: 0} (${live.oversFormatted ?: "0.0"})"
        BentoHeroCard("LIVE • ${live.title}", "Resume: $score", PitchXIcons.CricketMatch) { onResumeMatch(live.matchId) }
    } else {
        BentoHeroCard("PitchX Live Scorer", "Start Match", PitchXIcons.CricketMatch, onStartNew)
    }
}

@Composable
private fun StatsBentoGrid(
    matchesCount: Int, tournamentsCount: Int, playersCount: Int, liveCount: Int,
    onMatches: () -> Unit, onTournaments: () -> Unit, onPlayers: () -> Unit, onWatchLive: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BentoStatTile("Matches", "Scored", "$matchesCount", PitchXIcons.CricketMatch, BentoSparklineStyle.BARS, Modifier.weight(1f), onMatches)
            BentoStatTile("Active", "Tournaments", "$tournamentsCount", PitchXIcons.Trophy, BentoSparklineStyle.WAVE, Modifier.weight(1f), onTournaments)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BentoStatTile("Players", "Tracked", "$playersCount", PitchXIcons.Players, BentoSparklineStyle.DOTS, Modifier.weight(1f), onPlayers)
            BentoStatTile("Watch", "Live Cloud", "$liveCount", PitchXIcons.Eye, BentoSparklineStyle.PULSE, Modifier.weight(1f), onWatchLive)
        }
    }
}

@Composable
private fun QuickStartSection(onSelectPreset: (MatchPreset) -> Unit, onNewTournament: () -> Unit) {
    Text("QUICK START", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    BentoWideActionRow("Leather Ball", "20 Overs • Official ICC Rules & Free Hit", PitchXIcons.CricketMatch) { onSelectPreset(MatchPreset.LEATHER) }
    BentoWideActionRow("Tennis Ball", "10 Overs • Turf & Gully Cricket", PitchXIcons.Play) { onSelectPreset(MatchPreset.TENNIS) }
    BentoWideActionRow("Box Cricket", "6 Overs • 5 Balls/Over • Last Man Standing", PitchXIcons.Play) { onSelectPreset(MatchPreset.BOX) }
    BentoWideActionRow("New Tournament", "Create Round-Robin or Knockout League", PitchXIcons.Trophy, accentVolt = true, onClick = onNewTournament)
}

@Composable
private fun ActiveTournamentsSection(tournaments: List<Tournament>, onOpenTournament: (String) -> Unit) {
    if (tournaments.isEmpty()) return
    Text("ACTIVE TOURNAMENTS", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    tournaments.forEach { t -> BentoWideActionRow(t.name, "${t.format.name.replace('_', ' ')} • ${t.teams.size} teams", PitchXIcons.Trophy) { onOpenTournament(t.id) } }
}

@Composable
private fun RecentResultsSection(matches: List<MatchSummary>, onOpenScorecard: (String) -> Unit) {
    if (matches.isEmpty()) return
    Text("RECENT RESULTS", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    matches.forEach { m -> BentoWideActionRow(m.title, "${m.maxOvers} Overs • Completed", PitchXIcons.CricketMatch) { onOpenScorecard(m.matchId) } }
}

@Composable
private fun WatchMatchCodeDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PitchXColors.PitchXCardSurface,
        title = { Text("Watch Live Match", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
        text = { OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Match ID") }, singleLine = true) },
        confirmButton = { TextButton(onClick = { if (code.isNotBlank()) onConfirm(code) }) { Text("Watch", color = PitchXColors.PitchXVoltGreen) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = PitchXColors.PitchXTextPrimary) } }
    )
}
