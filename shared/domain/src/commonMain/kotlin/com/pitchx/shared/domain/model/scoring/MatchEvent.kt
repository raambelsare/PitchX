package com.pitchx.shared.domain.model.scoring

enum class PitchEnd {
    STRIKER_END,
    NON_STRIKER_END;

    fun opposite(): PitchEnd = when (this) {
        STRIKER_END -> NON_STRIKER_END
        NON_STRIKER_END -> STRIKER_END
    }
}

data class DismissalDetails(
    val dismissedBatterId: String,
    val type: WicketType,
    val assistedById: String? = null,
    val dismissedAtEnd: PitchEnd,
    val bowlerId: String? = null
)

sealed interface MatchEvent {
    val id: String
    val sequenceNumber: Long
    val timestampEpochMs: Long

    data class InningsStarted(
        override val id: String,
        override val sequenceNumber: Long,
        override val timestampEpochMs: Long,
        val inningsNumber: Int,
        val battingTeamId: String,
        val bowlingTeamId: String,
        val strikerId: String,
        val nonStrikerId: String
    ) : MatchEvent

    data class BowlerSelected(
        override val id: String,
        override val sequenceNumber: Long,
        override val timestampEpochMs: Long,
        val bowlerId: String
    ) : MatchEvent

    data class Delivery(
        override val id: String,
        override val sequenceNumber: Long,
        override val timestampEpochMs: Long,
        val outcome: DeliveryOutcome,
        val runsRan: Int = 0,
        val dismissal: DismissalDetails? = null
    ) : MatchEvent

    data class NewBatter(
        override val id: String,
        override val sequenceNumber: Long,
        override val timestampEpochMs: Long,
        val batterId: String
    ) : MatchEvent

    data class BatterRetired(
        override val id: String,
        override val sequenceNumber: Long,
        override val timestampEpochMs: Long,
        val batterId: String,
        val isOut: Boolean
    ) : MatchEvent

    data class EventVoided(
        override val id: String,
        override val sequenceNumber: Long,
        override val timestampEpochMs: Long,
        val targetEventId: String
    ) : MatchEvent

    data class RulesAdjusted(
        override val id: String,
        override val sequenceNumber: Long,
        override val timestampEpochMs: Long,
        val newMaxOvers: Int? = null,
        val newTargetRuns: Int? = null,
        val reason: String = "Rain / DLS"
    ) : MatchEvent
}

/**
 * Draft events provided by callers without store-assigned id, sequenceNumber, or timestamp.
 * The EventStore assigns id, sequenceNumber, and timestampEpochMs atomically in a single transaction.
 */
sealed interface MatchEventDraft {
    data class InningsStarted(
        val inningsNumber: Int,
        val battingTeamId: String,
        val bowlingTeamId: String,
        val strikerId: String,
        val nonStrikerId: String
    ) : MatchEventDraft

    data class BowlerSelected(
        val bowlerId: String
    ) : MatchEventDraft

    data class Delivery(
        val outcome: DeliveryOutcome,
        val runsRan: Int = 0,
        val dismissal: DismissalDetails? = null
    ) : MatchEventDraft

    data class NewBatter(
        val batterId: String
    ) : MatchEventDraft

    data class BatterRetired(
        val batterId: String,
        val isOut: Boolean
    ) : MatchEventDraft

    data class EventVoided(
        val targetEventId: String
    ) : MatchEventDraft

    data class RulesAdjusted(
        val newMaxOvers: Int? = null,
        val newTargetRuns: Int? = null,
        val reason: String = "Rain / DLS"
    ) : MatchEventDraft

    fun toEvent(id: String, sequenceNumber: Long, timestampEpochMs: Long): MatchEvent = when (this) {
        is InningsStarted -> MatchEvent.InningsStarted(
            id = id,
            sequenceNumber = sequenceNumber,
            timestampEpochMs = timestampEpochMs,
            inningsNumber = inningsNumber,
            battingTeamId = battingTeamId,
            bowlingTeamId = bowlingTeamId,
            strikerId = strikerId,
            nonStrikerId = nonStrikerId
        )
        is BowlerSelected -> MatchEvent.BowlerSelected(
            id = id,
            sequenceNumber = sequenceNumber,
            timestampEpochMs = timestampEpochMs,
            bowlerId = bowlerId
        )
        is Delivery -> MatchEvent.Delivery(
            id = id,
            sequenceNumber = sequenceNumber,
            timestampEpochMs = timestampEpochMs,
            outcome = outcome,
            runsRan = runsRan,
            dismissal = dismissal
        )
        is NewBatter -> MatchEvent.NewBatter(
            id = id,
            sequenceNumber = sequenceNumber,
            timestampEpochMs = timestampEpochMs,
            batterId = batterId
        )
        is BatterRetired -> MatchEvent.BatterRetired(
            id = id,
            sequenceNumber = sequenceNumber,
            timestampEpochMs = timestampEpochMs,
            batterId = batterId,
            isOut = isOut
        )
        is EventVoided -> MatchEvent.EventVoided(
            id = id,
            sequenceNumber = sequenceNumber,
            timestampEpochMs = timestampEpochMs,
            targetEventId = targetEventId
        )
        is RulesAdjusted -> MatchEvent.RulesAdjusted(
            id = id,
            sequenceNumber = sequenceNumber,
            timestampEpochMs = timestampEpochMs,
            newMaxOvers = newMaxOvers,
            newTargetRuns = newTargetRuns,
            reason = reason
        )
    }
}
