package com.pitchx.shared.domain.model

enum class MatchFormat {
    LEATHER_BALL,
    TENNIS_BALL,
    BOX_CRICKET,
    CUSTOM
}

data class Match(
    val id: String,
    val title: String,
    val format: MatchFormat,
    val overs: Int,
    val createdAt: Long,
    val isSynced: Boolean = false
)

