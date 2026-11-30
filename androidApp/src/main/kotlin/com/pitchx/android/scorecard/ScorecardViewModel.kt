package com.pitchx.android.scorecard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchx.shared.domain.engine.MatchScorecardUiModel
import com.pitchx.shared.domain.engine.ScoringEngine
import com.pitchx.shared.domain.engine.projectScorecard
import com.pitchx.shared.domain.model.scoring.InningsState
import com.pitchx.shared.domain.model.scoring.MatchState
import com.pitchx.shared.domain.model.scoring.ScoringResult
import com.pitchx.shared.domain.repository.EventStore
import com.pitchx.shared.domain.repository.MatchScoringRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ScorecardUiState {
    data object Loading : ScorecardUiState
    data class Content(
        val scorecard: MatchScorecardUiModel,
        val selectedInningsIndex: Int = 0
    ) : ScorecardUiState
    data class Error(val message: String) : ScorecardUiState
}

class ScorecardViewModel(
    private val matchScoringRepository: MatchScoringRepository,
    private val eventStore: EventStore,
    private val coroutineScope: kotlinx.coroutines.CoroutineScope? = null
) : ViewModel() {

    private val scope get() = coroutineScope ?: viewModelScope
    private val _uiState = MutableStateFlow<ScorecardUiState>(ScorecardUiState.Loading)
    val uiState: StateFlow<ScorecardUiState> = _uiState.asStateFlow()

    fun loadScorecard(matchId: String) {
        _uiState.value = ScorecardUiState.Loading
        scope.launch {
            val matchRes = matchScoringRepository.getMatchState(matchId)
            if (matchRes is ScoringResult.Failure) {
                _uiState.value = ScorecardUiState.Error("Match not found: $matchId")
                return@launch
            }
            val match = (matchRes as ScoringResult.Success).value
            val replayedInnings = replayAllInnings(match)
            val fullMatch = match.copy(inningsList = replayedInnings)
            _uiState.value = ScorecardUiState.Content(projectScorecard(fullMatch))
        }
    }

    fun selectInningsTab(index: Int) {
        val current = _uiState.value
        if (current is ScorecardUiState.Content && index in current.scorecard.innings.indices) {
            _uiState.value = current.copy(selectedInningsIndex = index)
        }
    }

    private suspend fun replayAllInnings(match: MatchState): List<InningsState> {
        val result = mutableListOf<InningsState>()
        for (innNum in 1..2) {
            val eventsRes = eventStore.getActiveEvents(match.matchId, innNum)
            if (eventsRes !is ScoringResult.Success || eventsRes.value.isEmpty()) break
            val battingTeam = resolveBattingTeam(match, innNum)
            val prevInnings = result.firstOrNull()
            val derived = ScoringEngine.deriveInningsState(eventsRes.value, match.rules, battingTeam, prevInnings)
            if (derived is ScoringResult.Success) {
                result.add(derived.value)
            }
        }
        return result
    }

    private fun resolveBattingTeam(match: MatchState, inningsNumber: Int) =
        if (inningsNumber == 1) {
            if (match.tossResult.electedToBat) match.teamA else match.teamB
        } else {
            if (match.tossResult.electedToBat) match.teamB else match.teamA
        }
}
