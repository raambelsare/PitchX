package com.pitchx.shared.data.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
internal data class RemoteMatchDto(
    val id: String,
    val title: String,
    @SerialName("match_format") val matchFormat: String,
    val overs: Int,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("is_public") val isPublic: Boolean = false,
    @SerialName("rules_json") val rulesJson: JsonElement? = null,
    @SerialName("team_a_json") val teamAJson: JsonElement? = null,
    @SerialName("team_b_json") val teamBJson: JsonElement? = null,
    @SerialName("toss_winner_team_id") val tossWinnerTeamId: String? = null,
    @SerialName("toss_elected_to_bat") val tossElectedToBat: Boolean? = null,
    @SerialName("match_status") val matchStatus: String = "SETUP",
    @SerialName("match_result_json") val matchResultJson: JsonElement? = null,
    @SerialName("client_created_at") val clientCreatedAt: Long? = null
)

@Serializable
internal data class RemoteMatchEventDto(
    val id: String,
    @SerialName("match_id") val matchId: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("innings_number") val inningsNumber: Int,
    @SerialName("sequence_number") val sequenceNumber: Long,
    @SerialName("timestamp_epoch_ms") val timestampEpochMs: Long,
    @SerialName("event_type") val eventType: String,
    @SerialName("event_payload_json") val eventPayloadJson: JsonElement,
    @SerialName("voided_at") val voidedAt: String? = null,
    @SerialName("voided_by_event_id") val voidedByEventId: String? = null
)
