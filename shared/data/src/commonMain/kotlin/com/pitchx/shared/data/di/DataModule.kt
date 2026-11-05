package com.pitchx.shared.data.di

import com.pitchx.shared.data.local.DatabaseDriverFactory
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.local.PitchXDatabaseFactory
import com.pitchx.shared.data.remote.HttpClientEngineProvider
import com.pitchx.shared.data.remote.PitchXHttpClientFactory
import com.pitchx.shared.data.repository.MatchRepositoryImpl
import com.pitchx.shared.domain.repository.MatchRepository
import org.koin.dsl.module

val dataModule = module {
    single<PitchXDatabase> {
        PitchXDatabaseFactory.createDatabase(get<DatabaseDriverFactory>())
    }

    single {
        PitchXHttpClientFactory.createClient(get<HttpClientEngineProvider>())
    }

    single<MatchRepository> {
        MatchRepositoryImpl(
            database = get(),
            dispatchers = get()
        )
    }
}

