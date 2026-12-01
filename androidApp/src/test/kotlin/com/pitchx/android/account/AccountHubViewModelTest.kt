package com.pitchx.android.account

import com.pitchx.shared.core.result.PitchXError
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.domain.engine.CricHeroesImportParser
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.model.settings.ThemeMode
import com.pitchx.shared.domain.model.settings.UserPreferences
import com.pitchx.shared.domain.model.social.*
import com.pitchx.shared.domain.model.tournament.*
import com.pitchx.shared.domain.repository.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountHubViewModelTest {

    private class FakeAccountRepo : AccountProfileRepository {
        val profile = MutableStateFlow(UserProfile("local_user", "player1", "Player One"))
        val records = MutableStateFlow<List<CareerStatRecord>>(emptyList())
        val certs = MutableStateFlow<List<PlayerCertificate>>(emptyList())
        override fun observeMyProfile() = profile.asStateFlow()
        override fun observeCareerStatRecords() = records.asStateFlow()
        override fun observeCertificates() = certs.asStateFlow()
        override suspend fun loadInitialData() {}
        override suspend fun saveProfile(profile: UserProfile): PitchXResult<UserProfile> {
            this.profile.value = profile
            return PitchXResult.Success(profile)
        }
        override suspend fun upsertCareerStatRecord(record: CareerStatRecord): PitchXResult<Unit> {
            records.value = records.value + record
            return PitchXResult.Success(Unit)
        }
        override suspend fun importCricHeroesData(rawInput: String?, manualFallback: CareerStatRecord?) =
            CricHeroesImportParser.parse(rawInput, manualFallback, profile.value.userId, 100L).fold(
                onSuccess = { PitchXResult.Success(it) },
                onFailure = { PitchXResult.Failure(PitchXError.Domain(it.message ?: "err")) }
            )
        override suspend fun confirmCricHeroesImport(preview: CricHeroesImportPreview): PitchXResult<Unit> {
            records.value = records.value + preview.records
            certs.value = certs.value + preview.certificates
            return PitchXResult.Success(Unit)
        }
        override suspend fun addCertificate(certificate: PlayerCertificate) = PitchXResult.Success(Unit)
        override suspend fun exportUserDataJson() = PitchXResult.Success("""{"username":"${profile.value.username}"}""")
    }

    private class FakeSettingsRepo : SettingsRepository {
        val prefs = MutableStateFlow(UserPreferences())
        override fun observePreferences() = prefs.asStateFlow()
        override suspend fun getPreferences() = prefs.value
        override suspend fun updateThemeMode(mode: ThemeMode) { prefs.value = prefs.value.copy(themeMode = mode) }
        override suspend fun updatePreferences(preferences: UserPreferences) { prefs.value = preferences }
        override suspend fun syncWithRemote() {}
    }

    private class FakeAuthRepo : AuthRepository {
        override fun observeAuthState(): Flow<AuthState> = MutableStateFlow(AuthState.OfflineGuest)
        override suspend fun getCurrentUser(): AuthUser? = null
        override suspend fun continueAsOfflineGuest() = PitchXResult.Success(Unit)
        override suspend fun signInWithEmail(email: String, password: String) = PitchXResult.Failure(PitchXError.Auth("stub"))
        override suspend fun signUpWithEmail(email: String, password: String) = PitchXResult.Failure(PitchXError.Auth("stub"))
        override suspend fun sendEmailOtp(email: String) = PitchXResult.Success(Unit)
        override suspend fun verifyEmailOtp(email: String, otp: String) = PitchXResult.Failure(PitchXError.Auth("stub"))
        override suspend fun signInWithGoogle(idToken: String, nonce: String?) = PitchXResult.Failure(PitchXError.Auth("stub"))
        override suspend fun signInWithApple(idToken: String, nonce: String?) = PitchXResult.Failure(PitchXError.Auth("stub"))
        override suspend fun signOut() = PitchXResult.Success(Unit)
    }

    private class FakeTournRepo : TournamentRepository {
        override fun observeTournaments(): Flow<List<Tournament>> = MutableStateFlow(emptyList())
        override suspend fun getTournament(id: String) = ScoringResult.Failure(ScoringError.MatchNotFound(id))
        override suspend fun createTournament(name: String, format: TournamentFormat, preset: MatchPreset, teams: List<String>) = ScoringResult.Failure(ScoringError.MatchNotFound(name))
        override suspend fun deleteTournament(id: String) = ScoringResult.Success(Unit)
        override fun observeFixtures(tournamentId: String): Flow<List<TournamentFixture>> = MutableStateFlow(emptyList())
        override suspend fun linkFixtureToMatch(fixtureId: String, tournamentId: String, matchId: String) = ScoringResult.Success(Unit)
        override suspend fun getTournamentMatches(tournamentId: String) = ScoringResult.Success(emptyList<MatchState>())
        override suspend fun getCompletedMatchStates() = ScoringResult.Success(emptyList<MatchState>())
    }

    @Test
    fun editPreviewModeStatsImportAndThemeSwitchWorkEndToEnd() = runTest(UnconfinedTestDispatcher()) {
        val settingsRepo = FakeSettingsRepo()
        val vm = AccountHubViewModel(FakeAccountRepo(), settingsRepo, FakeAuthRepo(), FakeTournRepo(), backgroundScope)

        vm.selectMode(AccountMode.PREVIEW)
        assertEquals(AccountMode.PREVIEW, vm.uiState.value.mode)

        vm.updateProfileDraft { it.copy(displayName = "Virat Kohli", username = "vk18") }
        vm.saveProfile()
        assertEquals("vk18", vm.uiState.value.profile.username)

        vm.updateImportRawText("""{"format":"BOX","matches":10,"runs":310,"highScore":75,"fifties":2,"wickets":4}""")
        vm.parseCricHeroesPreview()
        assertNotNull(vm.uiState.value.importPreview)
        vm.confirmCricHeroesImport()
        assertEquals(1, vm.uiState.value.statRecords.size)
        assertTrue(vm.uiState.value.certificates.any { it.title == "50+ Knock" })

        vm.updateThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, vm.uiState.value.preferences.themeMode)

        vm.exportUserDataJson()
        assertTrue(vm.uiState.value.exportedJsonEvent?.contains("vk18") == true)
    }

    @Test
    fun browserLinkValidationAndAutoFillPopulateReviewAndSave() = runTest(UnconfinedTestDispatcher()) {
        val vm = AccountHubViewModel(FakeAccountRepo(), FakeSettingsRepo(), FakeAuthRepo(), FakeTournRepo(), backgroundScope)
        vm.openImportSheet()
        vm.updateImportUrl("https://evil.com/player")
        vm.openBrowserExtractor()
        assertFalse(vm.uiState.value.showBrowserExtractor)
        assertTrue(vm.uiState.value.statusMessage?.contains("cricheroes") == true)

        vm.updateImportUrl("https://cricheroes.com/player-profile/101/Rohit")
        vm.openBrowserExtractor()
        assertTrue(vm.uiState.value.showBrowserExtractor)
        assertEquals(2, vm.uiState.value.importStep)

        vm.onBrowserTextExtracted("Matches: 22  Innings: 20  Runs: 640  HS: 91*  Wickets: 12  Best: 3/18", true)
        assertFalse(vm.uiState.value.showBrowserExtractor)
        assertEquals(3, vm.uiState.value.importStep)
        assertEquals("640", vm.uiState.value.importDraft.runs)
        assertEquals("91", vm.uiState.value.importDraft.highScore)
        assertEquals("3/18", vm.uiState.value.importDraft.bestBowling)

        vm.saveDirectImportedStats()
        assertFalse(vm.uiState.value.showImportSheet)
        assertTrue(vm.uiState.value.statRecords.any { it.runsScored == 640 && it.source == CareerStatSource.CRICHEROES_IMPORT })
    }
}
