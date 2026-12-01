package com.pitchx.android.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchx.shared.domain.engine.DashboardProjector
import com.pitchx.shared.domain.engine.DashboardUiModel
import com.pitchx.shared.domain.model.scoring.ScoringResult
import com.pitchx.shared.domain.repository.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class HomeDashboardScreenState(
    val dashboard: DashboardUiModel = DashboardUiModel(),
    val authState: AuthState = AuthState.SignedOut,
    val syncStatus: SyncStatus = SyncStatus(),
    val syncMessage: String? = null,
    val showWatchDialog: Boolean = false
)

class HomeDashboardViewModel(
    private val matchScoringRepository: MatchScoringRepository,
    private val tournamentRepository: TournamentRepository,
    private val playerRepository: PlayerRepository,
    private val authRepository: AuthRepository,
    private val matchSyncRepository: MatchSyncRepository,
    private val coroutineScope: CoroutineScope? = null
) : ViewModel() {

    private val scope get() = coroutineScope ?: viewModelScope
    private val _uiState = MutableStateFlow(HomeDashboardScreenState())
    val uiState: StateFlow<HomeDashboardScreenState> = _uiState.asStateFlow()

    private val _spectatorMatchId = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val spectatorMatchId: SharedFlow<String> = _spectatorMatchId.asSharedFlow()

    private val playerCount = MutableStateFlow(0)

    init {
        refreshPlayersCount()
        observeDashboard()
        observeCloud()
    }

    fun refreshPlayersCount() {
        scope.launch {
            val res = playerRepository.getAllPlayers()
            if (res is ScoringResult.Success) {
                playerCount.value = res.value.size
            }
        }
    }

    private fun observeDashboard() {
        scope.launch {
            combine(
                matchScoringRepository.observeMatchSummaries(),
                tournamentRepository.observeTournaments(),
                playerCount
            ) { matches, tournaments, players ->
                DashboardProjector.project(matches, tournaments, players)
            }.collect { model ->
                _uiState.update { it.copy(dashboard = model) }
            }
        }
    }

    private fun observeCloud() {
        scope.launch {
            authRepository.getCurrentUser()
            authRepository.observeAuthState().collect { auth ->
                _uiState.update { it.copy(authState = auth) }
            }
        }
        scope.launch {
            matchSyncRepository.refreshSyncStatus()
            matchSyncRepository.observeSyncStatus().collect { sync ->
                _uiState.update { it.copy(syncStatus = sync) }
            }
        }
    }

    fun syncNow() {
        scope.launch {
            val msg = when (val res = matchSyncRepository.pushPendingChanges()) {
                is SyncResult.Success -> "Synced ${res.pushedMatches} matches, ${res.pushedEvents} events"
                SyncResult.OfflineOrUnconfigured -> "Offline mode: saved locally"
                is SyncResult.Failure -> "Sync failed: ${res.message}"
            }
            _uiState.update { it.copy(syncMessage = msg) }
        }
    }

    fun openWatchDialog() = _uiState.update { it.copy(showWatchDialog = true, syncMessage = null) }
    fun dismissWatchDialog() = _uiState.update { it.copy(showWatchDialog = false) }

    fun watchPublicMatch(matchId: String) {
        val trimmed = matchId.trim()
        if (trimmed.isBlank()) return
        scope.launch {
            when (val res = matchSyncRepository.pullMatchEvents(trimmed)) {
                is SyncResult.Success -> {
                    _uiState.update { it.copy(showWatchDialog = false) }
                    _spectatorMatchId.tryEmit(trimmed)
                }
                SyncResult.OfflineOrUnconfigured -> _uiState.update { it.copy(syncMessage = "Cloud sync not configured") }
                is SyncResult.Failure -> _uiState.update { it.copy(syncMessage = res.message) }
            }
        }
    }
}
