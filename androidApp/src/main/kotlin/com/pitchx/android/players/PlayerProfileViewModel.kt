package com.pitchx.android.players

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchx.shared.domain.engine.CareerStatsAggregator
import com.pitchx.shared.domain.engine.PlayerCareerStats
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.MatchState
import com.pitchx.shared.domain.model.scoring.Player
import com.pitchx.shared.domain.model.scoring.ScoringResult
import com.pitchx.shared.domain.repository.PlayerRepository
import com.pitchx.shared.domain.repository.TournamentRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface PlayerProfileUiState {
    data object Loading : PlayerProfileUiState
    data class Content(val stats: PlayerCareerStats) : PlayerProfileUiState
}

class PlayerProfileViewModel(
    private val playerRepository: PlayerRepository,
    private val tournamentRepository: TournamentRepository,
    private val coroutineScope: CoroutineScope? = null
) : ViewModel() {

    private val scope get() = coroutineScope ?: viewModelScope
    private val _uiState = MutableStateFlow<PlayerProfileUiState>(PlayerProfileUiState.Loading)
    val uiState: StateFlow<PlayerProfileUiState> = _uiState.asStateFlow()

    private var cachedPlayerId: String = ""
    private var cachedPlayerName: String = ""
    private var cachedMatches: List<MatchState> = emptyList()

    fun loadPlayer(playerId: String) {
        cachedPlayerId = playerId
        _uiState.value = PlayerProfileUiState.Loading
        scope.launch {
            val playersRes = playerRepository.getAllPlayers()
            val player = (playersRes as? ScoringResult.Success)?.value?.firstOrNull { it.id == playerId }
            val matchesRes = tournamentRepository.getCompletedMatchStates()
            cachedMatches = (matchesRes as? ScoringResult.Success)?.value.orEmpty()
            cachedPlayerName = player?.name ?: resolveNameFromMatches(playerId, cachedMatches) ?: playerId
            selectPreset(null)
        }
    }

    fun selectPreset(preset: MatchPreset?) {
        val stats = CareerStatsAggregator.aggregate(
            playerId = cachedPlayerId,
            playerName = cachedPlayerName,
            matches = cachedMatches,
            presetFilter = preset
        )
        _uiState.value = PlayerProfileUiState.Content(stats)
    }

    private fun resolveNameFromMatches(playerId: String, matches: List<MatchState>): String? {
        for (m in matches) {
            m.teamA.players.firstOrNull { it.id == playerId }?.let { return it.name }
            m.teamB.players.firstOrNull { it.id == playerId }?.let { return it.name }
        }
        return null
    }
}

class PlayersDirectoryViewModel(
    private val playerRepository: PlayerRepository,
    private val coroutineScope: CoroutineScope? = null
) : ViewModel() {
    private val scope get() = coroutineScope ?: viewModelScope
    private val _players = MutableStateFlow<List<Player>>(emptyList())
    val players: StateFlow<List<Player>> = _players.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        scope.launch {
            val res = playerRepository.getAllPlayers()
            if (res is ScoringResult.Success) _players.value = res.value
        }
    }
}
