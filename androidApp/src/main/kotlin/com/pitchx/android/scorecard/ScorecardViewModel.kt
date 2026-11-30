package com.pitchx.android.scorecard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchx.shared.domain.engine.*
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.repository.EventStore
import com.pitchx.shared.domain.repository.MatchScoringRepository
import com.pitchx.shared.domain.repository.MatchSyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ScorecardUiState {
    data object Loading : ScorecardUiState
    data class Content(
        val scorecard: MatchScorecardUiModel,
        val analytics: MatchAnalyticsUiModel,
        val selectedTabIndex: Int = 0,
        val isPublic: Boolean = false,
        val isReadOnly: Boolean = false
    ) : ScorecardUiState {
        val selectedInningsIndex: Int get() = selectedTabIndex
        val isChartsSelected: Boolean get() = selectedTabIndex == scorecard.innings.size
    }
    data class Error(val message: String) : ScorecardUiState
}

class ScorecardViewModel(
    private val matchScoringRepository: MatchScoringRepository,
    private val eventStore: EventStore,
    private val coroutineScope: kotlinx.coroutines.CoroutineScope? = null,
    private val matchSyncRepository: MatchSyncRepository? = null
) : ViewModel() {

    private val scope get() = coroutineScope ?: viewModelScope
    private val _uiState = MutableStateFlow<ScorecardUiState>(ScorecardUiState.Loading)
    val uiState: StateFlow<ScorecardUiState> = _uiState.asStateFlow()

    fun loadScorecard(matchId: String, isReadOnly: Boolean = false) {
        _uiState.value = ScorecardUiState.Loading
        scope.launch {
            val matchRes = matchScoringRepository.getMatchState(matchId)
            if (matchRes is ScoringResult.Failure) {
                _uiState.value = ScorecardUiState.Error("Match not found: $matchId")
                return@launch
            }
            val match = (matchRes as ScoringResult.Success).value
            val (replayedInnings, eventsMap) = replayAllInnings(match)
            val fullMatch = match.copy(inningsList = replayedInnings)
            val scorecard = projectScorecard(fullMatch)
            val analytics = MatchAnalyticsProjector.projectAnalytics(fullMatch, eventsMap)
            val isPublic = matchSyncRepository?.isMatchPublic(matchId) ?: false
            _uiState.value = ScorecardUiState.Content(
                scorecard = scorecard,
                analytics = analytics,
                isPublic = isPublic,
                isReadOnly = isReadOnly
            )
        }
    }

    fun togglePublic() {
        val current = _uiState.value as? ScorecardUiState.Content ?: return
        if (current.isReadOnly) return
        val sync = matchSyncRepository ?: return
        val nextPublic = !current.isPublic
        scope.launch {
            sync.setMatchPublic(current.scorecard.matchId, nextPublic)
            _uiState.value = current.copy(isPublic = nextPublic)
        }
    }

    fun selectInningsTab(index: Int) {
        val current = _uiState.value
        if (current is ScorecardUiState.Content && index in 0..current.scorecard.innings.size) {
            _uiState.value = current.copy(selectedTabIndex = index)
        }
    }

    private suspend fun replayAllInnings(match: MatchState): Pair<List<InningsState>, Map<Int, List<MatchEvent>>> {
        val result = mutableListOf<InningsState>()
        val eventsMap = mutableMapOf<Int, List<MatchEvent>>()
        for (innNum in 1..4) {
            val eventsRes = eventStore.getActiveEvents(match.matchId, innNum)
            if (eventsRes !is ScoringResult.Success || eventsRes.value.isEmpty()) break
            eventsMap[innNum] = eventsRes.value
            val battingTeam = resolveBattingTeam(match, innNum)
            val prevInnings = when (innNum) {
                2 -> result.firstOrNull { it.inningsNumber == 1 }
                4 -> result.firstOrNull { it.inningsNumber == 3 }
                else -> null
            }
            val derived = ScoringEngine.deriveInningsState(eventsRes.value, match.rules, battingTeam, prevInnings)
            if (derived is ScoringResult.Success) result.add(derived.value)
        }
        return result to eventsMap
    }

    private fun resolveBattingTeam(match: MatchState, inningsNumber: Int): TeamRoster {
        val inn1Bat = if (match.tossResult.electedToBat) match.teamA else match.teamB
        val inn2Bat = if (match.tossResult.electedToBat) match.teamB else match.teamA
        return when (inningsNumber) {
            1, 4 -> inn1Bat
            else -> inn2Bat
        }
    }
}
