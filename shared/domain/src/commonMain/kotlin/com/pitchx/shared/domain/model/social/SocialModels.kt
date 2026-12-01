package com.pitchx.shared.domain.model.social

import com.pitchx.shared.domain.engine.PlayerCareerStats
import com.pitchx.shared.domain.model.scoring.MatchPreset

data class UserProfile(
    val userId: String,
    val username: String,
    val displayName: String,
    val bio: String = "",
    val city: String = "",
    val battingStyle: String = "",
    val bowlingStyle: String = "",
    val isProfilePublic: Boolean = true,
    val showImportedStats: Boolean = true,
    val allowFollowers: Boolean = true
)

data class LinkedParticipant(
    val playerId: String,
    val playerName: String,
    val linkedUserId: String?,
    val teamName: String,
    val runsScored: Int,
    val ballsFaced: Int,
    val wicketsTaken: Int,
    val oversBowled: String
)

data class FeedMatchItem(
    val matchId: String,
    val title: String,
    val format: MatchPreset,
    val resultSummary: String,
    val teamAScore: String,
    val teamBScore: String,
    val playedAt: Long,
    val participants: List<LinkedParticipant>
)

enum class CareerStatSource {
    MANUAL,
    CRICHEROES_IMPORT
}

data class CareerStatRecord(
    val id: String,
    val userId: String,
    val source: CareerStatSource,
    val format: MatchPreset?,
    val matches: Int,
    val innings: Int,
    val runsScored: Int,
    val highScore: Int,
    val fifties: Int,
    val hundreds: Int,
    val fours: Int,
    val sixes: Int,
    val wicketsTaken: Int,
    val bestBowling: String = "0/0",
    val economyRate: Double = 0.0,
    val catches: Int = 0,
    val updatedAt: Long = 0L
)

enum class CertificateCategory {
    BATTING,
    BOWLING,
    TOURNAMENT,
    MILESTONE,
    CRICHEROES
}

data class PlayerCertificate(
    val id: String,
    val userId: String,
    val title: String,
    val category: CertificateCategory,
    val matchId: String? = null,
    val awardedAt: Long = 0L,
    val detail: String = ""
)

data class CricHeroesImportPreview(
    val records: List<CareerStatRecord>,
    val certificates: List<PlayerCertificate>,
    val rawPayloadJson: String
)

data class PublicPlayerProfileBundle(
    val profile: UserProfile,
    val verifiedStats: PlayerCareerStats,
    val importedStats: List<CareerStatRecord>,
    val certificates: List<PlayerCertificate>,
    val isFollowing: Boolean = false
)
