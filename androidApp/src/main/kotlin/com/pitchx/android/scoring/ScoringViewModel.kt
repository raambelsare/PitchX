package com.pitchx.android.scoring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchx.shared.domain.engine.ScoringEngine
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.repository.EventStore
import com.pitchx.shared.domain.repository.MatchScoringRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ScoringViewModel(
    private val matchScoringRepository: MatchScoringRepository,
    private val eventStore: EventStore,
    private val coroutineScope: kotlinx.coroutines.CoroutineScope? = null
) : ViewModel() {

    private val scope get() = coroutineScope ?: viewModelScope

    private val _uiState = MutableStateFlow(ScoringUiState(isLoading = true))
    val uiState: StateFlow<ScoringUiState> = _uiState.asStateFlow()

    private val actionMutex = Mutex()

    private var currentMatchState: MatchState? = null
    private var currentInningsState: InningsState? = null
    private var activeEvents: List<MatchEvent> = emptyList()

    fun processIntent(intent: ScoringIntent) {
        scope.launch {
            if (intent is ScoringIntent.DismissError) {
                _uiState.update { it.copy(errorMessage = null) }
                return@launch
            }

            actionMutex.withLock {
                handleIntent(intent)
            }
        }
    }

    private suspend fun handleIntent(intent: ScoringIntent) {
        when (intent) {
            is ScoringIntent.LoadMatch -> loadMatch(intent.matchId)
            is ScoringIntent.RecordRuns -> recordDelivery(DeliveryOutcome.Runs(intent.runs), runsRan = intent.runs)
            is ScoringIntent.RecordWide -> recordDelivery(DeliveryOutcome.Wide())
            is ScoringIntent.RecordNoBall -> recordDelivery(DeliveryOutcome.NoBall())
            is ScoringIntent.PromptWicket -> handlePromptWicket(intent.wicketType)
            is ScoringIntent.PromptCustomRuns -> handlePromptCustomRuns(intent.extraType)
            is ScoringIntent.SubmitOpeners -> submitOpeners(intent.strikerId, intent.nonStrikerId)
            is ScoringIntent.SubmitBowlerSelection -> submitBowler(intent.bowlerId)
            is ScoringIntent.SubmitNewBatter -> submitNewBatter(intent.batterId)
            is ScoringIntent.SubmitDismissal -> submitDismissal(
                intent.type,
                intent.dismissedBatterId,
                intent.dismissedAtEnd,
                intent.runsRan,
                intent.assistedById
            )
            is ScoringIntent.SubmitCustomExtras -> recordDelivery(intent.outcome, intent.runsRan)
            is ScoringIntent.StartSecondInnings -> prepareSecondInnings()
            is ScoringIntent.UndoLastAction -> undoLastAction()
            is ScoringIntent.DismissDialog -> handleDismissDialog()
            is ScoringIntent.DismissError -> Unit
        }
    }

    private fun handleDismissDialog() {
        val currentDialog = _uiState.value.pendingDialog
        val isRequired = currentDialog is ScoringDialogState.SelectOpeners ||
                currentDialog is ScoringDialogState.SelectBowler ||
                currentDialog is ScoringDialogState.SelectNewBatter

        if (!isRequired) {
            _uiState.update {
                val isComplete = currentInningsState?.isInningsComplete ?: false
                it.copy(pendingDialog = ScoringDialogState.None, isKeypadEnabled = !isComplete)
            }
        }
    }

    private suspend fun loadMatch(matchId: String) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        val matchResult = matchScoringRepository.getMatchState(matchId)
        if (matchResult is ScoringResult.Failure) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Match not found: $matchId") }
            return
        }

        val match = (matchResult as ScoringResult.Success).value
        currentMatchState = match

        val inningsNumber = if (match.inningsList.isNotEmpty()) {
            match.inningsList.last().inningsNumber
        } else {
            1
        }

        refreshInnings(match, inningsNumber)
    }

    private suspend fun refreshInnings(match: MatchState, inningsNumber: Int) {
        val eventsRes = eventStore.getActiveEvents(match.matchId, inningsNumber)
        if (eventsRes is ScoringResult.Failure) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Failed to load events: ${eventsRes.error}") }
            return
        }

        activeEvents = (eventsRes as ScoringResult.Success).value

        val battingTeam = if (inningsNumber == 1) {
            if (match.tossResult.electedToBat) match.teamA else match.teamB
        } else {
            if (match.tossResult.electedToBat) match.teamB else match.teamA
        }

        if (activeEvents.isEmpty()) {
            val available = battingTeam.squad.map { PlayerSelectionUiModel(it, it) }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    matchId = match.matchId,
                    inningsNumber = inningsNumber,
                    battingTeamName = battingTeam.teamName,
                    bowlingTeamName = if (battingTeam.teamId == match.teamA.teamId) match.teamB.teamName else match.teamA.teamName,
                    pendingDialog = ScoringDialogState.SelectOpeners(available, inningsNumber),
                    isKeypadEnabled = false,
                    canUndo = false
                )
            }
            return
        }

        val prevInnings = match.inningsList.firstOrNull { it.inningsNumber == 1 }
        val replayRes = ScoringEngine.deriveInningsState(activeEvents, match.rules, battingTeam, prevInnings)
        if (replayRes is ScoringResult.Failure) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Corrupted innings state: ${replayRes.error}") }
            return
        }

        val inningsState = (replayRes as ScoringResult.Success).value
        currentInningsState = inningsState

        val updatedInningsList = match.inningsList.filterNot { it.inningsNumber == inningsNumber } + inningsState
        val derivedMatchRes = ScoringEngine.deriveMatchResult(match.copy(inningsList = updatedInningsList))
        val updatedMatch = match.copy(
            inningsList = updatedInningsList,
            matchResult = derivedMatchRes ?: match.matchResult
        )
        currentMatchState = updatedMatch

        if (derivedMatchRes != null) {
            matchScoringRepository.updateMatchResult(match.matchId, derivedMatchRes)
        }

        val canUndo = ScoringEngine.computeEventsToVoidForUndo(activeEvents).isNotEmpty()
        val mappedState = ScoringUiStateMapper.mapToUiState(updatedMatch, inningsState, canUndo)
        _uiState.value = mappedState
    }

    private suspend fun submitOpeners(strikerId: String, nonStrikerId: String) {
        val match = currentMatchState ?: return
        val inningsNumber = _uiState.value.inningsNumber
        val battingTeam = if (inningsNumber == 1) {
            if (match.tossResult.electedToBat) match.teamA else match.teamB
        } else {
            if (match.tossResult.electedToBat) match.teamB else match.teamA
        }
        val bowlingTeam = if (battingTeam.teamId == match.teamA.teamId) match.teamB else match.teamA

        val draft = MatchEventDraft.InningsStarted(
            inningsNumber = inningsNumber,
            battingTeamId = battingTeam.teamId,
            bowlingTeamId = bowlingTeam.teamId,
            strikerId = strikerId,
            nonStrikerId = nonStrikerId
        )

        val appendRes = eventStore.appendEvent(match.matchId, inningsNumber, draft)
        if (appendRes is ScoringResult.Failure) {
            _uiState.update { it.copy(errorMessage = "Failed to start innings: ${appendRes.error}") }
            return
        }

        refreshInnings(match, inningsNumber)
    }

    private suspend fun submitBowler(bowlerId: String) {
        val match = currentMatchState ?: return
        val innings = currentInningsState ?: return
        val draft = MatchEventDraft.BowlerSelected(bowlerId)

        val appendRes = eventStore.appendEvent(match.matchId, innings.inningsNumber, draft)
        if (appendRes is ScoringResult.Failure) {
            _uiState.update { it.copy(errorMessage = "Failed to select bowler: ${appendRes.error}") }
            return
        }

        refreshInnings(match, innings.inningsNumber)
    }

    private suspend fun submitNewBatter(batterId: String) {
        val match = currentMatchState ?: return
        val innings = currentInningsState ?: return
        val draft = MatchEventDraft.NewBatter(batterId)

        val appendRes = eventStore.appendEvent(match.matchId, innings.inningsNumber, draft)
        if (appendRes is ScoringResult.Failure) {
            _uiState.update { it.copy(errorMessage = "Failed to enter new batter: ${appendRes.error}") }
            return
        }

        refreshInnings(match, innings.inningsNumber)
    }

    private suspend fun recordDelivery(outcome: DeliveryOutcome, runsRan: Int = 0) {
        val match = currentMatchState ?: return
        val innings = currentInningsState ?: return
        val res = ScoringDeliveryHandler.recordDelivery(match, innings, eventStore, outcome, runsRan)
        if (res is ScoringResult.Failure) {
            _uiState.update { it.copy(errorMessage = "Failed to record ball: ${res.error}") }
            return
        }
        refreshInnings(match, innings.inningsNumber)
    }

    private fun handlePromptWicket(wicketType: WicketType) {
        val innings = currentInningsState ?: return
        val match = currentMatchState ?: return
        val fieldingTeam = if (innings.bowlingTeamId == match.teamA.teamId) match.teamA else match.teamB

        _uiState.update {
            it.copy(
                pendingDialog = ScoringDialogState.DismissalDetailsPrompt(
                    outcomeType = wicketType,
                    strikerId = innings.currentStrikerId,
                    nonStrikerId = innings.currentNonStrikerId,
                    strikerName = innings.currentStrikerId,
                    nonStrikerName = innings.currentNonStrikerId,
                    availableFielders = fieldingTeam.squad.map { fId -> PlayerSelectionUiModel(fId, fId) }
                )
            )
        }
    }

    private fun handlePromptCustomRuns(extraType: ExtraTypePrompt) {
        _uiState.update {
            it.copy(pendingDialog = ScoringDialogState.CustomExtrasPrompt(extraType))
        }
    }

    private suspend fun submitDismissal(
        type: WicketType,
        dismissedBatterId: String,
        dismissedAtEnd: PitchEnd,
        runsRan: Int,
        assistedById: String?
    ) {
        val match = currentMatchState ?: return
        val innings = currentInningsState ?: return
        val res = ScoringDeliveryHandler.submitDismissal(
            match, innings, eventStore, type, dismissedBatterId, dismissedAtEnd, runsRan, assistedById
        )
        if (res is ScoringResult.Failure) {
            _uiState.update { it.copy(errorMessage = "Failed to record wicket: ${res.error}") }
            return
        }
        refreshInnings(match, innings.inningsNumber)
    }

    private suspend fun prepareSecondInnings() {
        val match = currentMatchState ?: return
        refreshInnings(match, inningsNumber = 2)
    }

    private suspend fun undoLastAction() {
        val match = currentMatchState ?: return
        val innings = currentInningsState ?: return

        val toVoid = ScoringEngine.computeEventsToVoidForUndo(activeEvents)
        if (toVoid.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Nothing to undo") }
            return
        }

        val voidRes = eventStore.voidEvents(match.matchId, innings.inningsNumber, toVoid)
        if (voidRes is ScoringResult.Failure) {
            _uiState.update { it.copy(errorMessage = "Undo failed: ${voidRes.error}") }
            return
        }

        refreshInnings(match, innings.inningsNumber)
    }
}
