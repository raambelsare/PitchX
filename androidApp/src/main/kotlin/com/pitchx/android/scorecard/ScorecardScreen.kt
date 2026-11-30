package com.pitchx.android.scorecard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScorecardScreen(
    uiState: ScorecardUiState,
    onSelectTab: (Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val title = (uiState as? ScorecardUiState.Content)?.scorecard?.title ?: "Scorecard"
    Scaffold(
        containerColor = PitchXColors.PitchXDarkBg,
        topBar = {
            ScorecardTopBar(
                title = title,
                canShare = uiState is ScorecardUiState.Content,
                onBack = onBack,
                onShare = {
                    if (uiState is ScorecardUiState.Content) {
                        MatchSummaryCardRenderer.launchShareSheet(context, uiState.scorecard, uiState.analytics)
                    }
                }
            )
        }
    ) { padding ->
        ScorecardScreenContent(uiState, onSelectTab, Modifier.fillMaxSize().padding(padding))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScorecardTopBar(title: String, canShare: Boolean, onBack: () -> Unit, onShare: () -> Unit) {
    TopAppBar(
        title = { Text(title, color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
        navigationIcon = {
            TextButton(onClick = onBack) {
                Text("←", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        },
        actions = {
            if (canShare) {
                TextButton(onClick = onShare) {
                    Text("SHARE", color = PitchXColors.PitchXNeonGreen, fontWeight = FontWeight.Bold)
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXCardBg)
    )
}

@Composable
private fun ScorecardScreenContent(uiState: ScorecardUiState, onSelectTab: (Int) -> Unit, modifier: Modifier) {
    Box(modifier = modifier) {
        when (uiState) {
            ScorecardUiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = PitchXColors.PitchXNeonGreen)
            is ScorecardUiState.Error -> Text(uiState.message, color = PitchXColors.PitchXAccentRed, modifier = Modifier.align(Alignment.Center).padding(16.dp))
            is ScorecardUiState.Content -> ScorecardBody(uiState, onSelectTab)
        }
    }
}

@Composable
private fun ScorecardBody(state: ScorecardUiState.Content, onSelectTab: (Int) -> Unit) {
    val scorecard = state.scorecard
    Column(modifier = Modifier.fillMaxSize()) {
        scorecard.resultDescription?.let { res ->
            Surface(color = PitchXColors.PitchXCardBg, modifier = Modifier.fillMaxWidth()) {
                Text(res, color = PitchXColors.PitchXNeonGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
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
            InningsTabBody(state)
        }
    }
}

@Composable
private fun InningsTabBody(state: ScorecardUiState.Content) {
    val activeInnings = state.scorecard.innings.getOrNull(state.selectedInningsIndex) ?: return
    val activeAnalytics = state.analytics.inningsAnalytics.getOrNull(state.selectedInningsIndex)
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScorecardBattingCard(activeInnings)
        activeAnalytics?.let {
            FallOfWicketsCard(it.fallOfWickets)
            PartnershipsCard(it.partnerships)
        }
        ScorecardBowlingCard(activeInnings)
    }
}

@Composable
private fun ChartsTabBody(inningsAnalytics: List<com.pitchx.shared.domain.engine.InningsAnalyticsUiModel>) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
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
        containerColor = PitchXColors.PitchXCardBg,
        contentColor = PitchXColors.PitchXNeonGreen
    ) {
        titles.forEachIndexed { idx, label ->
            Tab(selected = selectedIndex == idx, onClick = { onSelectTab(idx) }, text = { Text(label, fontWeight = FontWeight.SemiBold) })
        }
    }
}
