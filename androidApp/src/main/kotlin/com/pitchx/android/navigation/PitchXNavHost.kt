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
import com.pitchx.android.scorecard.ScorecardScreen
import com.pitchx.android.scorecard.ScorecardViewModel
import com.pitchx.android.scoring.ScoringIntent
import com.pitchx.android.scoring.ScoringScreen
import com.pitchx.android.scoring.ScoringViewModel
import com.pitchx.android.setup.MatchSetupScreen
import com.pitchx.android.setup.MatchSetupViewModel
import com.pitchx.shared.domain.model.scoring.MatchStatus
import org.koin.androidx.compose.koinViewModel

object PitchXRoutes {
    const val MATCH_LIST = "match_list"
    const val MATCH_SETUP = "match_setup"
    const val SCORING = "scoring/{matchId}"
    const val SCORECARD = "scorecard/{matchId}"

    fun scoringRoute(matchId: String): String = "scoring/$matchId"
    fun scorecardRoute(matchId: String): String = "scorecard/$matchId"
}

@Composable
fun PitchXNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = PitchXRoutes.MATCH_LIST) {
        composable(PitchXRoutes.MATCH_LIST) {
            MatchListRoute(
                onCreateMatch = { navController.navigate(PitchXRoutes.MATCH_SETUP) },
                onOpenMatch = { id, status ->
                    val route = if (status == MatchStatus.COMPLETED) PitchXRoutes.scorecardRoute(id) else PitchXRoutes.scoringRoute(id)
                    navController.navigate(route)
                }
            )
        }
        composable(PitchXRoutes.MATCH_SETUP) {
            MatchSetupRoute(
                onBack = { navController.popBackStack() },
                onMatchCreated = { id ->
                    navController.navigate(PitchXRoutes.scoringRoute(id)) { popUpTo(PitchXRoutes.MATCH_LIST) }
                }
            )
        }
        composable(
            route = PitchXRoutes.SCORING,
            arguments = listOf(navArgument("matchId") { type = NavType.StringType })
        ) { entry ->
            val matchId = entry.arguments?.getString("matchId") ?: return@composable
            ScoringRoute(matchId = matchId, onOpenScorecard = { navController.navigate(PitchXRoutes.scorecardRoute(matchId)) })
        }
        composable(
            route = PitchXRoutes.SCORECARD,
            arguments = listOf(navArgument("matchId") { type = NavType.StringType })
        ) { entry ->
            val matchId = entry.arguments?.getString("matchId") ?: return@composable
            ScorecardRoute(matchId = matchId, onBack = { navController.popBackStack() })
        }
    }
}

@Composable
private fun MatchListRoute(onCreateMatch: () -> Unit, onOpenMatch: (String, MatchStatus) -> Unit) {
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
private fun ScoringRoute(matchId: String, onOpenScorecard: () -> Unit) {
    val viewModel: ScoringViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(matchId) { viewModel.processIntent(ScoringIntent.LoadMatch(matchId)) }
    ScoringScreen(uiState = uiState, onIntent = viewModel::processIntent, onOpenScorecard = onOpenScorecard)
}

@Composable
private fun ScorecardRoute(matchId: String, onBack: () -> Unit) {
    val viewModel: ScorecardViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(matchId) { viewModel.loadScorecard(matchId) }
    ScorecardScreen(uiState = uiState, onSelectTab = viewModel::selectInningsTab, onBack = onBack)
}
