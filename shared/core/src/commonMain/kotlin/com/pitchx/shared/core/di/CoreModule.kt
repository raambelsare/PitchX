package com.pitchx.shared.core.di

import com.pitchx.shared.core.dispatcher.DefaultDispatcherProvider
import com.pitchx.shared.core.dispatcher.DispatcherProvider
import org.koin.dsl.module

val coreModule = module {
    single<DispatcherProvider> { DefaultDispatcherProvider() }
}

