package com.pitchx.android.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.domain.engine.BattingCareerStats
import com.pitchx.shared.domain.engine.BowlingCareerStats
import com.pitchx.shared.domain.engine.CareerStatsAggregator
import com.pitchx.shared.domain.engine.CricHeroesImportParser
import com.pitchx.shared.domain.engine.PlayerCareerStats
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.ScoringResult
import com.pitchx.shared.domain.model.settings.ThemeMode
import com.pitchx.shared.domain.model.settings.UserPreferences
import com.pitchx.shared.domain.model.social.*
import com.pitchx.shared.domain.repository.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class AccountMode(val label: String) { EDIT("Edit Profile"), PREVIEW("Public Preview") }

data class StatDraftState(
    val format: MatchPreset = MatchPreset.BOX,
    val matches: String = "0",
    val innings: String = "0",
    val runs: String = "0",
    val highScore: String = "0",
    val fifties: String = "0",
    val hundreds: String = "0",
    val fours: String = "0",
    val sixes: String = "0",
    val wickets: String = "0",
    val bestBowling: String = "0/0",
    val economy: String = "0.0",
    val catches: String = "0"
) {
    fun toDomain(userId: String, source: CareerStatSource) = CareerStatRecord(
        id = "${source.name.lowercase()}_${format.name}",
        userId = userId,
        source = source,
        format = format,
        matches = matches.toIntOrNull() ?: 0,
        innings = innings.toIntOrNull() ?: 0,
        runsScored = runs.toIntOrNull() ?: 0,
        highScore = highScore.toIntOrNull() ?: 0,
        fifties = fifties.toIntOrNull() ?: 0,
        hundreds = hundreds.toIntOrNull() ?: 0,
        fours = fours.toIntOrNull() ?: 0,
        sixes = sixes.toIntOrNull() ?: 0,
        wicketsTaken = wickets.toIntOrNull() ?: 0,
        bestBowling = bestBowling.ifBlank { "0/0" },
        economyRate = economy.toDoubleOrNull() ?: 0.0,
        catches = catches.toIntOrNull() ?: 0
    )

    companion object {
        fun fromRecord(r: CareerStatRecord) = StatDraftState(
            format = r.format ?: MatchPreset.TENNIS,
            matches = "${r.matches}", innings = "${r.innings}", runs = "${r.runsScored}",
            highScore = "${r.highScore}", fifties = "${r.fifties}", hundreds = "${r.hundreds}",
            fours = "${r.fours}", sixes = "${r.sixes}", wickets = "${r.wicketsTaken}",
            bestBowling = r.bestBowling, economy = "${r.economyRate}", catches = "${r.catches}"
        )
    }
}

data class AccountHubUiState(
    val mode: AccountMode = AccountMode.EDIT,
    val authState: AuthState = AuthState.SignedOut,
    val profile: UserProfile = UserProfile("local_user", "pitchx_player", "PitchX Cricketer"),
    val verifiedStats: PlayerCareerStats = PlayerCareerStats("local_user", "PitchX Cricketer", null, BattingCareerStats(), BowlingCareerStats(), 0),
    val statRecords: List<CareerStatRecord> = emptyList(),
    val certificates: List<PlayerCertificate> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val showUploadSheet: Boolean = false,
    val uploadDraft: StatDraftState = StatDraftState(),
    val showImportSheet: Boolean = false,
    val importProfileUrl: String = "",
    val importStep: Int = 1,
    val showBrowserExtractor: Boolean = false,
    val clipboardDetectedText: String? = null,
    val importRawText: String = "",
    val importDraft: StatDraftState = StatDraftState(format = MatchPreset.TENNIS),
    val importPreview: CricHeroesImportPreview? = null,
    val statusMessage: String? = null,
    val exportedJsonEvent: String? = null
)

class AccountHubViewModel(
    private val accountProfileRepository: AccountProfileRepository,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val tournamentRepository: TournamentRepository,
    private val coroutineScope: CoroutineScope? = null
) : ViewModel() {

    private val scope get() = coroutineScope ?: viewModelScope
    private val _uiState = MutableStateFlow(AccountHubUiState())
    val uiState: StateFlow<AccountHubUiState> = _uiState.asStateFlow()

    init {
        scope.launch { accountProfileRepository.loadInitialData(); refreshVerifiedStats() }
        observeFlows()
    }

    private fun observeFlows() {
        scope.launch { accountProfileRepository.observeMyProfile().collect { p -> _uiState.update { it.copy(profile = p) }; refreshVerifiedStats() } }
        scope.launch { accountProfileRepository.observeCareerStatRecords().collect { r -> _uiState.update { it.copy(statRecords = r) } } }
        scope.launch { accountProfileRepository.observeCertificates().collect { c -> _uiState.update { it.copy(certificates = c) } } }
        scope.launch { settingsRepository.observePreferences().collect { pr -> _uiState.update { it.copy(preferences = pr) } } }
        scope.launch { authRepository.observeAuthState().collect { a -> _uiState.update { it.copy(authState = a) } } }
    }

    private suspend fun refreshVerifiedStats() {
        val p = _uiState.value.profile
        val matches = (tournamentRepository.getCompletedMatchStates() as? ScoringResult.Success)?.value.orEmpty()
        val stats = CareerStatsAggregator.aggregate(p.userId, p.displayName, matches, null)
        _uiState.update { it.copy(verifiedStats = stats) }
    }

    fun selectMode(mode: AccountMode) = _uiState.update { it.copy(mode = mode) }
    fun updateProfileDraft(transform: (UserProfile) -> UserProfile) = _uiState.update { it.copy(profile = transform(it.profile), statusMessage = null) }

    fun saveProfile() {
        scope.launch {
            val res = accountProfileRepository.saveProfile(_uiState.value.profile)
            val msg = if (res is PitchXResult.Success) "Profile saved" else "Failed to save profile"
            _uiState.update { it.copy(statusMessage = msg) }
        }
    }

    fun openUploadSheet() {
        val fmt = MatchPreset.BOX
        _uiState.update { it.copy(showUploadSheet = true, uploadDraft = prefillDraft(fmt, CareerStatSource.MANUAL, it.statRecords)) }
    }

    fun dismissUploadSheet() = _uiState.update { it.copy(showUploadSheet = false) }
    fun updateUploadDraft(transform: (StatDraftState) -> StatDraftState) = _uiState.update { it.copy(uploadDraft = transform(it.uploadDraft)) }

    fun selectUploadFormat(format: MatchPreset) {
        _uiState.update { it.copy(uploadDraft = prefillDraft(format, CareerStatSource.MANUAL, it.statRecords)) }
    }

    fun saveUploadedStats() {
        val st = _uiState.value
        scope.launch {
            accountProfileRepository.upsertCareerStatRecord(st.uploadDraft.toDomain(st.profile.userId, CareerStatSource.MANUAL))
            _uiState.update { it.copy(showUploadSheet = false, statusMessage = "Career stats saved") }
        }
    }

    fun openImportSheet() = _uiState.update {
        it.copy(showImportSheet = true, importStep = 1, showBrowserExtractor = false, importPreview = null, statusMessage = null)
    }

    fun dismissImportSheet() = _uiState.update {
        it.copy(showImportSheet = false, showBrowserExtractor = false, importPreview = null)
    }

    fun updateImportUrl(url: String) = _uiState.update { it.copy(importProfileUrl = url, statusMessage = null) }
    fun setImportStep(step: Int) = _uiState.update { it.copy(importStep = step, statusMessage = null) }
    fun updateImportRawText(raw: String) = _uiState.update { it.copy(importRawText = raw, importPreview = null) }
    fun updateImportDraft(transform: (StatDraftState) -> StatDraftState) = _uiState.update { it.copy(importDraft = transform(it.importDraft), importPreview = null) }
    fun selectImportFormat(format: MatchPreset) = updateImportDraft { it.copy(format = format) }
    fun dismissBrowserExtractor() = _uiState.update { it.copy(showBrowserExtractor = false) }

    fun openBrowserExtractor() {
        val url = _uiState.value.importProfileUrl.trim()
        if (!CricHeroesImportParser.isValidCricHeroesUrl(url)) {
            _uiState.update { it.copy(statusMessage = "Enter a valid cricheroes.com or cricheroes.in profile link") }
            return
        }
        _uiState.update { it.copy(importProfileUrl = url, showBrowserExtractor = true, importStep = 2, statusMessage = null) }
    }

    fun onBrowserTextExtracted(rawText: String, closeAfter: Boolean) {
        if (closeAfter) _uiState.update { it.copy(showBrowserExtractor = false) }
        applyExtractedStats(rawText, "Extracted stats from CricHeroes. Review and save.")
    }

    fun checkClipboardForStats(clipText: String?) {
        val raw = clipText?.trim().orEmpty()
        if (raw.isEmpty()) return
        val uid = _uiState.value.profile.userId
        val valid = CricHeroesImportParser.parse(raw, null, uid, 0L).isSuccess
        _uiState.update { it.copy(clipboardDetectedText = if (valid) raw else null) }
    }

    fun applyClipboardAutoFill() {
        val clip = _uiState.value.clipboardDetectedText ?: return
        _uiState.update { it.copy(clipboardDetectedText = null) }
        applyExtractedStats(clip, "Auto-filled stats from clipboard. Review and save.")
    }

    private fun applyExtractedStats(rawText: String, successMsg: String) {
        val uid = _uiState.value.profile.userId
        val res = CricHeroesImportParser.parse(rawText, null, uid, System.currentTimeMillis())
        res.fold(
            onSuccess = { preview ->
                val draft = preview.records.firstOrNull()?.let { StatDraftState.fromRecord(it) } ?: _uiState.value.importDraft
                _uiState.update { it.copy(importStep = 3, importRawText = rawText, importDraft = draft, importPreview = preview, statusMessage = successMsg) }
            },
            onFailure = {
                _uiState.update { it.copy(importStep = 3, importRawText = rawText, statusMessage = "Could not detect stats cleanly — edit fields or paste JSON/CSV") }
            }
        )
    }

    fun parseCricHeroesPreview() {
        val st = _uiState.value
        scope.launch {
            val manual = if (st.importRawText.isBlank()) st.importDraft.toDomain(st.profile.userId, CareerStatSource.CRICHEROES_IMPORT) else null
            when (val res = accountProfileRepository.importCricHeroesData(st.importRawText, manual)) {
                is PitchXResult.Success -> _uiState.update { it.copy(importPreview = res.data, statusMessage = null) }
                is PitchXResult.Failure -> _uiState.update { it.copy(statusMessage = res.error.toString()) }
            }
        }
    }

    fun saveDirectImportedStats() {
        val st = _uiState.value
        val record = st.importDraft.toDomain(st.profile.userId, CareerStatSource.CRICHEROES_IMPORT)
        scope.launch {
            when (val res = accountProfileRepository.importCricHeroesData("", record)) {
                is PitchXResult.Success -> {
                    accountProfileRepository.confirmCricHeroesImport(res.data)
                    _uiState.update {
                        it.copy(showImportSheet = false, showBrowserExtractor = false, importStep = 1, importPreview = null, statusMessage = "Imported ${res.data.records.size} CricHeroes record(s)")
                    }
                }
                is PitchXResult.Failure -> _uiState.update { it.copy(statusMessage = res.error.toString()) }
            }
        }
    }

    fun confirmCricHeroesImport() {
        val preview = _uiState.value.importPreview ?: return
        scope.launch {
            accountProfileRepository.confirmCricHeroesImport(preview)
            _uiState.update { it.copy(showImportSheet = false, showBrowserExtractor = false, importStep = 1, importPreview = null, statusMessage = "Imported ${preview.records.size} CricHeroes record(s)") }
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        scope.launch { settingsRepository.updateThemeMode(mode) }
    }

    fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        scope.launch { settingsRepository.updatePreferences(transform(_uiState.value.preferences)) }
    }

    fun togglePrivacySetting(transform: (UserProfile) -> UserProfile) {
        scope.launch {
            val next = transform(_uiState.value.profile)
            _uiState.update { it.copy(profile = next) }
            accountProfileRepository.saveProfile(next)
        }
    }

    fun exportUserDataJson() {
        scope.launch {
            val res = accountProfileRepository.exportUserDataJson()
            if (res is PitchXResult.Success) _uiState.update { it.copy(exportedJsonEvent = res.data) }
        }
    }

    fun consumeExportedJson() = _uiState.update { it.copy(exportedJsonEvent = null) }

    fun signOut() {
        scope.launch { authRepository.signOut(); _uiState.update { it.copy(statusMessage = "Signed out") } }
    }

    private fun prefillDraft(fmt: MatchPreset, src: CareerStatSource, list: List<CareerStatRecord>): StatDraftState {
        val match = list.firstOrNull { it.source == src && it.format == fmt } ?: return StatDraftState(format = fmt)
        return StatDraftState(
            fmt, "${match.matches}", "${match.innings}", "${match.runsScored}", "${match.highScore}",
            "${match.fifties}", "${match.hundreds}", "${match.fours}", "${match.sixes}",
            "${match.wicketsTaken}", match.bestBowling, "${match.economyRate}", "${match.catches}"
        )
    }
}
