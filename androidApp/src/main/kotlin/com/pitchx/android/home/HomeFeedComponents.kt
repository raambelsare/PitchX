package com.pitchx.android.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.android.ui.theme.PitchXIcons
import com.pitchx.shared.domain.model.social.FeedMatchItem
import com.pitchx.shared.domain.model.social.LinkedParticipant
import com.pitchx.shared.domain.model.social.UserProfile

@Composable
fun HomeModeTogglePill(
    selectedTab: HomeTopTab,
    onSelectTab: (HomeTopTab) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.Center) {
        Surface(
            color = PitchXColors.PitchXCardSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder)
        ) {
            Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                HomeTopTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    val bg = if (selected) PitchXColors.PitchXVoltGreen else Color.Transparent
                    val txt = if (selected) Color.Black else PitchXColors.PitchXTextSecondary
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(bg).clickable { onSelectTab(tab) }.padding(horizontal = 20.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(tab.label, color = txt, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun HomeFeedBody(
    uiState: HomeDashboardScreenState,
    onOpenFindPlayers: () -> Unit,
    onOpenScorecard: (String) -> Unit,
    onOpenPlayerProfile: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FindPlayersLaunchRow(uiState.followingIds.size, onOpenFindPlayers)
        if (uiState.isFeedLoading) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PitchXColors.PitchXVoltGreen)
            }
        } else if (uiState.feedItems.isEmpty() || uiState.followingIds.isEmpty()) {
            FeedEmptyBentoCard(onOpenFindPlayers)
        } else {
            uiState.feedItems.forEach { item ->
                FeedMatchCard(item, onOpenScorecard, onOpenPlayerProfile)
            }
        }
    }
}

@Composable
private fun FindPlayersLaunchRow(followingCount: Int, onClick: () -> Unit) {
    Surface(
        color = PitchXColors.PitchXCardSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(PitchXIcons.Search, contentDescription = null, tint = PitchXColors.PitchXVoltGreen, modifier = Modifier.size(18.dp))
            Text("Find & Follow Players", color = PitchXColors.PitchXTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("$followingCount following", color = PitchXColors.PitchXVoltGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FeedEmptyBentoCard(onFindPlayers: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(PitchXIcons.Players, contentDescription = null, tint = PitchXColors.PitchXVoltGreen, modifier = Modifier.size(40.dp))
            Text("Follow teammates to see their matches, stats & scorecards here", color = PitchXColors.PitchXTextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center)
            Button(
                onClick = onFindPlayers,
                colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(48.dp)
            ) { Text("Find Players", color = Color.Black, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun FeedMatchCard(
    item: FeedMatchItem,
    onOpenScorecard: (String) -> Unit,
    onOpenPlayerProfile: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FeedMatchHeaderRow(item)
            Text(item.title, color = PitchXColors.PitchXTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (item.teamAScore.isNotBlank() || item.teamBScore.isNotBlank()) {
                Text("${item.teamAScore} • ${item.teamBScore}", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
            }
            Text(item.resultSummary, color = PitchXColors.PitchXVoltGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (item.participants.isNotEmpty()) FeedParticipantsRow(item.participants, onOpenPlayerProfile)
            OutlinedButton(
                onClick = { onOpenScorecard(item.matchId) },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
                modifier = Modifier.fillMaxWidth().height(44.dp)
            ) { Text("View Scorecard", color = PitchXColors.PitchXVoltGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun FeedMatchHeaderRow(item: FeedMatchItem) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.background(PitchXColors.PitchXCardElevated, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(item.format.name, color = PitchXColors.PitchXVoltGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Text("MATCH FEED", color = PitchXColors.PitchXTextSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun FeedParticipantsRow(participants: List<LinkedParticipant>, onOpenProfile: (String) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        participants.forEach { p ->
            val uid = p.linkedUserId
            val bg = if (uid != null) PitchXColors.PitchXCardElevated else PitchXColors.PitchXCardSurface
            val border = if (uid != null) PitchXColors.PitchXVoltGreen.copy(alpha = 0.45f) else PitchXColors.PitchXHairlineBorder
            Surface(
                color = bg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, border),
                modifier = if (uid != null) Modifier.clickable { onOpenProfile(uid) } else Modifier
            ) {
                Text(
                    text = "${p.playerName} (${p.runsScored}r, ${p.wicketsTaken}w)",
                    color = if (uid != null) PitchXColors.PitchXTextPrimary else PitchXColors.PitchXTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = if (uid != null) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindPlayersModalSheet(
    query: String,
    results: List<UserProfile>,
    followingIds: Set<String>,
    onQueryChange: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = PitchXColors.PitchXCardSurface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Find & Follow Players", color = PitchXColors.PitchXTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(value = query, onValueChange = onQueryChange, label = { Text("Search PitchX username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            FindPlayersResultsList(results, followingIds, onToggleFollow, onOpenProfile)
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FindPlayersResultsList(
    results: List<UserProfile>,
    followingIds: Set<String>,
    onToggleFollow: (String) -> Unit,
    onOpenProfile: (String) -> Unit
) {
    if (results.isEmpty()) {
        Text("No matching public PitchX profiles yet.", color = PitchXColors.PitchXTextSecondary, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
        return
    }
    LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(results, key = { it.userId }) { user ->
            val following = user.userId in followingIds
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(PitchXColors.PitchXCardElevated).clickable { onOpenProfile(user.userId) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(user.displayName, color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("@${user.username}", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
                }
                Button(
                    onClick = { onToggleFollow(user.userId) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (following) PitchXColors.PitchXCardSurface else PitchXColors.PitchXVoltGreen)
                ) { Text(if (following) "Following" else "Follow", color = if (following) PitchXColors.PitchXTextPrimary else Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
