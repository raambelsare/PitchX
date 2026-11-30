package com.pitchx.android.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pitchx.android.matches.MatchListScreen
import com.pitchx.android.matches.MatchListViewModel
import com.pitchx.android.scoring.ScoringIntent
import com.pitchx.android.scoring.ScoringScreen
import com.pitchx.android.scoring.ScoringViewModel
import com.pitchx.android.setup.MatchSetupScreen
import com.pitchx.android.setup.MatchSetupViewModel
import org.koin.androidx.compose.koinViewModel

object PitchXRoutes {
    const val MATCH_LIST = "match_list"
    const val MATCH_SETUP = "match_setup"
    const val SCORING = "scoring/{matchId}"

    fun scoringRoute(matchId: String): String = "scoring/$matchId"
}

@Composable
fun PitchXNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = PitchXRoutes.MATCH_LIST) {
        composable(PitchXRoutes.MATCH_LIST) {
            MatchListRoute(
                onCreateMatch = { navController.navigate(PitchXRoutes.MATCH_SETUP) },
                onOpenMatch = { id -> navController.navigate(PitchXRoutes.scoringRoute(id)) }
            )
        }
        composable(PitchXRoutes.MATCH_SETUP) {
            MatchSetupRoute(
                onBack = { navController.popBackStack() },
                onMatchCreated = { id ->
                    navController.navigate(PitchXRoutes.scoringRoute(id)) {
                        popUpTo(PitchXRoutes.MATCH_LIST)
                    }
                }
            )
        }
        composable(
            route = PitchXRoutes.SCORING,
            arguments = listOf(navArgument("matchId") { type = NavType.StringType })
        ) { entry ->
            val matchId = entry.arguments?.getString("matchId") ?: return@composable
            ScoringRoute(matchId = matchId)
        }
    }
}

@Composable
private fun MatchListRoute(onCreateMatch: () -> Unit, onOpenMatch: (String) -> Unit) {
    val viewModel: MatchListViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsState()
    MatchListScreen(
        uiState = uiState,
        onCreateMatch = onCreateMatch,
        onOpenMatch = onOpenMatch,
        onRequestDelete = viewModel::requestDeleteMatch,
        onConfirmDelete = viewModel::confirmDeleteMatch,
        onDismissDelete = viewModel::dismissDeleteDialog,
        onRetry = viewModel::observeMatches
    )
}

@Composable
private fun MatchSetupRoute(onBack: () -> Unit, onMatchCreated: (String) -> Unit) {
    val viewModel: MatchSetupViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(viewModel) {
        viewModel.createdMatchId.collect { matchId -> onMatchCreated(matchId) }
    }
    MatchSetupScreen(uiState = uiState, onIntent = viewModel::onIntent, onBack = onBack)
}

@Composable
private fun ScoringRoute(matchId: String) {
    val viewModel: ScoringViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(matchId) {
        viewModel.processIntent(ScoringIntent.LoadMatch(matchId))
    }
    ScoringScreen(uiState = uiState, onIntent = viewModel::processIntent)
}
