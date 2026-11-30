package com.pitchx.shared.data.repository

import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.domain.model.scoring.Player
import com.pitchx.shared.domain.model.scoring.ScoringError
import com.pitchx.shared.domain.model.scoring.ScoringResult
import com.pitchx.shared.domain.repository.PlayerRepository
import com.pitchx.shared.domain.util.IdGenerator
import com.pitchx.shared.domain.util.TimeProvider
import kotlinx.coroutines.withContext

class PlayerRepositoryImpl(
    private val database: PitchXDatabase,
    private val idGenerator: IdGenerator,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatcherProvider
) : PlayerRepository {

    private val queries = database.pitchXDatabaseQueries

    override suspend fun getAllPlayers(): ScoringResult<List<Player>> = withContext(dispatchers.io) {
        try {
            val players = queries.selectAllPlayers().executeAsList().map { Player(it.id, it.name) }
            ScoringResult.Success(players)
        } catch (e: Throwable) {
            ScoringResult.Failure(ScoringError.StorageError(e.message ?: "Failed to load players", e))
        }
    }

    override suspend fun findByNameIgnoreCase(name: String): ScoringResult<Player?> = withContext(dispatchers.io) {
        try {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return@withContext ScoringResult.Success(null)
            val rec = queries.selectPlayerByNameIgnoreCase(trimmed).executeAsOneOrNull()
            ScoringResult.Success(rec?.let { Player(it.id, it.name) })
        } catch (e: Throwable) {
            ScoringResult.Failure(ScoringError.StorageError(e.message ?: "Failed to find player", e))
        }
    }

    override suspend fun resolveOrCreatePlayers(names: List<String>): ScoringResult<List<Player>> =
        withContext(dispatchers.io) {
            try {
                val resolved = mutableListOf<Player>()
                val batchCache = mutableMapOf<String, Player>()
                database.transaction {
                    for (rawName in names) {
                        val trimmed = rawName.trim()
                        if (trimmed.isEmpty()) continue
                        val key = trimmed.lowercase()
                        val cached = batchCache[key]
                        if (cached != null) {
                            resolved.add(cached)
                            continue
                        }
                        val existing = queries.selectPlayerByNameIgnoreCase(trimmed).executeAsOneOrNull()
                        val player = if (existing != null) {
                            Player(existing.id, existing.name)
                        } else {
                            val newId = idGenerator.generate()
                            queries.insertPlayer(newId, trimmed, timeProvider.nowEpochMs())
                            Player(newId, trimmed)
                        }
                        batchCache[key] = player
                        resolved.add(player)
                    }
                }
                ScoringResult.Success(resolved)
            } catch (e: Throwable) {
                ScoringResult.Failure(ScoringError.StorageError(e.message ?: "Failed to resolve players", e))
            }
        }
}
