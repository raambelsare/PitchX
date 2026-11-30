package com.pitchx.shared.data.local.serialization

import com.pitchx.shared.domain.model.scoring.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val scoringJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
    classDiscriminator = "type"
}

// -------------------------------------------------------------
// DTOs for MatchRules, TeamRoster, TossResult, MatchResult
// -------------------------------------------------------------

@Serializable
data class MatchRulesDto(
    val maxOvers: Int,
    val ballsPerOver: Int,
    val maxOversPerBowler: Int? = null,
    val playersPerSide: Int,
    val allOutWickets: Int,
    val widePenaltyRuns: Int,
    val noBallPenaltyRuns: Int,
    val hasFreeHitOnNoBall: Boolean,
    val fourBoundaryRuns: Int,
    val sixBoundaryRuns: Int,
    val allowLastManStanding: Boolean = false,
    val runsDeductedOnWicket: Int = 0,
    val rebowlWide: Boolean = true,
    val rebowlNoBall: Boolean = true,
    val preset: String? = null
) {
    fun toDomain(): MatchRules = MatchRules(
        maxOvers = maxOvers,
        ballsPerOver = ballsPerOver,
        maxOversPerBowler = maxOversPerBowler,
        playersPerSide = playersPerSide,
        allOutWickets = allOutWickets,
        widePenaltyRuns = widePenaltyRuns,
        noBallPenaltyRuns = noBallPenaltyRuns,
        hasFreeHitOnNoBall = hasFreeHitOnNoBall,
        fourBoundaryRuns = fourBoundaryRuns,
        sixBoundaryRuns = sixBoundaryRuns,
        allowLastManStanding = allowLastManStanding,
        runsDeductedOnWicket = runsDeductedOnWicket,
        rebowlWide = rebowlWide,
        rebowlNoBall = rebowlNoBall,
        preset = preset?.let { runCatching { MatchPreset.valueOf(it) }.getOrNull() }
    )

    companion object {
        fun fromDomain(rules: MatchRules): MatchRulesDto = MatchRulesDto(
            maxOvers = rules.maxOvers,
            ballsPerOver = rules.ballsPerOver,
            maxOversPerBowler = rules.maxOversPerBowler,
            playersPerSide = rules.playersPerSide,
            allOutWickets = rules.allOutWickets,
            widePenaltyRuns = rules.widePenaltyRuns,
            noBallPenaltyRuns = rules.noBallPenaltyRuns,
            hasFreeHitOnNoBall = rules.hasFreeHitOnNoBall,
            fourBoundaryRuns = rules.fourBoundaryRuns,
            sixBoundaryRuns = rules.sixBoundaryRuns,
            allowLastManStanding = rules.allowLastManStanding,
            runsDeductedOnWicket = rules.runsDeductedOnWicket,
            rebowlWide = rules.rebowlWide,
            rebowlNoBall = rules.rebowlNoBall,
            preset = rules.preset?.name
        )
    }
}

@Serializable
data class PlayerDto(
    val id: String,
    val name: String
) {
    fun toDomain(): Player = Player(id = id, name = name)

    companion object {
        fun fromDomain(player: Player): PlayerDto = PlayerDto(id = player.id, name = player.name)
    }
}

@Serializable
data class TeamRosterDto(
    val teamId: String,
    val teamName: String,
    val squad: List<String> = emptyList(),
    val battingOrder: List<String> = emptyList(),
    val players: List<PlayerDto>? = null
) {
    fun toDomain(): TeamRoster {
        val resolvedPlayers = players?.map { it.toDomain() }
            ?: squad.map { Player(id = it, name = it) }
        val resolvedSquad = if (squad.isNotEmpty()) squad else resolvedPlayers.map { it.id }
        val resolvedOrder = if (battingOrder.isNotEmpty()) battingOrder else resolvedSquad
        return TeamRoster(
            teamId = teamId,
            teamName = teamName,
            squad = resolvedSquad,
            battingOrder = resolvedOrder,
            players = resolvedPlayers
        )
    }

    companion object {
        fun fromDomain(roster: TeamRoster): TeamRosterDto = TeamRosterDto(
            teamId = roster.teamId,
            teamName = roster.teamName,
            squad = roster.squad,
            battingOrder = roster.battingOrder,
            players = roster.players.map { PlayerDto.fromDomain(it) }
        )
    }
}

@Serializable
sealed interface MatchResultDto {
    @Serializable
    data class WinByRuns(val winningTeamId: String, val runMargin: Int) : MatchResultDto
    @Serializable
    data class WinByWickets(val winningTeamId: String, val wicketsMargin: Int, val ballsRemaining: Int) : MatchResultDto
    @Serializable
    data object Tie : MatchResultDto

    fun toDomain(): MatchResult = when (this) {
        is WinByRuns -> MatchResult.WinByRuns(winningTeamId, runMargin)
        is WinByWickets -> MatchResult.WinByWickets(winningTeamId, wicketsMargin, ballsRemaining)
        is Tie -> MatchResult.Tie
    }

    companion object {
        fun fromDomain(result: MatchResult): MatchResultDto = when (result) {
            is MatchResult.WinByRuns -> WinByRuns(result.winningTeamId, result.runMargin)
            is MatchResult.WinByWickets -> WinByWickets(result.winningTeamId, result.wicketsMargin, result.ballsRemaining)
            is MatchResult.Tie -> Tie
        }
    }
}

// -------------------------------------------------------------
// DTOs for MatchEvent
// -------------------------------------------------------------

@Serializable
sealed interface DeliveryOutcomeDto {
    @Serializable
    data class Dot(val dummy: Int = 0) : DeliveryOutcomeDto
    @Serializable
    data class Runs(val runs: Int) : DeliveryOutcomeDto
    @Serializable
    data class Wide(val penaltyRuns: Int = 1, val byesOrOverthrows: Int = 0) : DeliveryOutcomeDto
    @Serializable
    data class NoBall(val penaltyRuns: Int = 1, val runsOffBat: Int = 0, val byesOrLegByes: Int = 0) : DeliveryOutcomeDto
    @Serializable
    data class Bye(val runs: Int) : DeliveryOutcomeDto
    @Serializable
    data class LegBye(val runs: Int) : DeliveryOutcomeDto
    @Serializable
    data class Wicket(val wicketTypeName: String) : DeliveryOutcomeDto
    @Serializable
    data class Penalty(val penaltyRuns: Int) : DeliveryOutcomeDto

    fun toDomain(): DeliveryOutcome = when (this) {
        is Dot -> DeliveryOutcome.Dot()
        is Runs -> DeliveryOutcome.Runs(runs)
        is Wide -> DeliveryOutcome.Wide(penaltyRuns, byesOrOverthrows)
        is NoBall -> DeliveryOutcome.NoBall(penaltyRuns, runsOffBat, byesOrLegByes)
        is Bye -> DeliveryOutcome.Bye(runs)
        is LegBye -> DeliveryOutcome.LegBye(runs)
        is Wicket -> DeliveryOutcome.Wicket(WicketType.valueOf(wicketTypeName))
        is Penalty -> DeliveryOutcome.Penalty(penaltyRuns)
    }

    companion object {
        fun fromDomain(domain: DeliveryOutcome): DeliveryOutcomeDto = when (domain) {
            is DeliveryOutcome.Dot -> Dot()
            is DeliveryOutcome.Runs -> Runs(domain.runs)
            is DeliveryOutcome.Wide -> Wide(domain.penaltyRuns, domain.byesOrOverthrows)
            is DeliveryOutcome.NoBall -> NoBall(domain.penaltyRuns, domain.runsOffBat, domain.byesOrLegByes)
            is DeliveryOutcome.Bye -> Bye(domain.runs)
            is DeliveryOutcome.LegBye -> LegBye(domain.runs)
            is DeliveryOutcome.Wicket -> Wicket(domain.type.name)
            is DeliveryOutcome.Penalty -> Penalty(domain.penaltyRuns)
        }
    }
}

@Serializable
data class DismissalDetailsDto(
    val dismissedBatterId: String,
    val type: String,
    val assistedById: String? = null,
    val dismissedAtEnd: String,
    val bowlerId: String? = null
) {
    fun toDomain(): DismissalDetails = DismissalDetails(
        dismissedBatterId = dismissedBatterId,
        type = WicketType.valueOf(type),
        assistedById = assistedById,
        dismissedAtEnd = PitchEnd.valueOf(dismissedAtEnd),
        bowlerId = bowlerId
    )

    companion object {
        fun fromDomain(details: DismissalDetails): DismissalDetailsDto = DismissalDetailsDto(
            dismissedBatterId = details.dismissedBatterId,
            type = details.type.name,
            assistedById = details.assistedById,
            dismissedAtEnd = details.dismissedAtEnd.name,
            bowlerId = details.bowlerId
        )
    }
}

@Serializable
sealed interface MatchEventPayloadDto {
    @Serializable
    data class InningsStarted(
        val inningsNumber: Int,
        val battingTeamId: String,
        val bowlingTeamId: String,
        val strikerId: String,
        val nonStrikerId: String
    ) : MatchEventPayloadDto

    @Serializable
    data class BowlerSelected(
        val bowlerId: String
    ) : MatchEventPayloadDto

    @Serializable
    data class Delivery(
        val outcome: DeliveryOutcomeDto,
        val runsRan: Int = 0,
        val dismissal: DismissalDetailsDto? = null
    ) : MatchEventPayloadDto

    @Serializable
    data class NewBatter(
        val batterId: String
    ) : MatchEventPayloadDto

    @Serializable
    data class BatterRetired(
        val batterId: String,
        val isOut: Boolean
    ) : MatchEventPayloadDto

    @Serializable
    data class EventVoided(
        val targetEventId: String
    ) : MatchEventPayloadDto

    @Serializable
    data class RulesAdjusted(
        val newMaxOvers: Int? = null,
        val newTargetRuns: Int? = null,
        val reason: String = "Rain / DLS"
    ) : MatchEventPayloadDto

    companion object {
        fun fromDomain(event: MatchEvent): MatchEventPayloadDto = when (event) {
            is MatchEvent.InningsStarted -> InningsStarted(
                inningsNumber = event.inningsNumber,
                battingTeamId = event.battingTeamId,
                bowlingTeamId = event.bowlingTeamId,
                strikerId = event.strikerId,
                nonStrikerId = event.nonStrikerId
            )
            is MatchEvent.BowlerSelected -> BowlerSelected(event.bowlerId)
            is MatchEvent.Delivery -> Delivery(
                outcome = DeliveryOutcomeDto.fromDomain(event.outcome),
                runsRan = event.runsRan,
                dismissal = event.dismissal?.let { DismissalDetailsDto.fromDomain(it) }
            )
            is MatchEvent.NewBatter -> NewBatter(event.batterId)
            is MatchEvent.BatterRetired -> BatterRetired(event.batterId, event.isOut)
            is MatchEvent.EventVoided -> EventVoided(event.targetEventId)
            is MatchEvent.RulesAdjusted -> RulesAdjusted(event.newMaxOvers, event.newTargetRuns, event.reason)
        }

        fun fromDraft(draft: MatchEventDraft): MatchEventPayloadDto = when (draft) {
            is MatchEventDraft.InningsStarted -> InningsStarted(
                inningsNumber = draft.inningsNumber,
                battingTeamId = draft.battingTeamId,
                bowlingTeamId = draft.bowlingTeamId,
                strikerId = draft.strikerId,
                nonStrikerId = draft.nonStrikerId
            )
            is MatchEventDraft.BowlerSelected -> BowlerSelected(draft.bowlerId)
            is MatchEventDraft.Delivery -> Delivery(
                outcome = DeliveryOutcomeDto.fromDomain(draft.outcome),
                runsRan = draft.runsRan,
                dismissal = draft.dismissal?.let { DismissalDetailsDto.fromDomain(it) }
            )
            is MatchEventDraft.NewBatter -> NewBatter(draft.batterId)
            is MatchEventDraft.BatterRetired -> BatterRetired(draft.batterId, draft.isOut)
            is MatchEventDraft.EventVoided -> EventVoided(draft.targetEventId)
            is MatchEventDraft.RulesAdjusted -> RulesAdjusted(draft.newMaxOvers, draft.newTargetRuns, draft.reason)
        }
    }

    fun toDomain(id: String, sequenceNumber: Long, timestampEpochMs: Long): MatchEvent = when (this) {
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
            outcome = outcome.toDomain(),
            runsRan = runsRan,
            dismissal = dismissal?.toDomain()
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
