package com.pitchx.android.matches

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchx.shared.domain.model.scoring.MatchResult
import com.pitchx.shared.domain.model.scoring.MatchStatus
import com.pitchx.shared.domain.model.scoring.MatchSummary
import com.pitchx.shared.domain.model.scoring.ScoringResult
import com.pitchx.shared.domain.repository.MatchScoringRepository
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
    private val coroutineScope: kotlinx.coroutines.CoroutineScope? = null
) : ViewModel() {

    private val scope get() = coroutineScope ?: viewModelScope
    private val _uiState = MutableStateFlow<MatchListUiState>(MatchListUiState.Loading)
    val uiState: StateFlow<MatchListUiState> = _uiState.asStateFlow()

    private var pendingDelete: DeleteMatchConfirmation? = null
    private var observeJob: Job? = null

    init {
        observeMatches()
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
