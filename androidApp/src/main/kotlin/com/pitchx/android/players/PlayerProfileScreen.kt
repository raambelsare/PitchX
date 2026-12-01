package com.pitchx.android.players

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.components.BentoSparklineStyle
import com.pitchx.android.ui.components.BentoStatTile
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.android.ui.theme.PitchXIcons
import com.pitchx.shared.domain.engine.BattingCareerStats
import com.pitchx.shared.domain.engine.BowlingCareerStats
import com.pitchx.shared.domain.engine.PlayerCareerStats
import com.pitchx.shared.domain.model.scoring.MatchPreset
import kotlin.math.round

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerProfileScreen(
    uiState: PlayerProfileUiState,
    onSelectPreset: (MatchPreset?) -> Unit,
    onBack: () -> Unit
) {
    val title = (uiState as? PlayerProfileUiState.Content)?.stats?.playerName ?: "Player Profile"
    Scaffold(
        containerColor = PitchXColors.PitchXDarkBg,
        topBar = {
            TopAppBar(
                title = { Text(title, color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
                navigationIcon = { TextButton(onClick = onBack) { Text("←", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXCardBg)
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (uiState) {
                PlayerProfileUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = PitchXColors.PitchXNeonGreen)
                is PlayerProfileUiState.Content -> ProfileContent(uiState.stats, onSelectPreset)
            }
        }
    }
}

@Composable
private fun ProfileContent(stats: PlayerCareerStats, onSelectPreset: (MatchPreset?) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PresetFilterChips(stats.filterPreset, onSelectPreset)
        CareerBentoGrid(stats)
        BattingCareerCard(stats.batting)
        BowlingCareerCard(stats.bowling)
        FieldingCareerCard(stats.catchesAndRunOuts)
    }
}

@Composable
private fun CareerBentoGrid(stats: PlayerCareerStats) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BentoStatTile("Career", "Matches", "${stats.batting.matches}", PitchXIcons.CricketMatch, BentoSparklineStyle.BARS, Modifier.weight(1f))
            BentoStatTile("Career", "Runs", "${stats.batting.runs}", PitchXIcons.Play, BentoSparklineStyle.WAVE, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BentoStatTile("Strike", "Rate", formatTwo(stats.batting.strikeRate), PitchXIcons.Trophy, BentoSparklineStyle.DOTS, Modifier.weight(1f))
            BentoStatTile("Career", "Wickets", "${stats.bowling.wickets}", PitchXIcons.Players, BentoSparklineStyle.PULSE, Modifier.weight(1f))
        }
    }
}

@Composable
private fun PresetFilterChips(selected: MatchPreset?, onSelectPreset: (MatchPreset?) -> Unit) {
    val options: List<Pair<String, MatchPreset?>> = listOf(
        "All" to null,
        "Leather" to MatchPreset.LEATHER,
        "Tennis" to MatchPreset.TENNIS,
        "Box" to MatchPreset.BOX
    )
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        options.forEach { (label, preset) ->
            FilterChip(
                selected = selected == preset,
                onClick = { onSelectPreset(preset) },
                label = { Text(label, fontWeight = FontWeight.SemiBold) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = PitchXColors.PitchXNeonGreen,
                    selectedLabelColor = Color.Black
                )
            )
        }
    }
}

@Composable
private fun BattingCareerCard(bat: BattingCareerStats) {
    StatSectionCard("BATTING") {
        StatGridRow("Matches", "${bat.matches}", "Innings", "${bat.innings}")
        StatGridRow("Runs", "${bat.runs}", "High Score", bat.highScoreLabel)
        StatGridRow("Average", formatTwo(bat.average), "Strike Rate", formatTwo(bat.strikeRate))
        StatGridRow("50s / 100s", "${bat.fifties} / ${bat.hundreds}", "4s / 6s", "${bat.fours} / ${bat.sixes}")
    }
}

@Composable
private fun BowlingCareerCard(bowl: BowlingCareerStats) {
    StatSectionCard("BOWLING") {
        StatGridRow("Innings", "${bowl.innings}", "Overs", bowl.oversFormatted)
        StatGridRow("Wickets", "${bowl.wickets}", "Runs", "${bowl.runsConceded}")
        StatGridRow("Best", bowl.bestBowlingLabel, "Economy", formatTwo(bowl.economy))
        StatGridRow("Average", formatTwo(bowl.average), "3W / 5W", "${bowl.threeFers} / ${bowl.fiveFers}")
    }
}

@Composable
private fun FieldingCareerCard(catchesAndRunOuts: Int) {
    StatSectionCard("FIELDING") {
        StatGridRow("Catches & Run-outs", "$catchesAndRunOuts", "", "")
    }
}

@Composable
private fun StatSectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = PitchXColors.PitchXNeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun StatGridRow(l1: String, v1: String, l2: String, v2: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(l1, color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp)
            Text(v1, color = PitchXColors.PitchXTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        if (l2.isNotEmpty()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(l2, color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp)
                Text(v2, color = PitchXColors.PitchXTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun formatTwo(value: Double): String {
    val hundredths = round(value * 100.0).toLong()
    return "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}"
}
