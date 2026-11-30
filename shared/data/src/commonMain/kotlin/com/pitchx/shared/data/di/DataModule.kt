package com.pitchx.shared.data.di

import com.pitchx.shared.data.local.DatabaseDriverFactory
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.local.PitchXDatabaseFactory
import com.pitchx.shared.data.remote.HttpClientEngineProvider
import com.pitchx.shared.data.remote.PitchXHttpClientFactory
import com.pitchx.shared.data.repository.EventStoreImpl
import com.pitchx.shared.data.repository.MatchRepositoryImpl
import com.pitchx.shared.data.repository.MatchScoringRepositoryImpl
import com.pitchx.shared.data.repository.PlayerRepositoryImpl
import com.pitchx.shared.domain.repository.EventStore
import com.pitchx.shared.domain.repository.MatchRepository
import com.pitchx.shared.domain.repository.MatchScoringRepository
import com.pitchx.shared.domain.repository.PlayerRepository
import com.pitchx.shared.domain.util.DefaultTimeProvider
import com.pitchx.shared.domain.util.IdGenerator
import com.pitchx.shared.domain.util.TimeProvider
import com.pitchx.shared.domain.util.UuidIdGenerator
import org.koin.dsl.module

val dataModule = module {
    single<PitchXDatabase> {
        PitchXDatabaseFactory.createDatabase(get<DatabaseDriverFactory>())
    }

    single {
        PitchXHttpClientFactory.createClient(get<HttpClientEngineProvider>())
    }

    single<IdGenerator> { UuidIdGenerator() }
    single<TimeProvider> { DefaultTimeProvider() }

    single<MatchRepository> {
        MatchRepositoryImpl(
            database = get(),
            dispatchers = get()
        )
    }

    single<EventStore> {
        EventStoreImpl(
            database = get(),
            idGenerator = get(),
            timeProvider = get(),
            dispatchers = get()
        )
    }

    single<MatchScoringRepository> {
        MatchScoringRepositoryImpl(
            database = get(),
            dispatchers = get(),
            timeProvider = get()
        )
    }

    single<PlayerRepository> {
        PlayerRepositoryImpl(
            database = get(),
            idGenerator = get(),
            timeProvider = get(),
            dispatchers = get()
        )
    }
}
