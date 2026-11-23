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
    val dismissedAtEnd: PitchEnd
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
}
