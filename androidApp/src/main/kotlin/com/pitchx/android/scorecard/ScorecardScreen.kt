package com.pitchx.android.scorecard

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScorecardScreen(
    uiState: ScorecardUiState,
    onSelectTab: (Int) -> Unit,
    onBack: () -> Unit,
    onTogglePublic: () -> Unit = {},
    onPlayerClick: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val content = uiState as? ScorecardUiState.Content
    val title = content?.scorecard?.title ?: "Scorecard"
    Scaffold(
        containerColor = PitchXColors.PitchXDarkBg,
        topBar = {
            ScorecardTopBar(
                title = title,
                canShare = content != null,
                isPublic = content?.isPublic == true,
                onBack = onBack,
                onCopyId = {
                    content?.let {
                        clipboard.setText(AnnotatedString(it.scorecard.matchId))
                        Toast.makeText(context, "Spectator ID copied", Toast.LENGTH_SHORT).show()
                    }
                },
                onShare = {
                    content?.let {
                        MatchSummaryCardRenderer.launchShareSheet(context, it.scorecard, it.analytics)
                    }
                }
            )
        }
    ) { padding ->
        ScorecardScreenContent(uiState, onSelectTab, onTogglePublic, onPlayerClick, Modifier.fillMaxSize().padding(padding))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScorecardTopBar(
    title: String,
    canShare: Boolean,
    isPublic: Boolean,
    onBack: () -> Unit,
    onCopyId: () -> Unit,
    onShare: () -> Unit
) {
    TopAppBar(
        title = { Text(title, color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
        navigationIcon = {
            TextButton(onClick = onBack) {
                Text("←", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        },
        actions = {
            if (isPublic) {
                TextButton(onClick = onCopyId) {
                    Text("COPY ID", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            if (canShare) {
                TextButton(onClick = onShare) {
                    Text("SHARE", color = PitchXColors.PitchXNeonGreen, fontWeight = FontWeight.Bold)
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXOledBlack)
    )
}

@Composable
private fun ScorecardScreenContent(
    uiState: ScorecardUiState,
    onSelectTab: (Int) -> Unit,
    onTogglePublic: () -> Unit,
    onPlayerClick: (String) -> Unit,
    modifier: Modifier
) {
    Box(modifier = modifier) {
        when (uiState) {
            ScorecardUiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = PitchXColors.PitchXNeonGreen)
            is ScorecardUiState.Error -> Text(uiState.message, color = PitchXColors.PitchXAccentRed, modifier = Modifier.align(Alignment.Center).padding(16.dp))
            is ScorecardUiState.Content -> ScorecardBody(uiState, onSelectTab, onTogglePublic, onPlayerClick)
        }
    }
}

@Composable
private fun ScorecardBody(
    state: ScorecardUiState.Content,
    onSelectTab: (Int) -> Unit,
    onTogglePublic: () -> Unit,
    onPlayerClick: (String) -> Unit
) {
    val scorecard = state.scorecard
    Column(modifier = Modifier.fillMaxSize()) {
        SpectatorOrPublicBar(state.isReadOnly, state.isPublic, onTogglePublic)
        scorecard.resultDescription?.let { res ->
            Surface(color = PitchXColors.PitchXCardSurface, modifier = Modifier.fillMaxWidth()) {
                Text(res, color = PitchXColors.PitchXVoltGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
        }
        state.analytics.mvp?.let { mvp -> MvpBannerCard(mvp, state.analytics.topContributors) }
        if (scorecard.innings.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Match has not started yet.", color = PitchXColors.PitchXTextSecondary)
            }
            return
        }
        val tabs = scorecard.innings.map { "${it.inningsNumber}. ${it.battingTeamName}" } + "Charts"
        InningsTabBar(tabs, state.selectedTabIndex, onSelectTab)
        if (state.isChartsSelected) {
            ChartsTabBody(state.analytics.inningsAnalytics)
        } else {
            InningsTabBody(state, onPlayerClick)
        }
    }
}

@Composable
private fun InningsTabBody(state: ScorecardUiState.Content, onPlayerClick: (String) -> Unit) {
    val activeInnings = state.scorecard.innings.getOrNull(state.selectedInningsIndex) ?: return
    val activeAnalytics = state.analytics.inningsAnalytics.getOrNull(state.selectedInningsIndex)
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScorecardBattingCard(activeInnings, onPlayerClick)
        activeAnalytics?.let {
            FallOfWicketsCard(it.fallOfWickets)
            PartnershipsCard(it.partnerships)
        }
        ScorecardBowlingCard(activeInnings, onPlayerClick)
    }
}

@Composable
private fun ChartsTabBody(inningsAnalytics: List<com.pitchx.shared.domain.engine.InningsAnalyticsUiModel>) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        inningsAnalytics.forEach { ManhattanChartCard(it) }
        if (inningsAnalytics.isNotEmpty()) WormChartCard(inningsAnalytics)
    }
}

@Composable
private fun InningsTabBar(titles: List<String>, selectedIndex: Int, onSelectTab: (Int) -> Unit) {
    PrimaryTabRow(
        selectedTabIndex = selectedIndex,
        containerColor = PitchXColors.PitchXOledBlack,
        contentColor = PitchXColors.PitchXVoltGreen
    ) {
        titles.forEachIndexed { idx, label ->
            Tab(selected = selectedIndex == idx, onClick = { onSelectTab(idx) }, text = { Text(label, fontWeight = FontWeight.SemiBold) })
        }
    }
}

@Composable
private fun SpectatorOrPublicBar(isReadOnly: Boolean, isPublic: Boolean, onTogglePublic: () -> Unit) {
    Surface(color = PitchXColors.PitchXOledBlack, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val label = when {
                isReadOnly -> "SPECTATOR MODE (READ-ONLY)"
                isPublic -> "Public Live Match (Shareable ID)"
                else -> "Private Local Match"
            }
            Text(label, color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            if (!isReadOnly) {
                TextButton(onClick = onTogglePublic) {
                    Text(if (isPublic) "Make Private" else "Make Public", color = PitchXColors.PitchXNeonGreen, fontSize = 12.sp)
                }
            }
        }
    }
}
