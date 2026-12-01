package com.pitchx.android.di

import com.pitchx.android.BuildConfig
import com.pitchx.android.account.AccountHubViewModel
import com.pitchx.android.account.PublicUserProfileViewModel
import com.pitchx.android.auth.AndroidSessionStorage
import com.pitchx.android.auth.AuthViewModel
import com.pitchx.android.home.HomeDashboardViewModel
import com.pitchx.android.matches.MatchListViewModel
import com.pitchx.android.players.PlayerProfileViewModel
import com.pitchx.android.players.PlayersDirectoryViewModel
import com.pitchx.android.scorecard.ScorecardViewModel
import com.pitchx.android.scoring.ScoringViewModel
import com.pitchx.android.setup.MatchSetupViewModel
import com.pitchx.android.tournament.CreateTournamentViewModel
import com.pitchx.android.tournament.TournamentDetailViewModel
import com.pitchx.android.tournament.TournamentListViewModel
import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.data.auth.SessionStorage
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val androidAppModule = module {
    single {
        SupabaseConfig(
            url = BuildConfig.SUPABASE_URL,
            anonKey = BuildConfig.SUPABASE_ANON_KEY
        )
    }
    single<SessionStorage> { AndroidSessionStorage(androidContext()) }

    viewModel { AuthViewModel(get(), get()) }
    viewModel { HomeDashboardViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { AccountHubViewModel(get(), get(), get(), get()) }
    viewModel { PublicUserProfileViewModel(get()) }
    viewModel { MatchListViewModel(get(), authRepository = get(), matchSyncRepository = get()) }
    viewModel { MatchSetupViewModel(get(), get(), get(), get(), tournamentRepository = get()) }
    viewModel { ScoringViewModel(get(), get()) }
    viewModel { ScorecardViewModel(get(), get(), matchSyncRepository = get()) }
    viewModel { PlayerProfileViewModel(get(), get()) }
    viewModel { PlayersDirectoryViewModel(get()) }
    viewModel { TournamentListViewModel(get()) }
    viewModel { CreateTournamentViewModel(get()) }
    viewModel { TournamentDetailViewModel(get()) }
}
