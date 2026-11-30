package com.pitchx.shared.domain.engine.internal

internal data class StrikeRotationResult(
    val currentStriker: String,
    val currentNonStriker: String,
    val isOverComplete: Boolean
)

internal object StrikeRotationProcessor {
    fun rotateStrike(
        strikerId: String,
        nonStrikerId: String,
        runsRan: Int,
        isOverComplete: Boolean
    ): StrikeRotationResult {
        if (nonStrikerId.isEmpty()) {
            // Last-Man-Standing: lone batter stays on strike regardless of runs or over completion
            return StrikeRotationResult(
                currentStriker = strikerId,
                currentNonStriker = "",
                isOverComplete = isOverComplete
            )
        }

        var striker = strikerId
        var nonStriker = nonStrikerId

        if (runsRan % 2 != 0) {
            val temp = striker
            striker = nonStriker
            nonStriker = temp
        }

        if (isOverComplete) {
            val temp = striker
            striker = nonStriker
            nonStriker = temp
        }

        return StrikeRotationResult(
            currentStriker = striker,
            currentNonStriker = nonStriker,
            isOverComplete = isOverComplete
        )
    }
}
