package com.pitchx.shared.data.di

import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.data.auth.IosSessionStorage
import com.pitchx.shared.data.auth.SessionStorage
import com.pitchx.shared.data.local.DatabaseDriverFactory
import com.pitchx.shared.data.local.IosDatabaseDriverFactory
import com.pitchx.shared.data.remote.DarwinEngineProvider
import com.pitchx.shared.data.remote.HttpClientEngineProvider
import com.pitchx.shared.data.settings.IosPreferencesStorage
import com.pitchx.shared.data.settings.PreferencesStorage
import org.koin.dsl.module

fun iosDataModule(
    supabaseUrl: String = "",
    supabaseAnonKey: String = ""
) = module {
    single<DatabaseDriverFactory> { IosDatabaseDriverFactory() }
    single<HttpClientEngineProvider> { DarwinEngineProvider() }
    single { SupabaseConfig(url = supabaseUrl, anonKey = supabaseAnonKey) }
    single<SessionStorage> { IosSessionStorage() }
    single<PreferencesStorage> { IosPreferencesStorage() }
}
