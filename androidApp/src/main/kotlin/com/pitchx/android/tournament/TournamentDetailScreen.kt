package com.pitchx.android.tournament

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.MatchStatus
import com.pitchx.shared.domain.model.tournament.*
import kotlin.math.round

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentDetailScreen(
    uiState: TournamentDetailUiState,
    onSelectTab: (Int) -> Unit,
    onStartFixture: (TournamentFixture, MatchPreset) -> Unit,
    onOpenMatch: (String, MatchStatus) -> Unit,
    onBack: () -> Unit
) {
    val title = (uiState as? TournamentDetailUiState.Content)?.tournament?.name ?: "Tournament"
    Scaffold(
        containerColor = PitchXColors.PitchXOledBlack,
        topBar = {
            TopAppBar(
                title = { Text(title, color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
                navigationIcon = { TextButton(onClick = onBack) { Text("←", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXOledBlack)
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (uiState) {
                TournamentDetailUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = PitchXColors.PitchXNeonGreen)
                is TournamentDetailUiState.Error -> Text(uiState.message, color = PitchXColors.PitchXAccentRed, modifier = Modifier.align(Alignment.Center))
                is TournamentDetailUiState.Content -> DetailContent(uiState, onSelectTab, onStartFixture, onOpenMatch)
            }
        }
    }
}

@Composable
private fun DetailContent(
    state: TournamentDetailUiState.Content,
    onSelectTab: (Int) -> Unit,
    onStartFixture: (TournamentFixture, MatchPreset) -> Unit,
    onOpenMatch: (String, MatchStatus) -> Unit
) {
    val tabs = listOf("Fixtures", "Points Table", "Leaderboards")
    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = state.selectedTab, containerColor = PitchXColors.PitchXOledBlack, contentColor = PitchXColors.PitchXVoltGreen) {
            tabs.forEachIndexed { idx, label -> Tab(selected = state.selectedTab == idx, onClick = { onSelectTab(idx) }, text = { Text(label, fontSize = 13.sp) }) }
        }
        when (state.selectedTab) {
            0 -> FixturesTab(state.fixtures, state.matchStatuses, state.tournament.preset, onStartFixture, onOpenMatch)
            1 -> PointsTableTab(state.pointsTable)
            else -> LeaderboardsTab(state.leaderboards)
        }
    }
}

@Composable
private fun FixturesTab(
    fixtures: List<TournamentFixture>,
    statuses: Map<String, MatchStatus>,
    preset: MatchPreset,
    onStartFixture: (TournamentFixture, MatchPreset) -> Unit,
    onOpenMatch: (String, MatchStatus) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(fixtures, key = { it.id }) { fix ->
            val matchId = fix.matchId
            val status = matchId?.let { statuses[it] }
            val action = when (status) {
                MatchStatus.COMPLETED -> "View Scorecard"
                MatchStatus.IN_PROGRESS, MatchStatus.NOT_STARTED -> "Resume Scoring"
                null -> "Start Match"
            }
            Card(
                modifier = Modifier.fillMaxWidth().clickable {
                    if (matchId != null && status != null) onOpenMatch(matchId, status) else onStartFixture(fix, preset)
                },
                colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
                border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
                shape = RoundedCornerShape(24.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${fix.teamAName} vs ${fix.teamBName}", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold)
                    Text(action, color = PitchXColors.PitchXVoltGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun PointsTableTab(rows: List<PointsTableRow>) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
            border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PointsHeader()
                rows.forEach { PointsRowItem(it) }
            }
        }
    }
}

@Composable
private fun PointsHeader() {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text("TEAM", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2.2f))
        listOf("P", "W", "L", "PTS", "NRR").forEach { col ->
            Text(col, color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun PointsRowItem(row: PointsTableRow) {
    val nrrRounded = round(row.netRunRate * 100.0) / 100.0
    val nrrText = if (nrrRounded >= 0) "+$nrrRounded" else "$nrrRounded"
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(row.teamName, color = PitchXColors.PitchXTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(2.2f))
        Text("${row.played}", color = PitchXColors.PitchXTextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        Text("${row.won}", color = PitchXColors.PitchXTextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        Text("${row.lost}", color = PitchXColors.PitchXTextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        Text("${row.points}", color = PitchXColors.PitchXNeonGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        Text(nrrText, color = PitchXColors.PitchXTextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
    }
}

@Composable
private fun LeaderboardsTab(boards: TournamentLeaderboards) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LeaderboardCard("MOST RUNS", boards.mostRuns)
        LeaderboardCard("MOST WICKETS", boards.mostWickets)
        LeaderboardCard("MOST SIXES", boards.mostSixes)
        LeaderboardCard("BEST ECONOMY", boards.bestEconomy)
    }
}

@Composable
private fun LeaderboardCard(title: String, entries: List<LeaderboardEntry>) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = PitchXColors.PitchXNeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            if (entries.isEmpty()) {
                Text("No stats yet", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
            } else {
                entries.forEachIndexed { idx, e ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${idx + 1}. ${e.playerName} (${e.teamName})", color = PitchXColors.PitchXTextPrimary, fontSize = 13.sp)
                        Text(e.primaryStat, color = PitchXColors.PitchXNeonGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
