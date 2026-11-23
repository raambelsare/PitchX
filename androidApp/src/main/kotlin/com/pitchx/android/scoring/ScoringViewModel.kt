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

    // Concurrency guard against concurrent rapid taps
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
            if (intent is ScoringIntent.DismissDialog) {
                _uiState.update { it.copy(pendingDialog = ScoringDialogState.None) }
                return@launch
            }

            // Lock all intent processing to prevent stale-state race conditions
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
            ScoringIntent.DismissDialog, ScoringIntent.DismissError -> Unit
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

        // Determine current innings number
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
            // Need to start innings / select openers
            _uiState.update {
                it.copy(
                    isLoading = false,
                    matchId = match.matchId,
                    battingTeamName = battingTeam.teamName,
                    bowlingTeamName = if (battingTeam.teamId == match.teamA.teamId) match.teamB.teamName else match.teamA.teamName,
                    inningsNumber = inningsNumber,
                    pendingDialog = ScoringDialogState.SelectOpeners(
                        availableBatters = battingTeam.squad.map { pId ->
                            PlayerSelectionUiModel(pId, pId)
                        },
                        inningsNumber = inningsNumber
                    ),
                    isKeypadEnabled = false
                )
            }
            return
        }

        val previousInnings = match.inningsList.firstOrNull { it.inningsNumber == inningsNumber - 1 }
        val derivedRes = ScoringEngine.deriveInningsState(activeEvents, match.rules, battingTeam, previousInnings)
        if (derivedRes is ScoringResult.Failure) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Replay failed: ${derivedRes.error}") }
            return
        }

        val inningsState = (derivedRes as ScoringResult.Success).value
        currentInningsState = inningsState

        // Update match state in repository
        val updatedInningsList = match.inningsList.filterNot { it.inningsNumber == inningsNumber } + inningsState
        val derivedMatchRes = ScoringEngine.deriveMatchResult(match.copy(inningsList = updatedInningsList))
        val updatedMatch = match.copy(inningsList = updatedInningsList, matchResult = derivedMatchRes)
        currentMatchState = updatedMatch
        matchScoringRepository.saveMatchState(updatedMatch)

        syncUiState(updatedMatch, inningsState)
    }

    private fun syncUiState(match: MatchState, innings: InningsState) {
        val battingTeam = if (innings.battingTeamId == match.teamA.teamId) match.teamA else match.teamB
        val bowlingTeam = if (innings.bowlingTeamId == match.teamA.teamId) match.teamA else match.teamB

        val strikerCard = innings.batterScorecards[innings.currentStrikerId]
        val nonStrikerCard = innings.batterScorecards[innings.currentNonStrikerId]
        val bowlerFig = innings.currentBowlerId?.let { innings.bowlerFigures[it] }

        val strikerUi = strikerCard?.let {
            val sr = if (it.ballsFaced > 0) ((it.runsScored.toDouble() / it.ballsFaced) * 100).formatDecimal(1) else "0.0"
            BatterDisplayUiModel(it.playerId, it.playerId, it.runsScored, it.ballsFaced, it.fours, it.sixes, sr, isStriker = true)
        }
        val nonStrikerUi = nonStrikerCard?.let {
            val sr = if (it.ballsFaced > 0) ((it.runsScored.toDouble() / it.ballsFaced) * 100).formatDecimal(1) else "0.0"
            BatterDisplayUiModel(it.playerId, it.playerId, it.runsScored, it.ballsFaced, it.fours, it.sixes, sr, isStriker = false)
        }
        val bowlerUi = bowlerFig?.let {
            val econ = if (it.legalDeliveriesBowled > 0) {
                ((it.runsConceded.toDouble() / it.legalDeliveriesBowled) * match.rules.ballsPerOver).formatDecimal(2)
            } else "0.00"
            BowlerDisplayUiModel(it.playerId, it.playerId, it.oversBowledString, it.maidens, it.runsConceded, it.wicketsTaken, econ)
        }

        val totalBallsBowled = (innings.overState.overNumber - 1) * match.rules.ballsPerOver + innings.overState.legalBallCount
        val crr = if (totalBallsBowled > 0) {
            ((innings.currentRuns.toDouble() / totalBallsBowled) * match.rules.ballsPerOver).formatDecimal(2)
        } else "0.00"

        val rrr = innings.targetRuns?.let { target ->
            val remainingRuns = target - innings.currentRuns
            val remainingBalls = (match.rules.maxOvers * match.rules.ballsPerOver) - totalBallsBowled
            if (remainingBalls > 0 && remainingRuns > 0) {
                ((remainingRuns.toDouble() / remainingBalls) * match.rules.ballsPerOver).formatDecimal(2)
            } else "0.00"
        }

        // Over summary strip
        val ballsList = innings.overState.deliveries.mapIndexed { index, outcome ->
            val label = when (outcome) {
                is DeliveryOutcome.Dot -> "0"
                is DeliveryOutcome.Runs -> outcome.runs.toString()
                is DeliveryOutcome.Wide -> "Wd"
                is DeliveryOutcome.NoBall -> "Nb"
                is DeliveryOutcome.Bye -> "${outcome.runs}b"
                is DeliveryOutcome.LegBye -> "${outcome.runs}lb"
                is DeliveryOutcome.Wicket -> "W"
                is DeliveryOutcome.Penalty -> "Pen"
            }
            BallSummaryUiModel(
                ballIndex = index + 1,
                displayLabel = label,
                isWicket = outcome is DeliveryOutcome.Wicket,
                isExtra = !outcome.isLegal,
                isBoundary = outcome is DeliveryOutcome.Runs && (outcome.runs == match.rules.fourBoundaryRuns || outcome.runs == match.rules.sixBoundaryRuns)
            )
        }

        // Evaluate pending dialog state
        var dialog: ScoringDialogState = ScoringDialogState.None
        val canUndo = activeEvents.size > 1 // InningsStarted cannot be undone, but any bowler/ball/wicket can

        if (!innings.isInningsComplete) {
            when (val action = innings.pendingAction) {
                is PendingAction.BowlerSelectionRequired -> {
                    val maxLimit = match.rules.maxOversPerBowler
                    val available = bowlingTeam.squad.map { pId ->
                        val fig = innings.bowlerFigures[pId]
                        val oversBowled = (fig?.legalDeliveriesBowled ?: 0) / match.rules.ballsPerOver
                        val maxReached = maxLimit != null && oversBowled >= maxLimit
                        val isConsecutive = pId == innings.previousBowlerId
                        val enabled = !maxReached && !isConsecutive
                        val subtitle = when {
                            maxReached -> "Max overs reached"
                            isConsecutive -> "Just bowled previous over"
                            else -> null
                        }
                        PlayerSelectionUiModel(pId, pId, isEnabled = enabled, subtitle = subtitle)
                    }
                    dialog = ScoringDialogState.SelectBowler(
                        availableBowlers = available,
                        previousBowlerId = innings.previousBowlerId,
                        canUndoLastBall = canUndo
                    )
                }
                is PendingAction.NewBatterRequired -> {
                    val available = battingTeam.squad
                        .filter { it !in innings.batterScorecards.keys }
                        .map { PlayerSelectionUiModel(it, it) }

                    // Adjustment 3: derive vacant crease label from whichever active batter slot is empty
                    val targetEndLabel = if (innings.currentStrikerId.isEmpty()) {
                        "Striker End"
                    } else {
                        "Non-Striker End"
                    }

                    dialog = ScoringDialogState.SelectNewBatter(
                        availableBatters = available,
                        targetEnd = action.vacantEnd,
                        targetEndLabel = targetEndLabel,
                        canUndoLastBall = canUndo
                    )
                }
                PendingAction.None -> Unit
            }
        }

        val completionUi = if (innings.isInningsComplete) {
            val res = match.matchResult
            val desc = when (res) {
                is MatchResult.WinByRuns -> "${res.winningTeamId} won by ${res.runMargin} runs"
                is MatchResult.WinByWickets -> "${res.winningTeamId} won by ${res.wicketsMargin} wickets"
                MatchResult.Tie -> "Match Tied"
                null -> if (innings.inningsNumber == 1) "1st Innings Complete" else "Innings Complete"
            }
            MatchCompletionUiModel(
                title = if (res != null) "MATCH FINISHED" else "INNINGS COMPLETE",
                resultDescription = desc,
                totalRunsTeamA = match.inningsList.firstOrNull { it.inningsNumber == 1 }?.currentRuns ?: innings.currentRuns,
                totalRunsTeamB = match.inningsList.firstOrNull { it.inningsNumber == 2 }?.currentRuns
            )
        } else null

        _uiState.update {
            it.copy(
                isLoading = false,
                matchId = match.matchId,
                battingTeamName = battingTeam.teamName,
                bowlingTeamName = bowlingTeam.teamName,
                inningsNumber = innings.inningsNumber,
                totalRuns = innings.currentRuns,
                wicketsFallen = innings.wicketsFallen,
                oversFormatted = "${innings.overState.overNumber - 1}.${innings.overState.legalBallCount}",
                targetRuns = innings.targetRuns,
                runRate = crr,
                requiredRunRate = rrr,
                striker = strikerUi,
                nonStriker = nonStrikerUi,
                currentBowler = bowlerUi,
                currentOverBalls = ballsList,
                isFreeHitActive = innings.isFreeHitActive,
                pendingDialog = dialog,
                isKeypadEnabled = dialog is ScoringDialogState.None && !innings.isInningsComplete,
                canUndo = canUndo,
                completionSummary = completionUi
            )
        }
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
        val battingTeam = if (innings.battingTeamId == match.teamA.teamId) match.teamA else match.teamB

        val draft = MatchEventDraft.Delivery(outcome = outcome, runsRan = runsRan)
        val candidate = draft.toEvent("cand", 999L, 0L)
        val validation = ScoringEngine.applyEvent(innings, candidate, match.rules, battingTeam)
        if (validation is ScoringResult.Failure) {
            _uiState.update { it.copy(errorMessage = "Invalid delivery: ${validation.error}") }
            return
        }

        val appendRes = eventStore.appendEvent(match.matchId, innings.inningsNumber, draft)
        if (appendRes is ScoringResult.Failure) {
            _uiState.update { it.copy(errorMessage = "Failed to record ball: ${appendRes.error}") }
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
        val battingTeam = if (innings.battingTeamId == match.teamA.teamId) match.teamA else match.teamB

        val dismissal = DismissalDetails(
            dismissedBatterId = dismissedBatterId,
            type = type,
            assistedById = assistedById,
            dismissedAtEnd = dismissedAtEnd
        )
        val draft = MatchEventDraft.Delivery(
            outcome = DeliveryOutcome.Wicket(type),
            runsRan = runsRan,
            dismissal = dismissal
        )

        val candidate = draft.toEvent("cand", 999L, 0L)
        val validation = ScoringEngine.applyEvent(innings, candidate, match.rules, battingTeam)
        if (validation is ScoringResult.Failure) {
            _uiState.update { it.copy(errorMessage = "Invalid dismissal: ${validation.error}") }
            return
        }

        val appendRes = eventStore.appendEvent(match.matchId, innings.inningsNumber, draft)
        if (appendRes is ScoringResult.Failure) {
            _uiState.update { it.copy(errorMessage = "Failed to record wicket: ${appendRes.error}") }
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

    private fun Double.formatDecimal(decimals: Int): String {
        val multiplier = when (decimals) {
            1 -> 10.0
            2 -> 100.0
            else -> 1.0
        }
        val rounded = kotlin.math.round(this * multiplier) / multiplier
        val intPart = rounded.toLong()
        val fracPart = kotlin.math.round((rounded - intPart) * multiplier).toLong()
        val fracStr = fracPart.toString().padStart(decimals, '0')
        return "$intPart.$fracStr"
    }
}
