package com.pitchx.android.di

import com.pitchx.android.matches.MatchListViewModel
import com.pitchx.android.scorecard.ScorecardViewModel
import com.pitchx.android.scoring.ScoringViewModel
import com.pitchx.android.setup.MatchSetupViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val androidAppModule = module {
    viewModel { MatchListViewModel(get()) }
    viewModel { MatchSetupViewModel(get(), get(), get(), get()) }
    viewModel { ScoringViewModel(get(), get()) }
    viewModel { ScorecardViewModel(get(), get()) }
}
