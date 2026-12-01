package com.pitchx.shared.data.social

import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.social.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class RemoteUserProfileDto(
    @SerialName("user_id") val userId: String,
    val username: String,
    @SerialName("display_name") val displayName: String,
    val bio: String = "",
    val city: String = "",
    @SerialName("batting_style") val battingStyle: String = "",
    @SerialName("bowling_style") val bowlingStyle: String = "",
    @SerialName("is_profile_public") val isProfilePublic: Boolean = true,
    @SerialName("show_imported_stats") val showImportedStats: Boolean = true
) {
    fun toDomain(allowFollowers: Boolean = true) = UserProfile(
        userId = userId,
        username = username,
        displayName = displayName,
        bio = bio,
        city = city,
        battingStyle = battingStyle,
        bowlingStyle = bowlingStyle,
        isProfilePublic = isProfilePublic,
        showImportedStats = showImportedStats,
        allowFollowers = allowFollowers
    )
}

@Serializable
internal data class RemoteFollowDto(
    @SerialName("follower_id") val followerId: String,
    @SerialName("following_id") val followingId: String
)

@Serializable
internal data class RemoteParticipantDto(
    @SerialName("match_id") val matchId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("player_id") val playerId: String,
    @SerialName("team_name") val teamName: String,
    @SerialName("runs_scored") val runsScored: Int = 0,
    @SerialName("balls_faced") val ballsFaced: Int = 0,
    @SerialName("wickets_taken") val wicketsTaken: Int = 0,
    @SerialName("runs_conceded") val runsConceded: Int = 0,
    @SerialName("overs_bowled") val oversBowled: String = "0.0"
)

@Serializable
internal data class RemoteCareerStatRecordDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val source: String,
    val format: String,
    val matches: Int = 0,
    val innings: Int = 0,
    @SerialName("runs_scored") val runsScored: Int = 0,
    @SerialName("high_score") val highScore: Int = 0,
    val fifties: Int = 0,
    val hundreds: Int = 0,
    val fours: Int = 0,
    val sixes: Int = 0,
    @SerialName("wickets_taken") val wicketsTaken: Int = 0,
    @SerialName("best_bowling") val bestBowling: String = "0/0",
    @SerialName("economy_rate") val economyRate: Double = 0.0,
    val catches: Int = 0
) {
    fun toDomain(): CareerStatRecord = CareerStatRecord(
        id = id,
        userId = userId,
        source = if (source == CareerStatSource.CRICHEROES_IMPORT.name) CareerStatSource.CRICHEROES_IMPORT else CareerStatSource.MANUAL,
        format = parsePresetOrNull(format),
        matches = matches,
        innings = innings,
        runsScored = runsScored,
        highScore = highScore,
        fifties = fifties,
        hundreds = hundreds,
        fours = fours,
        sixes = sixes,
        wicketsTaken = wicketsTaken,
        bestBowling = bestBowling,
        economyRate = economyRate,
        catches = catches
    )
}

@Serializable
internal data class RemoteCertificateDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val title: String,
    val category: String,
    @SerialName("match_id") val matchId: String? = null
) {
    fun toDomain(): PlayerCertificate = PlayerCertificate(
        id = id,
        userId = userId,
        title = title,
        category = CertificateCategory.entries.firstOrNull { it.name == category } ?: CertificateCategory.MILESTONE,
        matchId = matchId
    )
}

@Serializable
internal data class LinkedParticipantJsonDto(
    val playerId: String,
    val playerName: String,
    val linkedUserId: String? = null,
    val teamName: String,
    val runsScored: Int,
    val ballsFaced: Int,
    val wicketsTaken: Int,
    val oversBowled: String
) {
    fun toDomain() = LinkedParticipant(playerId, playerName, linkedUserId, teamName, runsScored, ballsFaced, wicketsTaken, oversBowled)
}

internal fun LinkedParticipant.toJsonDto() = LinkedParticipantJsonDto(
    playerId, playerName, linkedUserId, teamName, runsScored, ballsFaced, wicketsTaken, oversBowled
)

internal fun parsePresetOrNull(raw: String): MatchPreset? = when (raw.uppercase()) {
    "LEATHER" -> MatchPreset.LEATHER
    "TENNIS" -> MatchPreset.TENNIS
    "BOX" -> MatchPreset.BOX
    "CUSTOM" -> MatchPreset.CUSTOM
    else -> null
}
