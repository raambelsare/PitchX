package com.pitchx.android.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavGraphBuilder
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
import com.pitchx.android.players.PlayerProfileScreen
import com.pitchx.android.players.PlayerProfileViewModel
import com.pitchx.android.players.PlayersDirectoryViewModel
import com.pitchx.android.players.PlayersScreen
import com.pitchx.android.scorecard.ScorecardScreen
import com.pitchx.android.scorecard.ScorecardViewModel
import com.pitchx.android.scoring.ScoringIntent
import com.pitchx.android.scoring.ScoringScreen
import com.pitchx.android.scoring.ScoringViewModel
import com.pitchx.android.setup.MatchSetupScreen
import com.pitchx.android.setup.MatchSetupViewModel
import com.pitchx.android.tournament.*
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.MatchStatus
import org.koin.androidx.compose.koinViewModel

object PitchXRoutes {
    const val MATCH_LIST = "match_list"
    const val MATCH_SETUP = "match_setup?tournamentId={tournamentId}&fixtureId={fixtureId}&teamA={teamA}&teamB={teamB}&preset={preset}"
    const val AUTH = "auth"
    const val SCORING = "scoring/{matchId}"
    const val SCORECARD = "scorecard/{matchId}?readOnly={readOnly}"
    const val PLAYERS = "players"
    const val PLAYER_PROFILE = "player/{playerId}"
    const val TOURNAMENTS = "tournaments"
    const val CREATE_TOURNAMENT = "create_tournament"
    const val TOURNAMENT_DETAIL = "tournament/{tournamentId}"

    fun matchSetupRoute(
        tournamentId: String? = null,
        fixtureId: String? = null,
        teamA: String? = null,
        teamB: String? = null,
        preset: MatchPreset? = null
    ): String {
        if (tournamentId == null || fixtureId == null) return "match_setup"
        return "match_setup?tournamentId=${Uri.encode(tournamentId)}&fixtureId=${Uri.encode(fixtureId)}" +
            "&teamA=${Uri.encode(teamA ?: "")}&teamB=${Uri.encode(teamB ?: "")}&preset=${preset?.name ?: ""}"
    }

    fun scoringRoute(matchId: String): String = "scoring/$matchId"
    fun scorecardRoute(matchId: String, readOnly: Boolean = false): String = "scorecard/$matchId?readOnly=$readOnly"
    fun playerProfileRoute(playerId: String): String = "player/${Uri.encode(playerId)}"
    fun tournamentDetailRoute(tournamentId: String): String = "tournament/$tournamentId"
}

@Composable
fun PitchXNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = PitchXRoutes.MATCH_LIST) {
        addMainRoutes(navController)
        addTournamentAndPlayerRoutes(navController)
    }
}

private fun NavGraphBuilder.addMainRoutes(navController: NavHostController) {
    composable(PitchXRoutes.MATCH_LIST) {
        MatchListRoute(
            onCreateMatch = { navController.navigate(PitchXRoutes.matchSetupRoute()) },
            onOpenAuth = { navController.navigate(PitchXRoutes.AUTH) },
            onOpenTournaments = { navController.navigate(PitchXRoutes.TOURNAMENTS) },
            onOpenPlayers = { navController.navigate(PitchXRoutes.PLAYERS) },
            onOpenSpectatorScorecard = { id -> navController.navigate(PitchXRoutes.scorecardRoute(id, readOnly = true)) },
            onOpenMatch = { id, status -> navController.navigate(matchRouteForStatus(id, status)) }
        )
    }
    composable(PitchXRoutes.AUTH) { AuthRoute(onBack = { navController.popBackStack() }) }
    composable(
        route = PitchXRoutes.MATCH_SETUP,
        arguments = listOf(
            navArgument("tournamentId") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("fixtureId") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("teamA") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("teamB") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("preset") { type = NavType.StringType; nullable = true; defaultValue = null }
        )
    ) { entry ->
        val args = entry.arguments
        MatchSetupRoute(
            tournamentId = args?.getString("tournamentId"),
            fixtureId = args?.getString("fixtureId"),
            teamA = args?.getString("teamA"),
            teamB = args?.getString("teamB"),
            presetName = args?.getString("preset"),
            onBack = { navController.popBackStack() },
            onMatchCreated = { id -> navController.navigate(PitchXRoutes.scoringRoute(id)) { popUpTo(PitchXRoutes.MATCH_LIST) } }
        )
    }
    composable(PitchXRoutes.SCORING, listOf(navArgument("matchId") { type = NavType.StringType })) { entry ->
        val matchId = entry.arguments?.getString("matchId") ?: return@composable
        ScoringRoute(matchId = matchId, onOpenScorecard = { navController.navigate(PitchXRoutes.scorecardRoute(matchId)) })
    }
    composable(
        PitchXRoutes.SCORECARD,
        listOf(navArgument("matchId") { type = NavType.StringType }, navArgument("readOnly") { type = NavType.BoolType; defaultValue = false })
    ) { entry ->
        val matchId = entry.arguments?.getString("matchId") ?: return@composable
        ScorecardRoute(
            matchId = matchId,
            isReadOnly = entry.arguments?.getBoolean("readOnly") ?: false,
            onPlayerClick = { pid -> navController.navigate(PitchXRoutes.playerProfileRoute(pid)) },
            onBack = { navController.popBackStack() }
        )
    }
}

private fun NavGraphBuilder.addTournamentAndPlayerRoutes(navController: NavHostController) {
    composable(PitchXRoutes.PLAYERS) {
        PlayersRoute(onPlayerClick = { pid -> navController.navigate(PitchXRoutes.playerProfileRoute(pid)) }, onBack = { navController.popBackStack() })
    }
    composable(PitchXRoutes.PLAYER_PROFILE, listOf(navArgument("playerId") { type = NavType.StringType })) { entry ->
        val pid = entry.arguments?.getString("playerId") ?: return@composable
        PlayerProfileRoute(playerId = pid, onBack = { navController.popBackStack() })
    }
    composable(PitchXRoutes.TOURNAMENTS) {
        TournamentListRoute(
            onCreateClick = { navController.navigate(PitchXRoutes.CREATE_TOURNAMENT) },
            onTournamentClick = { id -> navController.navigate(PitchXRoutes.tournamentDetailRoute(id)) },
            onBack = { navController.popBackStack() }
        )
    }
    composable(PitchXRoutes.CREATE_TOURNAMENT) {
        CreateTournamentRoute(
            onCreated = { id -> navController.navigate(PitchXRoutes.tournamentDetailRoute(id)) { popUpTo(PitchXRoutes.TOURNAMENTS) } },
            onBack = { navController.popBackStack() }
        )
    }
    composable(PitchXRoutes.TOURNAMENT_DETAIL, listOf(navArgument("tournamentId") { type = NavType.StringType })) { entry ->
        val tid = entry.arguments?.getString("tournamentId") ?: return@composable
        TournamentDetailRoute(
            tournamentId = tid,
            onStartFixture = { fix, preset ->
                navController.navigate(PitchXRoutes.matchSetupRoute(tid, fix.id, fix.teamAName, fix.teamBName, preset))
            },
            onOpenMatch = { id, status -> navController.navigate(matchRouteForStatus(id, status)) },
            onBack = { navController.popBackStack() }
        )
    }
}

private fun matchRouteForStatus(id: String, status: MatchStatus): String =
    if (status == MatchStatus.COMPLETED) PitchXRoutes.scorecardRoute(id) else PitchXRoutes.scoringRoute(id)

@Composable
private fun AuthRoute(onBack: () -> Unit) {
    val vm: AuthViewModel = koinViewModel()
    val state by vm.uiState.collectAsState()
    AuthScreen(state, vm::updateEmail, vm::updatePassword, vm::updateOtpCode, vm::toggleOtpMode, vm::toggleSignUpMode, vm::submitEmailPassword, vm::sendOtp, vm::verifyOtp, vm::continueOffline, vm::signOut, onBack)
}

@Composable
private fun MatchListRoute(
    onCreateMatch: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenTournaments: () -> Unit,
    onOpenPlayers: () -> Unit,
    onOpenSpectatorScorecard: (String) -> Unit,
    onOpenMatch: (String, MatchStatus) -> Unit
) {
    val vm: MatchListViewModel = koinViewModel()
    val uiState by vm.uiState.collectAsState()
    val syncStatus by vm.syncStatus.collectAsState()
    val authState by vm.authState.collectAsState()
    val syncMessage by vm.syncMessage.collectAsState()
    val showWatchDialog by vm.showWatchDialog.collectAsState()
    LaunchedEffect(vm) { vm.spectatorMatchId.collect { onOpenSpectatorScorecard(it) } }
    MatchListScreen(
        uiState, onCreateMatch, onOpenMatch, vm::requestDeleteMatch, vm::confirmDeleteMatch, vm::dismissDeleteDialog, vm::observeMatches,
        syncStatus, authState, syncMessage, showWatchDialog, onOpenAuth, vm::syncNow, vm::openWatchDialog, vm::dismissWatchDialog, vm::watchPublicMatch,
        onOpenTournaments, onOpenPlayers
    )
}

@Composable
private fun MatchSetupRoute(
    tournamentId: String?,
    fixtureId: String?,
    teamA: String?,
    teamB: String?,
    presetName: String?,
    onBack: () -> Unit,
    onMatchCreated: (String) -> Unit
) {
    val vm: MatchSetupViewModel = koinViewModel()
    val uiState by vm.uiState.collectAsState()
    LaunchedEffect(fixtureId) {
        if (tournamentId != null && fixtureId != null && teamA != null && teamB != null) {
            val preset = presetName?.let { runCatching { MatchPreset.valueOf(it) }.getOrNull() } ?: MatchPreset.BOX
            vm.prefillFromTournament(tournamentId, fixtureId, teamA, teamB, preset)
        }
    }
    LaunchedEffect(vm) { vm.createdMatchId.collect { onMatchCreated(it) } }
    MatchSetupScreen(uiState = uiState, onIntent = vm::onIntent, onBack = onBack)
}

@Composable
private fun ScoringRoute(matchId: String, onOpenScorecard: () -> Unit) {
    val vm: ScoringViewModel = koinViewModel()
    val uiState by vm.uiState.collectAsState()
    LaunchedEffect(matchId) { vm.processIntent(ScoringIntent.LoadMatch(matchId)) }
    ScoringScreen(uiState = uiState, onIntent = vm::processIntent, onOpenScorecard = onOpenScorecard)
}

@Composable
private fun ScorecardRoute(matchId: String, isReadOnly: Boolean, onPlayerClick: (String) -> Unit, onBack: () -> Unit) {
    val vm: ScorecardViewModel = koinViewModel()
    val uiState by vm.uiState.collectAsState()
    LaunchedEffect(matchId, isReadOnly) { vm.loadScorecard(matchId, isReadOnly) }
    ScorecardScreen(uiState, vm::selectInningsTab, onBack, vm::togglePublic, onPlayerClick)
}

@Composable
private fun PlayersRoute(onPlayerClick: (String) -> Unit, onBack: () -> Unit) {
    val vm: PlayersDirectoryViewModel = koinViewModel()
    val players by vm.players.collectAsState()
    LaunchedEffect(Unit) { vm.refresh() }
    PlayersScreen(players, onPlayerClick, onBack)
}

@Composable
private fun PlayerProfileRoute(playerId: String, onBack: () -> Unit) {
    val vm: PlayerProfileViewModel = koinViewModel()
    val uiState by vm.uiState.collectAsState()
    LaunchedEffect(playerId) { vm.loadPlayer(playerId) }
    PlayerProfileScreen(uiState, vm::selectPreset, onBack)
}

@Composable
private fun TournamentListRoute(onCreateClick: () -> Unit, onTournamentClick: (String) -> Unit, onBack: () -> Unit) {
    val vm: TournamentListViewModel = koinViewModel()
    val uiState by vm.uiState.collectAsState()
    TournamentListScreen(uiState, onCreateClick, onTournamentClick, vm::requestDelete, vm::confirmDelete, vm::dismissDelete, onBack)
}

@Composable
private fun CreateTournamentRoute(onCreated: (String) -> Unit, onBack: () -> Unit) {
    val vm: CreateTournamentViewModel = koinViewModel()
    val uiState by vm.uiState.collectAsState()
    LaunchedEffect(vm) { vm.createdId.collect { onCreated(it) } }
    CreateTournamentScreen(uiState, vm::updateName, vm::selectFormat, vm::selectPreset, vm::updateTeam, vm::addTeamSlot, vm::removeTeamSlot, vm::submit, onBack)
}

@Composable
private fun TournamentDetailRoute(
    tournamentId: String,
    onStartFixture: (com.pitchx.shared.domain.model.tournament.TournamentFixture, MatchPreset) -> Unit,
    onOpenMatch: (String, MatchStatus) -> Unit,
    onBack: () -> Unit
) {
    val vm: TournamentDetailViewModel = koinViewModel()
    val uiState by vm.uiState.collectAsState()
    LaunchedEffect(tournamentId) { vm.loadTournament(tournamentId) }
    TournamentDetailScreen(uiState, vm::selectTab, onStartFixture, onOpenMatch, onBack)
}
