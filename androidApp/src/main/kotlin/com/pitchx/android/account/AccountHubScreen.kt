package com.pitchx.android.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.components.BentoWideActionRow
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.android.ui.theme.PitchXIcons
import com.pitchx.shared.domain.model.social.PublicPlayerProfileBundle
import com.pitchx.shared.domain.model.social.UserProfile
import com.pitchx.shared.domain.repository.AuthState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountHubScreen(
    uiState: AccountHubUiState,
    onSelectMode: (AccountMode) -> Unit,
    onProfileChange: ((UserProfile) -> UserProfile) -> Unit,
    onSaveProfile: () -> Unit,
    onOpenUploadStats: () -> Unit,
    onOpenImportCricHeroes: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudSignIn: () -> Unit,
    onDismissUploadStats: () -> Unit,
    onSelectUploadFormat: (com.pitchx.shared.domain.model.scoring.MatchPreset) -> Unit,
    onUploadDraftChange: ((StatDraftState) -> StatDraftState) -> Unit,
    onSaveUploadedStats: () -> Unit,
    onDismissImportCricHeroes: () -> Unit,
    onImportRawChange: (String) -> Unit,
    onImportDraftChange: ((StatDraftState) -> StatDraftState) -> Unit,
    onParsePreview: () -> Unit,
    onConfirmImport: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    Scaffold(
        containerColor = PitchXColors.PitchXOledBlack,
        topBar = { AccountHubTopBar(onBack, onOpenSettings) }
    ) { padding ->
        AccountHubBody(
            uiState, onSelectMode, onProfileChange, onSaveProfile,
            onOpenUploadStats, onOpenImportCricHeroes, onOpenCloudSignIn,
            { cert -> CertificateCardRenderer.launchShareCertificate(context, cert, uiState.profile.displayName) },
            Modifier.fillMaxSize().padding(padding)
        )
    }
    AccountHubModals(
        uiState, onDismissUploadStats, onSelectUploadFormat, onUploadDraftChange, onSaveUploadedStats,
        onDismissImportCricHeroes, onImportRawChange, onImportDraftChange, onParsePreview, onConfirmImport
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountHubTopBar(onBack: () -> Unit, onOpenSettings: () -> Unit) {
    TopAppBar(
        title = { Text("Account", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
        navigationIcon = { TextButton(onClick = onBack) { Text("←", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp) } },
        actions = {
            IconButton(onClick = onOpenSettings) {
                Icon(PitchXIcons.Settings, contentDescription = "Settings", tint = PitchXColors.PitchXVoltGreen, modifier = Modifier.size(22.dp))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXOledBlack)
    )
}

@Composable
private fun AccountHubBody(
    uiState: AccountHubUiState,
    onSelectMode: (AccountMode) -> Unit,
    onProfileChange: ((UserProfile) -> UserProfile) -> Unit,
    onSaveProfile: () -> Unit,
    onOpenUploadStats: () -> Unit,
    onOpenImportCricHeroes: () -> Unit,
    onOpenCloudSignIn: () -> Unit,
    onShareCert: (com.pitchx.shared.domain.model.social.PlayerCertificate) -> Unit,
    modifier: Modifier
) {
    Column(modifier = modifier) {
        AccountModeTogglePill(uiState.mode, onSelectMode)
        if (uiState.mode == AccountMode.EDIT) {
            AccountEditBody(uiState, onProfileChange, onSaveProfile, onOpenUploadStats, onOpenImportCricHeroes, onOpenCloudSignIn)
        } else {
            val bundle = PublicPlayerProfileBundle(uiState.profile, uiState.verifiedStats, uiState.statRecords, uiState.certificates, false)
            PublicProfileScrollable(bundle, showFollowButton = false, onToggleFollow = {}, onShareCertificate = onShareCert)
        }
    }
}

@Composable
private fun AccountModeTogglePill(selected: AccountMode, onSelect: (AccountMode) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.Center) {
        Surface(color = PitchXColors.PitchXCardSurface, shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder)) {
            Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AccountMode.entries.forEach { mode ->
                    val active = mode == selected
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (active) PitchXColors.PitchXVoltGreen else Color.Transparent)
                            .clickable { onSelect(mode) }
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        Text(mode.label, color = if (active) Color.Black else PitchXColors.PitchXTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountEditBody(
    uiState: AccountHubUiState,
    onProfileChange: ((UserProfile) -> UserProfile) -> Unit,
    onSaveProfile: () -> Unit,
    onOpenUploadStats: () -> Unit,
    onOpenImportCricHeroes: () -> Unit,
    onOpenCloudSignIn: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CloudStatusStrip(uiState.authState, onOpenCloudSignIn)
        uiState.statusMessage?.let { Text(it, color = PitchXColors.PitchXVoltGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        EditProfileFormCard(uiState.profile, onProfileChange, onSaveProfile)
        BentoWideActionRow("Upload Career Stats", "Add Leather, Tennis or Box totals manually", PitchXIcons.CricketMatch, onClick = onOpenUploadStats)
        BentoWideActionRow("Import from CricHeroes", "Paste JSON/CSV export or quick-enter totals", PitchXIcons.Trophy, accentVolt = true, onClick = onOpenImportCricHeroes)
    }
}

@Composable
private fun CloudStatusStrip(authState: AuthState, onOpenAuth: () -> Unit) {
    val (title, sub) = when (authState) {
        is AuthState.SignedIn -> "Cloud Synced" to (authState.user.email ?: authState.user.id)
        AuthState.OfflineGuest -> "Offline Guest Mode" to "Tap to sign in for cloud sync & social feed"
        AuthState.SignedOut -> "Not Signed In" to "Tap to sign in with Supabase Auth"
    }
    BentoWideActionRow(title, sub, PitchXIcons.Sync, onClick = onOpenAuth)
}

@Composable
private fun EditProfileFormCard(profile: UserProfile, onChange: ((UserProfile) -> UserProfile) -> Unit, onSave: () -> Unit) {
    BentoInfoCard("EDIT PROFILE") {
        OutlinedTextField(value = profile.displayName, onValueChange = { v -> onChange { it.copy(displayName = v) } }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = profile.username, onValueChange = { v -> onChange { it.copy(username = v) } }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = profile.bio, onValueChange = { v -> onChange { it.copy(bio = v) } }, label = { Text("Bio") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = profile.city, onValueChange = { v -> onChange { it.copy(city = v) } }, label = { Text("City") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = profile.battingStyle, onValueChange = { v -> onChange { it.copy(battingStyle = v) } }, label = { Text("Batting Style") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = profile.bowlingStyle, onValueChange = { v -> onChange { it.copy(bowlingStyle = v) } }, label = { Text("Bowling Style") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Button(
            onClick = onSave, shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text("Save Profile", color = Color.Black, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun AccountHubModals(
    uiState: AccountHubUiState,
    onDismissUploadStats: () -> Unit,
    onSelectUploadFormat: (com.pitchx.shared.domain.model.scoring.MatchPreset) -> Unit,
    onUploadDraftChange: ((StatDraftState) -> StatDraftState) -> Unit,
    onSaveUploadedStats: () -> Unit,
    onDismissImport: () -> Unit,
    onImportRawChange: (String) -> Unit,
    onImportDraftChange: ((StatDraftState) -> StatDraftState) -> Unit,
    onParsePreview: () -> Unit,
    onConfirmImport: () -> Unit
) {
    if (uiState.showUploadSheet) {
        CareerStatsUploadSheet(uiState.uploadDraft, onSelectUploadFormat, onUploadDraftChange, onSaveUploadedStats, onDismissUploadStats)
    }
    if (uiState.showImportSheet) {
        CricHeroesImportSheet(uiState.importRawText, uiState.importDraft, uiState.importPreview, uiState.statusMessage, onImportRawChange, onImportDraftChange, onParsePreview, onConfirmImport, onDismissImport)
    }
}
