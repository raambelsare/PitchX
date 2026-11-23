package com.pitchx.shared.domain.model.scoring

sealed interface ScoringResult<out T> {
    data class Success<out T>(val value: T) : ScoringResult<T>
    data class Failure(val error: ScoringError) : ScoringResult<Nothing>

    val isSuccess: Boolean get() = this is Success
    val isFailure: Boolean get() = this is Failure

    fun getOrNull(): T? = when (this) {
        is Success -> value
        is Failure -> null
    }

    fun errorOrNull(): ScoringError? = when (this) {
        is Success -> null
        is Failure -> error
    }
}

sealed interface ScoringError {
    // Player & Team validation
    data class UnknownPlayer(val playerId: String) : ScoringError
    data class BowlerNotInBowlingTeam(val bowlerId: String, val bowlingTeamId: String) : ScoringError
    data class BatterNotInBattingTeam(val batterId: String, val battingTeamId: String) : ScoringError
    data class BatterAlreadyDismissed(val batterId: String) : ScoringError
    data class BatterAlreadyBatting(val batterId: String) : ScoringError
    data class NoEligibleBatterRemaining(val battingTeamId: String) : ScoringError

    // Progression & Sequence validation
    data object NewBatterRequired : ScoringError
    data object BowlerSelectionRequired : ScoringError
    data class ConsecutiveOverBySameBowler(val bowlerId: String) : ScoringError
    data class BowlerOverLimitExceeded(val bowlerId: String, val maxOvers: Int) : ScoringError
    data class InningsAlreadyComplete(val reason: InningsEndReason) : ScoringError
    data class InvalidEventSequence(val expectedSeq: Long, val actualSeq: Long) : ScoringError

    // Cricket rule legality violations
    data class InvalidDismissalForDeliveryType(
        val attemptedType: WicketType,
        val deliveryOutcome: String,
        val isFreeHit: Boolean
    ) : ScoringError
    data class InvalidRunCount(val message: String) : ScoringError
    data class InvalidDismissalEnd(val message: String) : ScoringError

    // Undo errors
    data class EventNotFound(val eventId: String) : ScoringError
    data object NothingToUndo : ScoringError

    // Replay failure
    data class ReplayCorruption(val sequenceNumber: Long, val details: String) : ScoringError

    // Storage and infrastructure errors
    data class StorageError(val message: String, val cause: Throwable? = null) : ScoringError
    data class MatchNotFound(val matchId: String) : ScoringError
}
