package com.pitchx.shared.domain.engine.internal

import com.pitchx.shared.domain.model.scoring.InningsEndReason
import com.pitchx.shared.domain.model.scoring.MatchRules
import com.pitchx.shared.domain.model.scoring.OverState

internal data class InningsCompletionStatus(
    val isInningsComplete: Boolean,
    val completionReason: InningsEndReason?
)

internal object InningsCompletionProcessor {
    fun checkCompletion(
        targetRuns: Int?,
        currentRuns: Int,
        updatedOver: OverState,
        rules: MatchRules
    ): InningsCompletionStatus {
        if (targetRuns != null && currentRuns >= targetRuns) {
            return InningsCompletionStatus(
                isInningsComplete = true,
                completionReason = InningsEndReason.TARGET_ACHIEVED
            )
        }

        val isInningsMaxOvers = updatedOver.isOverComplete && updatedOver.overNumber >= rules.maxOvers
        if (isInningsMaxOvers) {
            return InningsCompletionStatus(
                isInningsComplete = true,
                completionReason = InningsEndReason.MAX_OVERS_REACHED
            )
        }

        return InningsCompletionStatus(
            isInningsComplete = false,
            completionReason = null
        )
    }
}
