package com.pitchx.shared.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import com.pitchx.shared.core.result.PitchXError
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.data.local.Match_record
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.domain.model.Match
import com.pitchx.shared.domain.model.MatchFormat
import com.pitchx.shared.domain.repository.MatchRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class MatchRepositoryImpl(
    private val database: PitchXDatabase,
    private val dispatchers: DispatcherProvider
) : MatchRepository {

    private val queries = database.pitchXDatabaseQueries

    override fun observeAllMatches(): Flow<List<Match>> {
        return queries.selectAllMatches()
            .asFlow()
            .mapToList(dispatchers.io)
            .map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getMatchById(id: String): Match? = withContext(dispatchers.io) {
        queries.selectMatchById(id).executeAsOneOrNull()?.toDomain()
    }

    override suspend fun saveMatch(match: Match): PitchXResult<Unit> = withContext(dispatchers.io) {
        runCatching {
            queries.insertMatch(
                id = match.id,
                title = match.title,
                match_format = match.format.name,
                overs = match.overs.toLong(),
                created_at = match.createdAt,
                synced = if (match.isSynced) 1L else 0L
            )
        }.fold(
            onSuccess = { PitchXResult.Success(Unit) },
            onFailure = { PitchXResult.Failure(PitchXError.Database(it.message ?: "Failed to save match", it)) }
        )
    }

    override suspend fun deleteMatch(id: String): PitchXResult<Unit> = withContext(dispatchers.io) {
        runCatching {
            queries.deleteMatchById(id)
        }.fold(
            onSuccess = { PitchXResult.Success(Unit) },
            onFailure = { PitchXResult.Failure(PitchXError.Database(it.message ?: "Failed to delete match", it)) }
        )
    }

    override suspend fun markMatchSynced(id: String): PitchXResult<Unit> = withContext(dispatchers.io) {
        runCatching {
            queries.markMatchSynced(id)
        }.fold(
            onSuccess = { PitchXResult.Success(Unit) },
            onFailure = { PitchXResult.Failure(PitchXError.Database(it.message ?: "Failed to mark match synced", it)) }
        )
    }

    private fun Match_record.toDomain(): Match {
        val parsedFormat = runCatching { MatchFormat.valueOf(match_format) }.getOrDefault(MatchFormat.CUSTOM)
        return Match(
            id = id,
            title = title,
            format = parsedFormat,
            overs = overs.toInt(),
            createdAt = created_at,
            isSynced = synced == 1L
        )
    }
}

