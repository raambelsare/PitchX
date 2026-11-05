package com.pitchx.shared.domain.repository

import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.domain.model.Match
import kotlinx.coroutines.flow.Flow

interface MatchRepository {
    fun observeAllMatches(): Flow<List<Match>>
    suspend fun getMatchById(id: String): Match?
    suspend fun saveMatch(match: Match): PitchXResult<Unit>
    suspend fun deleteMatch(id: String): PitchXResult<Unit>
    suspend fun markMatchSynced(id: String): PitchXResult<Unit>
}

