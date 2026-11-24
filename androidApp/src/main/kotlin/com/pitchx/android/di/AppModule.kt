package com.pitchx.android.di

import com.pitchx.android.scoring.ScoringViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val androidAppModule = module {
    viewModel { ScoringViewModel(get(), get()) }
}
