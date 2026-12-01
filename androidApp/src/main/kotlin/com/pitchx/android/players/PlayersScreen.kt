package com.pitchx.android.players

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
import com.pitchx.shared.domain.model.scoring.Player

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayersScreen(
    players: List<Player>,
    onPlayerClick: (String) -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = PitchXColors.PitchXDarkBg,
        topBar = {
            TopAppBar(
                title = { Text("Players", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
                navigationIcon = { TextButton(onClick = onBack) { Text("←", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXCardBg)
            )
        }
    ) { padding ->
        PlayersListContent(players, onPlayerClick, Modifier.fillMaxSize().padding(padding))
    }
}

@Composable
private fun PlayersListContent(players: List<Player>, onPlayerClick: (String) -> Unit, modifier: Modifier) {
    if (players.isEmpty()) {
        Column(modifier = modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(PitchXIcons.Players, contentDescription = null, tint = PitchXColors.PitchXNeonGreen, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(12.dp))
            Text("No players saved yet.", color = PitchXColors.PitchXTextSecondary)
        }
    } else {
        LazyColumn(modifier = modifier, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(players, key = { it.id }) { player ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onPlayerClick(player.id) },
                    colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
                    border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(player.name, color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Stats →", color = PitchXColors.PitchXNeonGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
