package com.pitchx.shared.domain.repository

import com.pitchx.shared.domain.model.scoring.MatchResult
import com.pitchx.shared.domain.model.scoring.MatchState
import com.pitchx.shared.domain.model.scoring.ScoringResult

interface MatchScoringRepository {
    suspend fun saveMatchState(matchState: MatchState): ScoringResult<Unit>
    suspend fun getMatchState(matchId: String): ScoringResult<MatchState>
    suspend fun updateMatchResult(matchId: String, matchResult: MatchResult): ScoringResult<Unit>
}
