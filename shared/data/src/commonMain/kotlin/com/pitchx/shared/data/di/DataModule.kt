package com.pitchx.shared.data.di

import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.data.auth.InMemorySessionStorage
import com.pitchx.shared.data.auth.SessionStorage
import com.pitchx.shared.data.auth.SupabaseAuthRepositoryImpl
import com.pitchx.shared.data.local.DatabaseDriverFactory
import com.pitchx.shared.data.local.PitchXDatabase
import com.pitchx.shared.data.local.PitchXDatabaseFactory
import com.pitchx.shared.data.remote.HttpClientEngineProvider
import com.pitchx.shared.data.remote.PitchXHttpClientFactory
import com.pitchx.shared.data.repository.EventStoreImpl
import com.pitchx.shared.data.repository.MatchRepositoryImpl
import com.pitchx.shared.data.repository.MatchScoringRepositoryImpl
import com.pitchx.shared.data.repository.PlayerRepositoryImpl
import com.pitchx.shared.data.repository.TournamentRepositoryImpl
import com.pitchx.shared.data.settings.InMemoryPreferencesStorage
import com.pitchx.shared.data.settings.PreferencesStorage
import com.pitchx.shared.data.settings.SettingsRepositoryImpl
import com.pitchx.shared.data.social.AccountProfileRepositoryImpl
import com.pitchx.shared.data.social.SupabaseSocialFeedRepositoryImpl
import com.pitchx.shared.data.sync.MatchSyncEngine
import com.pitchx.shared.domain.repository.AccountProfileRepository
import com.pitchx.shared.domain.repository.AuthRepository
import com.pitchx.shared.domain.repository.EventStore
import com.pitchx.shared.domain.repository.MatchRepository
import com.pitchx.shared.domain.repository.MatchScoringRepository
import com.pitchx.shared.domain.repository.MatchSyncRepository
import com.pitchx.shared.domain.repository.PlayerRepository
import com.pitchx.shared.domain.repository.SettingsRepository
import com.pitchx.shared.domain.repository.SocialFeedRepository
import com.pitchx.shared.domain.repository.TournamentRepository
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

    single { SupabaseConfig() }

    single<SessionStorage> { InMemorySessionStorage() }

    single<AuthRepository> {
        SupabaseAuthRepositoryImpl(
            config = get(),
            httpClient = get(),
            sessionStorage = get()
        )
    }

    single<MatchSyncRepository> {
        MatchSyncEngine(
            config = get(),
            httpClient = get(),
            database = get(),
            sessionStorage = get(),
            timeProvider = get(),
            dispatcherProvider = get()
        )
    }

    single<TournamentRepository> {
        TournamentRepositoryImpl(
            database = get(),
            matchScoringRepository = get(),
            eventStore = get(),
            idGenerator = get(),
            timeProvider = get(),
            dispatchers = get()
        )
    }

    single<PreferencesStorage> { InMemoryPreferencesStorage() }

    single<SettingsRepository> {
        SettingsRepositoryImpl(
            storage = get(),
            config = get(),
            httpClient = get(),
            sessionStorage = get(),
            dispatchers = get()
        )
    }

    single<SocialFeedRepository> {
        SupabaseSocialFeedRepositoryImpl(
            config = get(),
            httpClient = get(),
            database = get(),
            sessionStorage = get(),
            tournamentRepository = get(),
            timeProvider = get(),
            dispatchers = get()
        )
    }

    single<AccountProfileRepository> {
        AccountProfileRepositoryImpl(
            config = get(),
            httpClient = get(),
            database = get(),
            sessionStorage = get(),
            tournamentRepository = get(),
            settingsRepository = get(),
            timeProvider = get(),
            dispatchers = get()
        )
    }
}
