package com.pitchx.android.tournament

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchx.shared.domain.engine.PointsTableCalculator
import com.pitchx.shared.domain.engine.TournamentLeaderboardCalculator
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.MatchStatus
import com.pitchx.shared.domain.model.scoring.ScoringResult
import com.pitchx.shared.domain.model.tournament.*
import com.pitchx.shared.domain.repository.TournamentRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface TournamentListUiState {
    data object Loading : TournamentListUiState
    data object Empty : TournamentListUiState
    data class Content(val tournaments: List<Tournament>, val pendingDelete: Tournament? = null) : TournamentListUiState
}

class TournamentListViewModel(
    private val tournamentRepository: TournamentRepository,
    private val coroutineScope: CoroutineScope? = null
) : ViewModel() {
    private val scope get() = coroutineScope ?: viewModelScope
    private val _uiState = MutableStateFlow<TournamentListUiState>(TournamentListUiState.Loading)
    val uiState: StateFlow<TournamentListUiState> = _uiState.asStateFlow()
    private var pendingDelete: Tournament? = null

    init {
        scope.launch {
            tournamentRepository.observeTournaments().collect { list ->
                _uiState.value = if (list.isEmpty()) TournamentListUiState.Empty
                else TournamentListUiState.Content(list, pendingDelete)
            }
        }
    }

    fun requestDelete(t: Tournament) {
        pendingDelete = t
        (_uiState.value as? TournamentListUiState.Content)?.let { _uiState.value = it.copy(pendingDelete = t) }
    }

    fun dismissDelete() {
        pendingDelete = null
        (_uiState.value as? TournamentListUiState.Content)?.let { _uiState.value = it.copy(pendingDelete = null) }
    }

    fun confirmDelete() {
        val target = pendingDelete ?: return
        pendingDelete = null
        scope.launch { tournamentRepository.deleteTournament(target.id) }
    }
}

data class CreateTournamentUiState(
    val name: String = "",
    val format: TournamentFormat = TournamentFormat.ROUND_ROBIN,
    val preset: MatchPreset = MatchPreset.BOX,
    val teams: List<String> = listOf("Team 1", "Team 2", "Team 3", "Team 4"),
    val error: String? = null,
    val isSubmitting: Boolean = false
)

class CreateTournamentViewModel(
    private val tournamentRepository: TournamentRepository,
    private val coroutineScope: CoroutineScope? = null
) : ViewModel() {
    private val scope get() = coroutineScope ?: viewModelScope
    private val _uiState = MutableStateFlow(CreateTournamentUiState())
    val uiState: StateFlow<CreateTournamentUiState> = _uiState.asStateFlow()
    private val _createdId = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val createdId: SharedFlow<String> = _createdId.asSharedFlow()

    fun updateName(v: String) = _uiState.update { it.copy(name = v, error = null) }
    fun selectFormat(f: TournamentFormat) = _uiState.update { it.copy(format = f) }
    fun selectPreset(p: MatchPreset) = _uiState.update { it.copy(preset = p) }
    fun updateTeam(index: Int, v: String) = _uiState.update { s ->
        val list = s.teams.toMutableList().apply { if (index in indices) set(index, v) }
        s.copy(teams = list, error = null)
    }

    fun addTeamSlot() = _uiState.update { s ->
        if (s.teams.size >= 12) s else s.copy(teams = s.teams + "Team ${s.teams.size + 1}")
    }

    fun removeTeamSlot(index: Int) = _uiState.update { s ->
        if (s.teams.size <= 2 || index !in s.teams.indices) s
        else s.copy(teams = s.teams.toMutableList().apply { removeAt(index) })
    }

    fun submit() {
        val s = _uiState.value
        val cleanTeams = s.teams.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (s.name.isBlank()) { _uiState.update { it.copy(error = "Tournament name is required") }; return }
        if (cleanTeams.size < 2) { _uiState.update { it.copy(error = "Add at least 2 unique teams") }; return }
        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            when (val res = tournamentRepository.createTournament(s.name, s.format, s.preset, cleanTeams)) {
                is ScoringResult.Success -> { _uiState.update { it.copy(isSubmitting = false) }; _createdId.tryEmit(res.value.id) }
                is ScoringResult.Failure -> _uiState.update { it.copy(isSubmitting = false, error = "Failed to create tournament") }
            }
        }
    }
}

sealed interface TournamentDetailUiState {
    data object Loading : TournamentDetailUiState
    data class Content(
        val tournament: Tournament,
        val fixtures: List<TournamentFixture>,
        val matchStatuses: Map<String, MatchStatus>,
        val pointsTable: List<PointsTableRow>,
        val leaderboards: TournamentLeaderboards,
        val selectedTab: Int = 0
    ) : TournamentDetailUiState
    data class Error(val message: String) : TournamentDetailUiState
}

class TournamentDetailViewModel(
    private val tournamentRepository: TournamentRepository,
    private val coroutineScope: CoroutineScope? = null
) : ViewModel() {
    private val scope get() = coroutineScope ?: viewModelScope
    private val _uiState = MutableStateFlow<TournamentDetailUiState>(TournamentDetailUiState.Loading)
    val uiState: StateFlow<TournamentDetailUiState> = _uiState.asStateFlow()
    private var observeJob: Job? = null

    fun loadTournament(tournamentId: String) {
        observeJob?.cancel()
        _uiState.value = TournamentDetailUiState.Loading
        observeJob = scope.launch {
            val tRes = tournamentRepository.getTournament(tournamentId)
            if (tRes !is ScoringResult.Success) {
                _uiState.value = TournamentDetailUiState.Error("Tournament not found")
                return@launch
            }
            val tournament = tRes.value
            tournamentRepository.observeFixtures(tournamentId).collect { fixtures ->
                val matchesRes = tournamentRepository.getTournamentMatches(tournamentId)
                val matches = (matchesRes as? ScoringResult.Success)?.value.orEmpty()
                val statuses = matches.associate { it.matchId to it.status }
                val table = PointsTableCalculator.calculate(tournament.teams, matches)
                val boards = TournamentLeaderboardCalculator.calculate(matches)
                val currentTab = (_uiState.value as? TournamentDetailUiState.Content)?.selectedTab ?: 0
                _uiState.value = TournamentDetailUiState.Content(tournament, fixtures, statuses, table, boards, currentTab)
            }
        }
    }

    fun selectTab(index: Int) {
        val current = _uiState.value as? TournamentDetailUiState.Content ?: return
        if (index in 0..2) _uiState.value = current.copy(selectedTab = index)
    }
}
