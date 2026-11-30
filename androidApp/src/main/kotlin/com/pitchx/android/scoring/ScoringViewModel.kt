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
            actionMutex.withLock { handleIntent(intent) }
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
            is ScoringIntent.StartSecondInnings -> prepareNextInnings(2)
            is ScoringIntent.StartSuperOver -> prepareNextInnings(nextSuperOverInnings())
            is ScoringIntent.PromptRetireBatter -> promptRetireBatter()
            is ScoringIntent.SubmitRetireBatter -> submitRetireBatter(intent.batterId, intent.isOut)
            is ScoringIntent.PromptAdjustRules -> promptAdjustRules()
            is ScoringIntent.SubmitAdjustRules -> submitAdjustRules(intent.newMaxOvers, intent.newTargetRuns, intent.reason)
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
        val inningsNumber = match.inningsList.lastOrNull()?.inningsNumber ?: 1
        refreshInnings(match, inningsNumber)
    }

    private suspend fun refreshInnings(match: MatchState, inningsNumber: Int) {
        val eventsRes = ScoringLifecycleHandler.resolveActiveEvents(eventStore, match.matchId, inningsNumber)
        if (eventsRes is ScoringResult.Failure) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Failed to load events: ${eventsRes.error}") }
            return
        }
        activeEvents = (eventsRes as ScoringResult.Success).value

        val battingTeam = ScoringLifecycleHandler.resolveBattingTeam(match, inningsNumber)
        val bowlingTeam = ScoringLifecycleHandler.resolveBowlingTeam(match, battingTeam)

        if (activeEvents.isEmpty()) {
            val available = battingTeam.squad.map { PlayerSelectionUiModel(it, battingTeam.playerName(it)) }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    matchId = match.matchId,
                    inningsNumber = inningsNumber,
                    battingTeamName = battingTeam.teamName,
                    bowlingTeamName = bowlingTeam.teamName,
                    pendingDialog = ScoringDialogState.SelectOpeners(available, inningsNumber),
                    isKeypadEnabled = false,
                    canUndo = false
                )
            }
            return
        }

        applyReplayedState(match, inningsNumber, battingTeam)
    }

    private suspend fun applyReplayedState(match: MatchState, inningsNumber: Int, battingTeam: TeamRoster) {
        val prevInnings = ScoringLifecycleHandler.resolvePreviousInnings(match, inningsNumber)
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
            matchResult = if (inningsNumber == 2 || inningsNumber >= 4) derivedMatchRes else null
        )
        currentMatchState = updatedMatch

        if (derivedMatchRes != null) {
            matchScoringRepository.updateMatchResult(match.matchId, derivedMatchRes)
        }

        val canUndo = ScoringEngine.computeEventsToVoidForUndo(activeEvents).isNotEmpty()
        _uiState.value = ScoringUiStateMapper.mapToUiState(updatedMatch, inningsState, canUndo)
    }

    private suspend fun submitOpeners(strikerId: String, nonStrikerId: String) {
        val match = currentMatchState ?: return
        val res = ScoringLifecycleHandler.submitOpeners(match, _uiState.value.inningsNumber, eventStore, strikerId, nonStrikerId)
        if (res is ScoringResult.Failure) _uiState.update { it.copy(errorMessage = "Failed to start innings: ${res.error}") }
        else refreshInnings(match, _uiState.value.inningsNumber)
    }

    private suspend fun submitBowler(bowlerId: String) {
        val match = currentMatchState ?: return
        val innings = currentInningsState ?: return
        val res = ScoringLifecycleHandler.submitBowler(match, innings.inningsNumber, eventStore, bowlerId)
        if (res is ScoringResult.Failure) _uiState.update { it.copy(errorMessage = "Failed to select bowler: ${res.error}") }
        else refreshInnings(match, innings.inningsNumber)
    }

    private suspend fun submitNewBatter(batterId: String) {
        val match = currentMatchState ?: return
        val innings = currentInningsState ?: return
        val res = ScoringLifecycleHandler.submitNewBatter(match, innings.inningsNumber, eventStore, batterId)
        if (res is ScoringResult.Failure) _uiState.update { it.copy(errorMessage = "Failed to enter new batter: ${res.error}") }
        else refreshInnings(match, innings.inningsNumber)
    }

    private suspend fun recordDelivery(outcome: DeliveryOutcome, runsRan: Int = 0) {
        val match = currentMatchState ?: return
        val innings = currentInningsState ?: return
        val res = ScoringDeliveryHandler.recordDelivery(match, innings, eventStore, outcome, runsRan)
        if (res is ScoringResult.Failure) _uiState.update { it.copy(errorMessage = "Failed to record ball: ${res.error}") }
        else refreshInnings(match, innings.inningsNumber)
    }

    private fun handlePromptWicket(wicketType: WicketType) {
        val innings = currentInningsState ?: return
        val match = currentMatchState ?: return
        val fieldingTeam = if (innings.bowlingTeamId == match.teamA.teamId) match.teamA else match.teamB
        val battingTeam = if (innings.battingTeamId == match.teamA.teamId) match.teamA else match.teamB

        _uiState.update {
            it.copy(
                pendingDialog = ScoringDialogState.DismissalDetailsPrompt(
                    outcomeType = wicketType,
                    strikerId = innings.currentStrikerId,
                    nonStrikerId = innings.currentNonStrikerId,
                    strikerName = battingTeam.playerName(innings.currentStrikerId),
                    nonStrikerName = battingTeam.playerName(innings.currentNonStrikerId),
                    availableFielders = fieldingTeam.squad.map { fId -> PlayerSelectionUiModel(fId, fieldingTeam.playerName(fId)) }
                )
            )
        }
    }

    private fun handlePromptCustomRuns(extraType: ExtraTypePrompt) {
        _uiState.update { it.copy(pendingDialog = ScoringDialogState.CustomExtrasPrompt(extraType)) }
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

    private suspend fun prepareNextInnings(inningsNumber: Int) {
        val match = currentMatchState ?: return
        refreshInnings(match, inningsNumber = inningsNumber)
    }

    private fun nextSuperOverInnings(): Int =
        if ((currentInningsState?.inningsNumber ?: 2) >= 3) 4 else 3

    private fun promptRetireBatter() {
        val innings = currentInningsState ?: return
        val match = currentMatchState ?: return
        val bat = ScoringLifecycleHandler.resolveBattingTeam(match, innings.inningsNumber)
        _uiState.update {
            it.copy(pendingDialog = ScoringDialogState.RetireBatterPrompt(
                innings.currentStrikerId, bat.playerName(innings.currentStrikerId),
                innings.currentNonStrikerId, bat.playerName(innings.currentNonStrikerId)
            ))
        }
    }

    private suspend fun submitRetireBatter(batterId: String, isOut: Boolean) {
        val match = currentMatchState ?: return
        val innings = currentInningsState ?: return
        val res = ScoringLifecycleHandler.submitRetireBatter(match, innings, eventStore, batterId, isOut)
        if (res is ScoringResult.Failure) _uiState.update { it.copy(errorMessage = "Retire failed: ${res.error}") }
        else refreshInnings(match, innings.inningsNumber)
    }

    private fun promptAdjustRules() {
        val innings = currentInningsState ?: return
        _uiState.update { it.copy(pendingDialog = ScoringDialogState.AdjustRulesPrompt(innings.overState.rules.maxOvers, innings.targetRuns)) }
    }

    private suspend fun submitAdjustRules(newMaxOvers: Int?, newTargetRuns: Int?, reason: String) {
        val match = currentMatchState ?: return
        val innings = currentInningsState ?: return
        val res = ScoringLifecycleHandler.submitAdjustRules(match, innings, eventStore, newMaxOvers, newTargetRuns, reason)
        if (res is ScoringResult.Failure) _uiState.update { it.copy(errorMessage = "Adjust failed: ${res.error}") }
        else refreshInnings(match, innings.inningsNumber)
    }

    private suspend fun undoLastAction() {
        val match = currentMatchState ?: return
        val innings = currentInningsState ?: return
        val isUndoingSecondInningsStart = innings.inningsNumber > 1 &&
            activeEvents.size == 1 && activeEvents.first() is MatchEvent.InningsStarted
        val res = ScoringLifecycleHandler.undoLastAction(match, innings.inningsNumber, eventStore, activeEvents)
        if (res is ScoringResult.Failure) {
            _uiState.update { it.copy(errorMessage = "Undo failed: ${res.error}") }
            return
        }
        if (isUndoingSecondInningsStart) {
            loadMatch(match.matchId)
        } else {
            refreshInnings(match, innings.inningsNumber)
        }
    }
}
