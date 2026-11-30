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
import com.pitchx.android.auth.AuthScreen
import com.pitchx.android.auth.AuthViewModel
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
    const val AUTH = "auth"
    const val SCORING = "scoring/{matchId}"
    const val SCORECARD = "scorecard/{matchId}?readOnly={readOnly}"

    fun scoringRoute(matchId: String): String = "scoring/$matchId"
    fun scorecardRoute(matchId: String, readOnly: Boolean = false): String =
        "scorecard/$matchId?readOnly=$readOnly"
}

@Composable
fun PitchXNavHost(navController: NavHostController = rememberNavController()) {
    val stringArg = listOf(navArgument("matchId") { type = NavType.StringType })
    val scorecardArgs = stringArg + navArgument("readOnly") { type = NavType.BoolType; defaultValue = false }
    NavHost(navController = navController, startDestination = PitchXRoutes.MATCH_LIST) {
        composable(PitchXRoutes.MATCH_LIST) {
            MatchListRoute(
                onCreateMatch = { navController.navigate(PitchXRoutes.MATCH_SETUP) },
                onOpenAuth = { navController.navigate(PitchXRoutes.AUTH) },
                onOpenSpectatorScorecard = { id -> navController.navigate(PitchXRoutes.scorecardRoute(id, readOnly = true)) },
                onOpenMatch = { id, status ->
                    val route = if (status == MatchStatus.COMPLETED) PitchXRoutes.scorecardRoute(id) else PitchXRoutes.scoringRoute(id)
                    navController.navigate(route)
                }
            )
        }
        composable(PitchXRoutes.AUTH) { AuthRoute(onBack = { navController.popBackStack() }) }
        composable(PitchXRoutes.MATCH_SETUP) {
            MatchSetupRoute(
                onBack = { navController.popBackStack() },
                onMatchCreated = { id -> navController.navigate(PitchXRoutes.scoringRoute(id)) { popUpTo(PitchXRoutes.MATCH_LIST) } }
            )
        }
        composable(route = PitchXRoutes.SCORING, arguments = stringArg) { entry ->
            val matchId = entry.arguments?.getString("matchId") ?: return@composable
            ScoringRoute(matchId = matchId, onOpenScorecard = { navController.navigate(PitchXRoutes.scorecardRoute(matchId)) })
        }
        composable(route = PitchXRoutes.SCORECARD, arguments = scorecardArgs) { entry ->
            val matchId = entry.arguments?.getString("matchId") ?: return@composable
            val readOnly = entry.arguments?.getBoolean("readOnly") ?: false
            ScorecardRoute(matchId = matchId, isReadOnly = readOnly, onBack = { navController.popBackStack() })
        }
    }
}

@Composable
private fun AuthRoute(onBack: () -> Unit) {
    val viewModel: AuthViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsState()
    AuthScreen(
        uiState = uiState,
        onEmailChange = viewModel::updateEmail,
        onPasswordChange = viewModel::updatePassword,
        onOtpChange = viewModel::updateOtpCode,
        onToggleOtpMode = viewModel::toggleOtpMode,
        onToggleSignUp = viewModel::toggleSignUpMode,
        onSubmitPassword = viewModel::submitEmailPassword,
        onSendOtp = viewModel::sendOtp,
        onVerifyOtp = viewModel::verifyOtp,
        onContinueOffline = viewModel::continueOffline,
        onSignOut = viewModel::signOut,
        onBack = onBack
    )
}

@Composable
private fun MatchListRoute(
    onCreateMatch: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenSpectatorScorecard: (String) -> Unit,
    onOpenMatch: (String, MatchStatus) -> Unit
) {
    val viewModel: MatchListViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val authState by viewModel.authState.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()
    val showWatchDialog by viewModel.showWatchDialog.collectAsState()
    LaunchedEffect(viewModel) {
        viewModel.spectatorMatchId.collect { matchId -> onOpenSpectatorScorecard(matchId) }
    }
    MatchListScreen(
        uiState = uiState,
        onCreateMatch = onCreateMatch,
        onOpenMatch = onOpenMatch,
        onRequestDelete = viewModel::requestDeleteMatch,
        onConfirmDelete = viewModel::confirmDeleteMatch,
        onDismissDelete = viewModel::dismissDeleteDialog,
        onRetry = viewModel::observeMatches,
        syncStatus = syncStatus,
        authState = authState,
        syncMessage = syncMessage,
        showWatchDialog = showWatchDialog,
        onOpenAuth = onOpenAuth,
        onSyncNow = viewModel::syncNow,
        onOpenWatchDialog = viewModel::openWatchDialog,
        onDismissWatchDialog = viewModel::dismissWatchDialog,
        onWatchPublicMatch = viewModel::watchPublicMatch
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
private fun ScorecardRoute(matchId: String, isReadOnly: Boolean, onBack: () -> Unit) {
    val viewModel: ScorecardViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(matchId, isReadOnly) { viewModel.loadScorecard(matchId, isReadOnly) }
    ScorecardScreen(
        uiState = uiState,
        onSelectTab = viewModel::selectInningsTab,
        onBack = onBack,
        onTogglePublic = viewModel::togglePublic
    )
}
