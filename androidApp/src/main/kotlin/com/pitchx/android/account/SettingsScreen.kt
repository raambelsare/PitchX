package com.pitchx.android.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.pitchx.shared.domain.model.settings.ThemeMode
import com.pitchx.shared.domain.model.settings.UserPreferences
import com.pitchx.shared.domain.model.social.UserProfile
import com.pitchx.shared.domain.repository.AuthState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: AccountHubUiState,
    onSelectTheme: (ThemeMode) -> Unit,
    onOpenImportCricHeroes: () -> Unit,
    onPrivacyChange: ((UserProfile) -> UserProfile) -> Unit,
    onPreferencesChange: ((UserPreferences) -> UserPreferences) -> Unit,
    onExportJson: () -> Unit,
    onConsumeExportedJson: () -> Unit,
    onSignOutOrSignIn: () -> Unit,
    onDismissImport: () -> Unit,
    onImportRawChange: (String) -> Unit,
    onImportDraftChange: ((StatDraftState) -> StatDraftState) -> Unit,
    onParsePreview: () -> Unit,
    onConfirmImport: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(uiState.exportedJsonEvent) {
        uiState.exportedJsonEvent?.let {
            CertificateCardRenderer.launchShareJson(context, it)
            onConsumeExportedJson()
        }
    }
    Scaffold(
        containerColor = PitchXColors.PitchXOledBlack,
        topBar = { SettingsTopBar(onBack) }
    ) { padding ->
        SettingsBody(
            uiState, onSelectTheme, onOpenImportCricHeroes, onPrivacyChange, onPreferencesChange,
            onExportJson, onSignOutOrSignIn, { cert -> CertificateCardRenderer.launchShareCertificate(context, cert, uiState.profile.displayName) },
            Modifier.fillMaxSize().padding(padding)
        )
    }
    if (uiState.showImportSheet) {
        CricHeroesImportSheet(uiState.importRawText, uiState.importDraft, uiState.importPreview, uiState.statusMessage, onImportRawChange, onImportDraftChange, onParsePreview, onConfirmImport, onDismissImport)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsTopBar(onBack: () -> Unit) {
    TopAppBar(
        title = { Text("Settings", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
        navigationIcon = { TextButton(onClick = onBack) { Text("←", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp) } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXOledBlack)
    )
}

@Composable
private fun SettingsBody(
    uiState: AccountHubUiState,
    onSelectTheme: (ThemeMode) -> Unit,
    onOpenImportCricHeroes: () -> Unit,
    onPrivacyChange: ((UserProfile) -> UserProfile) -> Unit,
    onPreferencesChange: ((UserPreferences) -> UserPreferences) -> Unit,
    onExportJson: () -> Unit,
    onSignOutOrSignIn: () -> Unit,
    onShareCertificate: (com.pitchx.shared.domain.model.social.PlayerCertificate) -> Unit,
    modifier: Modifier
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AppearanceSection(uiState.preferences.themeMode, onSelectTheme)
        BentoWideActionRow("Import from CricHeroes", "Import historical stats & earned badges", PitchXIcons.Trophy, onClick = onOpenImportCricHeroes)
        if (uiState.certificates.isNotEmpty()) CertificatesSectionRow(uiState.certificates, uiState.profile.displayName, onShareCertificate)
        PrivacySettingsCard(uiState.profile, onPrivacyChange)
        ScoringAndAppPreferencesCard(uiState.preferences, uiState.authState, onPreferencesChange, onExportJson, onSignOutOrSignIn)
    }
}

@Composable
private fun AppearanceSection(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val options = listOf(ThemeMode.OLED_DARK to "OLED Dark", ThemeMode.LIGHT to "Light", ThemeMode.SYSTEM to "System")
    BentoInfoCard("APPEARANCE") {
        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(PitchXColors.PitchXCardElevated).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (mode, label) ->
                val active = selected == mode
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (active) PitchXColors.PitchXVoltGreen else Color.Transparent).clickable { onSelect(mode) }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) { Text(label, color = if (active) Color.Black else PitchXColors.PitchXTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun PrivacySettingsCard(profile: UserProfile, onPrivacyChange: ((UserProfile) -> UserProfile) -> Unit) {
    BentoInfoCard("PRIVACY & PROFILE VISIBILITY") {
        SettingsToggleRow("Public Profile", profile.isProfilePublic) { v -> onPrivacyChange { it.copy(isProfilePublic = v) } }
        SettingsToggleRow("Show Imported & Self-Reported Stats", profile.showImportedStats) { v -> onPrivacyChange { it.copy(showImportedStats = v) } }
        SettingsToggleRow("Allow Followers", profile.allowFollowers) { v -> onPrivacyChange { it.copy(allowFollowers = v) } }
    }
}

@Composable
private fun ScoringAndAppPreferencesCard(
    prefs: UserPreferences,
    authState: AuthState,
    onPrefsChange: ((UserPreferences) -> UserPreferences) -> Unit,
    onExportJson: () -> Unit,
    onSignOutOrSignIn: () -> Unit
) {
    BentoInfoCard("SCORING & APP PREFERENCES") {
        SettingsToggleRow("Haptic Feedback on Ball Tap", prefs.hapticScoring) { v -> onPrefsChange { it.copy(hapticScoring = v) } }
        SettingsToggleRow("Wi-Fi Only Sync", prefs.autoSyncWifiOnly) { v -> onPrefsChange { it.copy(autoSyncWifiOnly = v) } }
        SettingsToggleRow("Follower Match Notifications", prefs.notifyFollowerMatches) { v -> onPrefsChange { it.copy(notifyFollowerMatches = v) } }
        OutlinedButton(onClick = onExportJson, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) {
            Text("Export My Data (JSON)", color = PitchXColors.PitchXVoltGreen, fontWeight = FontWeight.Bold)
        }
        val isSignedIn = authState is AuthState.SignedIn
        Button(
            onClick = onSignOutOrSignIn, shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (isSignedIn) PitchXColors.PitchXAccentRed else PitchXColors.PitchXVoltGreen),
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) { Text(if (isSignedIn) "Sign Out" else "Sign In / Cloud Sync", color = if (isSignedIn) Color.White else Color.Black, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun SettingsToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = PitchXColors.PitchXTextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = PitchXColors.PitchXVoltGreen)
        )
    }
}
