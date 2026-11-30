package com.pitchx.shared.domain.model.scoring

enum class MatchPreset(
    val displayName: String,
    val defaultRules: MatchRules
) {
    LEATHER("Leather", MatchRules.STANDARD_LEATHER_BALL),
    TENNIS("Tennis", MatchRules.TENNIS_BALL),
    BOX("Box", MatchRules.BOX_CRICKET_5_BALLS),
    CUSTOM("Custom", MatchRules.STANDARD_LEATHER_BALL)
}
