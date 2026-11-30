package com.pitchx.android.setup

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchx.shared.domain.engine.MatchSetupInput
import com.pitchx.shared.domain.engine.MatchSetupValidator
import com.pitchx.shared.domain.engine.TossWinnerSide
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.repository.MatchScoringRepository
import com.pitchx.shared.domain.repository.PlayerRepository
import com.pitchx.shared.domain.repository.TournamentRepository
import com.pitchx.shared.domain.util.IdGenerator
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class MatchSetupViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val matchScoringRepository: MatchScoringRepository,
    private val playerRepository: PlayerRepository,
    private val idGenerator: IdGenerator,
    private val coroutineScope: kotlinx.coroutines.CoroutineScope? = null,
    private val tournamentRepository: TournamentRepository? = null
) : ViewModel() {

    private val scope get() = coroutineScope ?: viewModelScope
    private val _uiState = MutableStateFlow(MatchSetupUiState(draft = restoreDraft()))
    val uiState: StateFlow<MatchSetupUiState> = _uiState.asStateFlow()

    private val _createdMatchId = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val createdMatchId: SharedFlow<String> = _createdMatchId.asSharedFlow()

    private var linkedTournamentId: String? = null
    private var linkedFixtureId: String? = null

    init {
        loadExistingPlayers()
    }

    fun prefillFromTournament(
        tournamentId: String,
        fixtureId: String,
        teamA: String,
        teamB: String,
        preset: MatchPreset
    ) {
        if (linkedFixtureId == fixtureId) return
        linkedTournamentId = tournamentId
        linkedFixtureId = fixtureId
        applyPreset(preset)
        updateDraft { it.copy(teamAName = teamA, teamBName = teamB) }
    }

    fun onIntent(intent: MatchSetupIntent) {
        when (intent) {
            is MatchSetupIntent.SelectPreset -> applyPreset(intent.preset)
            is MatchSetupIntent.UpdateTeamAName -> updateDraft { it.copy(teamAName = intent.name) }
            is MatchSetupIntent.UpdateTeamBName -> updateDraft { it.copy(teamBName = intent.name) }
            is MatchSetupIntent.UpdateMaxOvers -> updateDraft { it.copy(maxOvers = intent.value, preset = MatchPreset.CUSTOM) }
            is MatchSetupIntent.UpdateBallsPerOver -> updateDraft { it.copy(ballsPerOver = intent.value, preset = MatchPreset.CUSTOM) }
            is MatchSetupIntent.UpdateMaxOversPerBowler -> updateDraft { it.copy(maxOversPerBowler = intent.value, preset = MatchPreset.CUSTOM) }
            is MatchSetupIntent.ToggleLastManStanding -> updateDraft { it.copy(allowLastManStanding = intent.enabled, preset = MatchPreset.CUSTOM) }
            is MatchSetupIntent.UpdateRunsDeductedOnWicket -> updateDraft { it.copy(runsDeductedOnWicket = intent.value, preset = MatchPreset.CUSTOM) }
            is MatchSetupIntent.ToggleRebowlWide -> updateDraft { it.copy(rebowlWide = intent.enabled, preset = MatchPreset.CUSTOM) }
            is MatchSetupIntent.ToggleRebowlNoBall -> updateDraft { it.copy(rebowlNoBall = intent.enabled, preset = MatchPreset.CUSTOM) }
            is MatchSetupIntent.UpdatePlayerName -> updatePlayerAt(intent.isTeamA, intent.index, intent.name)
            is MatchSetupIntent.AddPlayerSlot -> addPlayerSlot(intent.isTeamA)
            is MatchSetupIntent.RemovePlayerSlot -> removePlayerSlot(intent.isTeamA, intent.index)
            is MatchSetupIntent.SelectTossWinner -> updateDraft { it.copy(tossWinnerSide = intent.side) }
            is MatchSetupIntent.SelectTossDecision -> updateDraft { it.copy(electedToBat = intent.electedToBat) }
            MatchSetupIntent.SubmitMatch -> submitMatch()
            MatchSetupIntent.DismissError -> _uiState.update { it.copy(submissionError = null) }
        }
    }

    private fun loadExistingPlayers() {
        scope.launch {
            val res = playerRepository.getAllPlayers()
            if (res is ScoringResult.Success) {
                _uiState.update { it.copy(existingPlayers = res.value) }
            }
        }
    }

    private fun applyPreset(preset: MatchPreset) {
        val rules = preset.defaultRules
        updateDraft {
            it.copy(
                preset = preset,
                maxOvers = rules.maxOvers.toString(),
                ballsPerOver = rules.ballsPerOver.toString(),
                maxOversPerBowler = rules.maxOversPerBowler?.toString() ?: "",
                allowLastManStanding = rules.allowLastManStanding,
                runsDeductedOnWicket = rules.runsDeductedOnWicket.toString(),
                rebowlWide = rules.rebowlWide,
                rebowlNoBall = rules.rebowlNoBall
            )
        }
    }

    private fun updatePlayerAt(isTeamA: Boolean, index: Int, name: String) {
        updateDraft { draft ->
            val list = if (isTeamA) draft.teamAPlayers else draft.teamBPlayers
            if (index !in list.indices) return@updateDraft draft
            val updated = list.toMutableList().apply { set(index, name) }
            if (isTeamA) draft.copy(teamAPlayers = updated) else draft.copy(teamBPlayers = updated)
        }
    }

    private fun addPlayerSlot(isTeamA: Boolean) {
        updateDraft { draft ->
            val list = if (isTeamA) draft.teamAPlayers else draft.teamBPlayers
            if (list.size >= MatchSetupValidator.MAX_SQUAD_SIZE) return@updateDraft draft
            val updated = list + ""
            if (isTeamA) draft.copy(teamAPlayers = updated) else draft.copy(teamBPlayers = updated)
        }
    }

    private fun removePlayerSlot(isTeamA: Boolean, index: Int) {
        updateDraft { draft ->
            val list = if (isTeamA) draft.teamAPlayers else draft.teamBPlayers
            if (list.size <= MatchSetupValidator.MIN_SQUAD_SIZE || index !in list.indices) return@updateDraft draft
            val updated = list.toMutableList().apply { removeAt(index) }
            if (isTeamA) draft.copy(teamAPlayers = updated) else draft.copy(teamBPlayers = updated)
        }
    }

    private fun submitMatch() {
        val draft = _uiState.value.draft
        val maxOvers = draft.maxOvers.toIntOrNull() ?: 0
        val ballsPerOver = draft.ballsPerOver.toIntOrNull() ?: 0
        val bowlerLimit = draft.maxOversPerBowler.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
        val input = MatchSetupInput(
            teamAName = draft.teamAName,
            teamBName = draft.teamBName,
            teamAPlayerNames = draft.teamAPlayers,
            teamBPlayerNames = draft.teamBPlayers,
            maxOvers = maxOvers,
            ballsPerOver = ballsPerOver,
            maxOversPerBowler = bowlerLimit,
            tossWinnerSide = draft.tossWinnerSide
        )
        val errors = MatchSetupValidator.validate(input)
        if (!errors.isValid) {
            _uiState.update { it.copy(errors = errors) }
            return
        }
        persistNewMatch(draft, maxOvers, ballsPerOver, bowlerLimit)
    }

    private fun persistNewMatch(draft: MatchSetupDraft, maxOvers: Int, ballsPerOver: Int, bowlerLimit: Int?) {
        _uiState.update { it.copy(isSubmitting = true, submissionError = null) }
        scope.launch {
            val playersARes = playerRepository.resolveOrCreatePlayers(draft.teamAPlayers)
            val playersBRes = playerRepository.resolveOrCreatePlayers(draft.teamBPlayers)
            if (playersARes is ScoringResult.Failure || playersBRes is ScoringResult.Failure) {
                _uiState.update { it.copy(isSubmitting = false, submissionError = "Failed to save players") }
                return@launch
            }
            val playersA = (playersARes as ScoringResult.Success).value
            val playersB = (playersBRes as ScoringResult.Success).value
            val matchId = idGenerator.generate()
            val rules = MatchSetupValidator.buildRules(
                draft.preset.defaultRules, maxOvers, ballsPerOver, bowlerLimit, playersA.size, playersB.size
            ).copy(
                allowLastManStanding = draft.allowLastManStanding,
                runsDeductedOnWicket = draft.runsDeductedOnWicket.toIntOrNull() ?: 0,
                rebowlWide = draft.rebowlWide,
                rebowlNoBall = draft.rebowlNoBall,
                preset = draft.preset
            )
            val teamA = TeamRoster.fromPlayers("team_a", draft.teamAName.trim(), playersA)
            val teamB = TeamRoster.fromPlayers("team_b", draft.teamBName.trim(), playersB)
            val tossWinnerId = if (draft.tossWinnerSide == TossWinnerSide.TEAM_A) teamA.teamId else teamB.teamId
            val match = MatchState(matchId, rules, teamA, teamB, TossResult(tossWinnerId, draft.electedToBat))

            val saveRes = matchScoringRepository.saveMatchState(match)
            if (saveRes is ScoringResult.Failure) {
                _uiState.update { it.copy(isSubmitting = false, submissionError = "Failed to save match") }
                return@launch
            }
            val tId = linkedTournamentId
            val fId = linkedFixtureId
            if (tId != null && fId != null) {
                tournamentRepository?.linkFixtureToMatch(fId, tId, matchId)
            }
            savedStateHandle.remove<String>(DRAFT_KEY)
            _uiState.update { it.copy(isSubmitting = false) }
            _createdMatchId.tryEmit(matchId)
        }
    }

    private fun updateDraft(transform: (MatchSetupDraft) -> MatchSetupDraft) {
        val nextDraft = transform(_uiState.value.draft)
        savedStateHandle[DRAFT_KEY] = draftJson.encodeToString(MatchSetupDraft.serializer(), nextDraft)
        _uiState.update { it.copy(draft = nextDraft, errors = com.pitchx.shared.domain.engine.MatchSetupValidationErrors()) }
    }

    private fun restoreDraft(): MatchSetupDraft {
        val raw = savedStateHandle.get<String>(DRAFT_KEY) ?: return MatchSetupDraft()
        return runCatching { draftJson.decodeFromString(MatchSetupDraft.serializer(), raw) }
            .getOrDefault(MatchSetupDraft())
    }

    companion object {
        const val DRAFT_KEY = "match_setup_draft_json"
        private val draftJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }
}
