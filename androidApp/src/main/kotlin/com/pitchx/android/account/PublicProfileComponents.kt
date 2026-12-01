package com.pitchx.android.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.domain.engine.BattingCareerStats
import com.pitchx.shared.domain.engine.BowlingCareerStats
import com.pitchx.shared.domain.engine.PlayerCareerStats
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.social.*
import com.pitchx.shared.domain.repository.SocialFeedRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface PublicProfileUiState {
    data object Loading : PublicProfileUiState
    data class Error(val message: String) : PublicProfileUiState
    data class Content(val bundle: PublicPlayerProfileBundle) : PublicProfileUiState
}

class PublicUserProfileViewModel(
    private val socialFeedRepository: SocialFeedRepository,
    private val coroutineScope: CoroutineScope? = null
) : ViewModel() {
    private val scope get() = coroutineScope ?: viewModelScope
    private val _uiState = MutableStateFlow<PublicProfileUiState>(PublicProfileUiState.Loading)
    val uiState: StateFlow<PublicProfileUiState> = _uiState.asStateFlow()

    fun load(userId: String) {
        _uiState.value = PublicProfileUiState.Loading
        scope.launch {
            when (val res = socialFeedRepository.loadPublicProfile(userId)) {
                is PitchXResult.Success -> _uiState.value = PublicProfileUiState.Content(res.data)
                is PitchXResult.Failure -> _uiState.value = PublicProfileUiState.Error("Profile unavailable offline")
            }
        }
    }

    fun toggleFollow(userId: String) {
        scope.launch {
            val res = socialFeedRepository.toggleFollow(userId)
            if (res is PitchXResult.Success) {
                val cur = (_uiState.value as? PublicProfileUiState.Content)?.bundle ?: return@launch
                _uiState.value = PublicProfileUiState.Content(cur.copy(isFollowing = res.data))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicUserProfileScreen(
    uiState: PublicProfileUiState,
    onToggleFollow: (String) -> Unit,
    onShareCertificate: (PlayerCertificate) -> Unit = {},
    onBack: () -> Unit
) {
    val title = (uiState as? PublicProfileUiState.Content)?.bundle?.profile?.displayName ?: "Player Profile"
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
                PublicProfileUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = PitchXColors.PitchXVoltGreen)
                is PublicProfileUiState.Error -> Text(uiState.message, color = PitchXColors.PitchXTextSecondary, modifier = Modifier.align(Alignment.Center))
                is PublicProfileUiState.Content -> PublicProfileScrollable(uiState.bundle, true, { onToggleFollow(uiState.bundle.profile.userId) }, onShareCertificate)
            }
        }
    }
}

@Composable
fun PublicProfileScrollable(
    bundle: PublicPlayerProfileBundle,
    showFollowButton: Boolean,
    onToggleFollow: () -> Unit,
    onShareCertificate: (PlayerCertificate) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PublicProfileHeroCard(bundle.profile, showFollowButton, bundle.isFollowing, onToggleFollow)
        VerifiedStatsSection(bundle.verifiedStats)
        if (bundle.importedStats.isNotEmpty() && bundle.profile.showImportedStats) {
            ImportedStatsSection(bundle.importedStats)
        }
        if (bundle.certificates.isNotEmpty()) {
            CertificatesSectionRow(bundle.certificates, bundle.profile.displayName, onShareCertificate)
        }
    }
}

@Composable
fun PublicProfileHeroCard(
    profile: UserProfile,
    showFollowButton: Boolean,
    isFollowing: Boolean,
    onToggleFollow: () -> Unit
) {
    val brush = Brush.linearGradient(listOf(PitchXColors.PitchXMeshEmerald, PitchXColors.PitchXMeshTeal, PitchXColors.PitchXMeshEnd))
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(brush).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ProfileHeroTopRow(profile, showFollowButton, isFollowing, onToggleFollow)
        if (profile.bio.isNotBlank()) Text(profile.bio, color = Color(0xDDFFFFFF), fontSize = 13.sp)
        ProfileStyleChips(profile)
    }
}

@Composable
private fun ProfileHeroTopRow(profile: UserProfile, showFollow: Boolean, following: Boolean, onFollow: () -> Unit) {
    val initials = profile.displayName.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "PX" }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(modifier = Modifier.size(48.dp).background(Color(0x28FFFFFF), CircleShape), contentAlignment = Alignment.Center) {
            Text(initials, color = Color(0xFF00E676), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(profile.displayName, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Text("@${profile.username}${if (profile.city.isNotBlank()) " • ${profile.city}" else ""}", color = Color(0xB3FFFFFF), fontSize = 12.sp)
        }
        if (showFollow) {
            Button(
                onClick = onFollow,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (following) Color(0x33FFFFFF) else Color(0xFF00E676)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) { Text(if (following) "Following" else "Follow", color = if (following) Color.White else Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun ProfileStyleChips(profile: UserProfile) {
    val tags = listOfNotNull(
        profile.battingStyle.takeIf { it.isNotBlank() },
        profile.bowlingStyle.takeIf { it.isNotBlank() },
        if (profile.isProfilePublic) "Public Profile" else "Private Profile"
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tags.forEach { tag ->
            Box(modifier = Modifier.background(Color(0x22FFFFFF), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text(tag, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun VerifiedStatsSection(stats: PlayerCareerStats) {
    BentoInfoCard("PITCHX VERIFIED CAREER") {
        StatSummaryPairRow("Matches", "${stats.batting.matches}", "Runs", "${stats.batting.runs}")
        StatSummaryPairRow("High Score", stats.batting.highScoreLabel, "Strike Rate", "${((stats.batting.strikeRate * 10).toInt() / 10.0)}")
        StatSummaryPairRow("Wickets", "${stats.bowling.wickets}", "Best Bowling", stats.bowling.bestBowlingLabel)
        StatSummaryPairRow("Catches / RO", "${stats.catchesAndRunOuts}", "50s / 100s", "${stats.batting.fifties} / ${stats.batting.hundreds}")
    }
}

@Composable
private fun ImportedStatsSection(records: List<CareerStatRecord>) {
    records.forEach { r ->
        val badge = if (r.source == CareerStatSource.CRICHEROES_IMPORT) "CRICHEROES IMPORTED" else "SELF-REPORTED"
        val fmtLabel = r.format?.displayName ?: "All Formats"
        BentoInfoCard("$badge • $fmtLabel") {
            StatSummaryPairRow("Matches", "${r.matches}", "Innings", "${r.innings}")
            StatSummaryPairRow("Runs", "${r.runsScored}", "High Score", "${r.highScore}")
            StatSummaryPairRow("50s / 100s", "${r.fifties} / ${r.hundreds}", "4s / 6s", "${r.fours} / ${r.sixes}")
            StatSummaryPairRow("Wickets", "${r.wicketsTaken}", "Best / Econ", "${r.bestBowling} • ${r.economyRate}")
        }
    }
}

@Composable
fun CertificatesSectionRow(certs: List<PlayerCertificate>, playerName: String, onShare: (PlayerCertificate) -> Unit) {
    BentoInfoCard("CERTIFICATES & MILESTONES (${certs.size})") {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            certs.forEach { cert ->
                CertificateMiniCard(cert, playerName, onShare)
            }
        }
    }
}

@Composable
private fun CertificateMiniCard(cert: PlayerCertificate, playerName: String, onShare: (PlayerCertificate) -> Unit) {
    Surface(
        color = PitchXColors.PitchXCardElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        modifier = Modifier.width(200.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(cert.category.name, color = PitchXColors.PitchXVoltGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(cert.title, color = PitchXColors.PitchXTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            Text(cert.detail.ifBlank { playerName }, color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp, maxLines = 2)
            TextButton(onClick = { onShare(cert) }, contentPadding = PaddingValues(0.dp)) {
                Text("Share Certificate →", color = PitchXColors.PitchXVoltGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun BentoInfoCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = PitchXColors.PitchXVoltGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun StatSummaryPairRow(l1: String, v1: String, l2: String, v2: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(l1, color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp)
            Text(v1, color = PitchXColors.PitchXTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(l2, color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp)
            Text(v2, color = PitchXColors.PitchXTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}
