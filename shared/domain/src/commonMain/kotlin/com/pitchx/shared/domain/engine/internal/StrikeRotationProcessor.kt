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
        var striker = strikerId
        var nonStriker = nonStrikerId

        // Strike rotation based on physical runs ran
        if (runsRan % 2 != 0) {
            val temp = striker
            striker = nonStriker
            nonStriker = temp
        }

        // End of over swap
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
