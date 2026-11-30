package com.pitchx.android.matches

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchx.shared.domain.model.scoring.MatchResult
import com.pitchx.shared.domain.model.scoring.MatchStatus
import com.pitchx.shared.domain.model.scoring.MatchSummary
import com.pitchx.shared.domain.model.scoring.ScoringResult
import com.pitchx.shared.domain.repository.AuthRepository
import com.pitchx.shared.domain.repository.AuthState
import com.pitchx.shared.domain.repository.MatchScoringRepository
import com.pitchx.shared.domain.repository.MatchSyncRepository
import com.pitchx.shared.domain.repository.SyncResult
import com.pitchx.shared.domain.repository.SyncStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class DeleteMatchConfirmation(
    val matchId: String,
    val title: String
)

sealed interface MatchListUiState {
    data object Loading : MatchListUiState
    data object Empty : MatchListUiState
    data class Content(
        val matches: List<MatchSummaryUiModel>,
        val pendingDelete: DeleteMatchConfirmation? = null
    ) : MatchListUiState
    data class Error(val message: String) : MatchListUiState
}

data class MatchSummaryUiModel(
    val matchId: String,
    val title: String,
    val formatLabel: String,
    val status: MatchStatus,
    val scoreSummary: String?,
    val actionLabel: String
)

class MatchListViewModel(
    private val matchScoringRepository: MatchScoringRepository,
    private val coroutineScope: kotlinx.coroutines.CoroutineScope? = null,
    private val authRepository: AuthRepository? = null,
    private val matchSyncRepository: MatchSyncRepository? = null
) : ViewModel() {

    private val scope get() = coroutineScope ?: viewModelScope
    private val _uiState = MutableStateFlow<MatchListUiState>(MatchListUiState.Loading)
    val uiState: StateFlow<MatchListUiState> = _uiState.asStateFlow()

    private val _syncStatus = MutableStateFlow(SyncStatus())
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val _authState = MutableStateFlow<AuthState>(AuthState.SignedOut)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _showWatchDialog = MutableStateFlow(false)
    val showWatchDialog: StateFlow<Boolean> = _showWatchDialog.asStateFlow()

    private val _spectatorMatchId = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val spectatorMatchId: SharedFlow<String> = _spectatorMatchId.asSharedFlow()

    private var pendingDelete: DeleteMatchConfirmation? = null
    private var observeJob: Job? = null

    init {
        observeMatches()
        observeCloudState()
    }

    private fun observeCloudState() {
        authRepository?.let { repo ->
            scope.launch {
                repo.getCurrentUser()
                repo.observeAuthState().collect { _authState.value = it }
            }
        }
        matchSyncRepository?.let { sync ->
            scope.launch {
                sync.refreshSyncStatus()
                sync.observeSyncStatus().collect { _syncStatus.value = it }
            }
        }
    }

    fun syncNow() {
        val sync = matchSyncRepository ?: return
        scope.launch {
            _syncMessage.value = when (val res = sync.pushPendingChanges()) {
                is SyncResult.Success -> "Synced ${res.pushedMatches} matches, ${res.pushedEvents} events"
                SyncResult.OfflineOrUnconfigured -> "Offline mode: changes saved locally"
                is SyncResult.Failure -> "Sync failed: ${res.message}"
            }
        }
    }

    fun openWatchDialog() { _showWatchDialog.value = true; _syncMessage.value = null }
    fun dismissWatchDialog() { _showWatchDialog.value = false }
    fun clearSyncMessage() { _syncMessage.value = null }

    fun watchPublicMatch(matchId: String) {
        val sync = matchSyncRepository ?: return
        scope.launch {
            when (val res = sync.pullMatchEvents(matchId.trim())) {
                is SyncResult.Success -> {
                    _showWatchDialog.value = false
                    _spectatorMatchId.tryEmit(matchId.trim())
                }
                SyncResult.OfflineOrUnconfigured -> _syncMessage.value = "Cloud sync not configured"
                is SyncResult.Failure -> _syncMessage.value = res.message
            }
        }
    }

    fun observeMatches() {
        observeJob?.cancel()
        _uiState.value = MatchListUiState.Loading
        observeJob = scope.launch {
            matchScoringRepository.observeMatchSummaries()
                .catch { e -> _uiState.value = MatchListUiState.Error(e.message ?: "Failed to load matches") }
                .collect { summaries ->
                    _uiState.value = if (summaries.isEmpty()) {
                        MatchListUiState.Empty
                    } else {
                        MatchListUiState.Content(
                            matches = summaries.map { mapSummary(it) },
                            pendingDelete = pendingDelete
                        )
                    }
                }
        }
    }

    fun requestDeleteMatch(matchId: String, title: String) {
        pendingDelete = DeleteMatchConfirmation(matchId, title)
        updatePendingDeleteState()
    }

    fun dismissDeleteDialog() {
        pendingDelete = null
        updatePendingDeleteState()
    }

    fun confirmDeleteMatch() {
        val target = pendingDelete ?: return
        pendingDelete = null
        scope.launch {
            val res = matchScoringRepository.deleteMatch(target.matchId)
            if (res is ScoringResult.Failure) {
                _uiState.value = MatchListUiState.Error("Failed to delete match: ${res.error}")
            }
        }
    }

    private fun updatePendingDeleteState() {
        val current = _uiState.value
        if (current is MatchListUiState.Content) {
            _uiState.value = current.copy(pendingDelete = pendingDelete)
        }
    }

    private fun mapSummary(summary: MatchSummary): MatchSummaryUiModel {
        val scoreLine = formatScoreLine(summary)
        val actionLabel = when (summary.status) {
            MatchStatus.NOT_STARTED -> "Start"
            MatchStatus.IN_PROGRESS -> "Resume"
            MatchStatus.COMPLETED -> "View Scorecard"
        }
        return MatchSummaryUiModel(
            matchId = summary.matchId,
            title = summary.title,
            formatLabel = "${summary.maxOvers} Overs",
            status = summary.status,
            scoreSummary = scoreLine,
            actionLabel = actionLabel
        )
    }

    private fun formatScoreLine(summary: MatchSummary): String? {
        if (summary.status == MatchStatus.COMPLETED) {
            return formatResultText(summary)
        }
        val runs = summary.currentRuns ?: return null
        val wickets = summary.wicketsFallen ?: 0
        val overs = summary.oversFormatted ?: "0.0"
        val team = summary.battingTeamName ?: ""
        val targetPart = summary.targetRuns?.let { " • Target $it" } ?: ""
        return "$team $runs/$wickets ($overs ov)$targetPart"
    }

    private fun formatResultText(summary: MatchSummary): String? {
        return when (val res = summary.matchResult) {
            is MatchResult.WinByRuns -> {
                val winner = if (res.winningTeamId == "team_a") summary.teamAName else summary.teamBName
                "$winner won by ${res.runMargin} runs"
            }
            is MatchResult.WinByWickets -> {
                val winner = if (res.winningTeamId == "team_a") summary.teamAName else summary.teamBName
                "$winner won by ${res.wicketsMargin} wkts (${res.ballsRemaining} balls left)"
            }
            MatchResult.Tie -> "Match Tied"
            null -> null
        }
    }
}
