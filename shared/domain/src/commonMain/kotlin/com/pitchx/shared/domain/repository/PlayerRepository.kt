package com.pitchx.shared.domain.repository

import com.pitchx.shared.domain.model.scoring.Player
import com.pitchx.shared.domain.model.scoring.ScoringResult

interface PlayerRepository {
    suspend fun getAllPlayers(): ScoringResult<List<Player>>
    suspend fun findByNameIgnoreCase(name: String): ScoringResult<Player?>
    suspend fun resolveOrCreatePlayers(names: List<String>): ScoringResult<List<Player>>
}
