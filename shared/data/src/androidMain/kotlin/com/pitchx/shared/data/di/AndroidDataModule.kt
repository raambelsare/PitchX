package com.pitchx.shared.data.di

import android.content.Context
import com.pitchx.shared.data.local.AndroidDatabaseDriverFactory
import com.pitchx.shared.data.local.DatabaseDriverFactory
import com.pitchx.shared.data.remote.HttpClientEngineProvider
import com.pitchx.shared.data.remote.OkHttpEngineProvider
import org.koin.dsl.module

fun androidDataModule(context: Context) = module {
    single<DatabaseDriverFactory> {
        AndroidDatabaseDriverFactory(context.applicationContext)
    }

    single<HttpClientEngineProvider> {
        OkHttpEngineProvider()
    }
}

