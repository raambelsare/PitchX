package com.pitchx.android.navigation

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.pitchx.android.account.*
import com.pitchx.android.auth.AuthScreen
import com.pitchx.android.auth.AuthViewModel
import com.pitchx.android.home.HomeDashboardScreen
import com.pitchx.android.home.HomeDashboardViewModel
import com.pitchx.android.matches.MatchListScreen
import com.pitchx.android.matches.MatchListViewModel
import com.pitchx.android.players.*
import com.pitchx.android.scorecard.ScorecardScreen
import com.pitchx.android.scorecard.ScorecardViewModel
import com.pitchx.android.scoring.ScoringIntent
import com.pitchx.android.scoring.ScoringScreen
import com.pitchx.android.scoring.ScoringViewModel
import com.pitchx.android.setup.MatchSetupIntent
import com.pitchx.android.setup.MatchSetupScreen
import com.pitchx.android.setup.MatchSetupViewModel
import com.pitchx.android.tournament.*
import com.pitchx.android.ui.components.BentoNavTab
import com.pitchx.android.ui.components.FloatingPillNavBar
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.android.ui.theme.PitchXIcons
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.scoring.MatchStatus
import org.koin.androidx.compose.koinViewModel

object PitchXRoutes {
    const val HOME = "home"
    const val MATCH_LIST = "match_list"
    const val MATCH_SETUP = "match_setup?tournamentId={tournamentId}&fixtureId={fixtureId}&teamA={teamA}&teamB={teamB}&preset={preset}"
    const val AUTH = "auth"
    const val ACCOUNT = "account"
    const val SETTINGS = "settings"
    const val PUBLIC_PROFILE = "public_profile/{userId}"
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
        if (tournamentId == null && fixtureId == null && preset == null) return "match_setup"
        return "match_setup?tournamentId=${Uri.encode(tournamentId ?: "")}&fixtureId=${Uri.encode(fixtureId ?: "")}" +
            "&teamA=${Uri.encode(teamA ?: "")}&teamB=${Uri.encode(teamB ?: "")}&preset=${preset?.name ?: ""}"
    }

    fun scoringRoute(matchId: String): String = "scoring/$matchId"
    fun scorecardRoute(matchId: String, readOnly: Boolean = false): String = "scorecard/$matchId?readOnly=$readOnly"
    fun playerProfileRoute(playerId: String): String = "player/${Uri.encode(playerId)}"
    fun publicProfileRoute(userId: String): String = "public_profile/${Uri.encode(userId)}"
    fun tournamentDetailRoute(tournamentId: String): String = "tournament/$tournamentId"
}

@Composable
fun PitchXNavHost(navController: NavHostController = rememberNavController()) {
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val topTabs = setOf(PitchXRoutes.HOME, PitchXRoutes.MATCH_LIST, PitchXRoutes.TOURNAMENTS, PitchXRoutes.PLAYERS)
    val tabs = listOf(
        BentoNavTab(PitchXRoutes.HOME, "Home", PitchXIcons.Home),
        BentoNavTab(PitchXRoutes.MATCH_LIST, "Matches", PitchXIcons.CricketMatch),
        BentoNavTab(PitchXRoutes.TOURNAMENTS, "Tournaments", PitchXIcons.Trophy),
        BentoNavTab(PitchXRoutes.PLAYERS, "Players", PitchXIcons.Players)
    )
    Box(modifier = Modifier.fillMaxSize().background(PitchXColors.PitchXOledBlack)) {
        NavHost(navController = navController, startDestination = PitchXRoutes.HOME) {
            addTopLevelTabRoutes(navController)
            addFocusedDetailRoutes(navController)
        }
        if (currentRoute in topTabs) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, PitchXColors.PitchXOledBlack.copy(alpha = 0.92f), PitchXColors.PitchXOledBlack)))
            )
            FloatingPillNavBar(
                tabs = tabs,
                currentRoute = currentRoute,
                onSelectRoute = { route -> navController.navigate(route) { popUpTo(PitchXRoutes.HOME) { saveState = true }; launchSingleTop = true; restoreState = true } },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
            )
        }
    }
}

private fun NavGraphBuilder.addTopLevelTabRoutes(navController: NavHostController) {
    composable(PitchXRoutes.HOME) { HomeDashboardRoute(navController) }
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
    composable(PitchXRoutes.TOURNAMENTS) {
        TournamentListRoute(
            onCreateClick = { navController.navigate(PitchXRoutes.CREATE_TOURNAMENT) },
            onTournamentClick = { id -> navController.navigate(PitchXRoutes.tournamentDetailRoute(id)) },
            onBack = { navController.popBackStack() }
        )
    }
    composable(PitchXRoutes.PLAYERS) {
        PlayersRoute(onPlayerClick = { pid -> navController.navigate(PitchXRoutes.playerProfileRoute(pid)) }, onBack = { navController.popBackStack() })
    }
}

private fun NavGraphBuilder.addFocusedDetailRoutes(navController: NavHostController) {
    composable(PitchXRoutes.AUTH) { AuthRoute(onBack = { navController.popBackStack() }) }
    composable(PitchXRoutes.ACCOUNT) { AccountHubRoute(navController) }
    composable(PitchXRoutes.SETTINGS) { SettingsRoute(navController) }
    composable(PitchXRoutes.PUBLIC_PROFILE, listOf(navArgument("userId") { type = NavType.StringType })) { entry ->
        PublicProfileRoute(entry.arguments?.getString("userId") ?: return@composable) { navController.popBackStack() }
    }
    addMatchSetupRoute(navController)
    composable(PitchXRoutes.SCORING, listOf(navArgument("matchId") { type = NavType.StringType })) { entry ->
        val matchId = entry.arguments?.getString("matchId") ?: return@composable
        ScoringRoute(matchId = matchId, onOpenScorecard = { navController.navigate(PitchXRoutes.scorecardRoute(matchId)) })
    }
    composable(
        PitchXRoutes.SCORECARD,
        listOf(navArgument("matchId") { type = NavType.StringType }, navArgument("readOnly") { type = NavType.BoolType; defaultValue = false })
    ) { entry ->
        val matchId = entry.arguments?.getString("matchId") ?: return@composable
        ScorecardRoute(matchId, entry.arguments?.getBoolean("readOnly") ?: false, { navController.navigate(PitchXRoutes.playerProfileRoute(it)) }, { navController.popBackStack() })
    }
    composable(PitchXRoutes.PLAYER_PROFILE, listOf(navArgument("playerId") { type = NavType.StringType })) { entry ->
        PlayerProfileRoute(entry.arguments?.getString("playerId") ?: return@composable) { navController.popBackStack() }
    }
    composable(PitchXRoutes.CREATE_TOURNAMENT) {
        CreateTournamentRoute({ id -> navController.navigate(PitchXRoutes.tournamentDetailRoute(id)) { popUpTo(PitchXRoutes.TOURNAMENTS) } }, { navController.popBackStack() })
    }
    composable(PitchXRoutes.TOURNAMENT_DETAIL, listOf(navArgument("tournamentId") { type = NavType.StringType })) { entry ->
        val tid = entry.arguments?.getString("tournamentId") ?: return@composable
        TournamentDetailRoute(tid, { fix, preset -> navController.navigate(PitchXRoutes.matchSetupRoute(tid, fix.id, fix.teamAName, fix.teamBName, preset)) }, { id, st -> navController.navigate(matchRouteForStatus(id, st)) }, { navController.popBackStack() })
    }
}

private fun NavGraphBuilder.addMatchSetupRoute(navController: NavHostController) {
    val args = listOf(
        navArgument("tournamentId") { type = NavType.StringType; nullable = true; defaultValue = null },
        navArgument("fixtureId") { type = NavType.StringType; nullable = true; defaultValue = null },
        navArgument("teamA") { type = NavType.StringType; nullable = true; defaultValue = null },
        navArgument("teamB") { type = NavType.StringType; nullable = true; defaultValue = null },
        navArgument("preset") { type = NavType.StringType; nullable = true; defaultValue = null }
    )
    composable(route = PitchXRoutes.MATCH_SETUP, arguments = args) { entry ->
        val a = entry.arguments
        MatchSetupRoute(
            a?.getString("tournamentId"), a?.getString("fixtureId"), a?.getString("teamA"), a?.getString("teamB"), a?.getString("preset"),
            onBack = { navController.popBackStack() },
            onMatchCreated = { id -> navController.navigate(PitchXRoutes.scoringRoute(id)) { popUpTo(PitchXRoutes.HOME) } }
        )
    }
}

private fun matchRouteForStatus(id: String, status: MatchStatus): String =
    if (status == MatchStatus.COMPLETED) PitchXRoutes.scorecardRoute(id) else PitchXRoutes.scoringRoute(id)

@Composable
private fun HomeDashboardRoute(navController: NavHostController) {
    val vm: HomeDashboardViewModel = koinViewModel()
    val uiState by vm.uiState.collectAsState()
    LaunchedEffect(Unit) { vm.refreshPlayersCount() }
    LaunchedEffect(vm) { vm.spectatorMatchId.collect { navController.navigate(PitchXRoutes.scorecardRoute(it, readOnly = true)) } }
    HomeDashboardScreen(
        uiState = uiState,
        onSelectTopTab = vm::selectTopTab,
        onStartMatch = { preset -> navController.navigate(PitchXRoutes.matchSetupRoute(preset = preset)) },
        onNewTournament = { navController.navigate(PitchXRoutes.CREATE_TOURNAMENT) },
        onOpenWatchDialog = vm::openWatchDialog,
        onDismissWatchDialog = vm::dismissWatchDialog,
        onWatchPublicMatch = vm::watchPublicMatch,
        onResumeMatch = { navController.navigate(PitchXRoutes.scoringRoute(it)) },
        onOpenScorecard = { navController.navigate(PitchXRoutes.scorecardRoute(it)) },
        onOpenTournament = { navController.navigate(PitchXRoutes.tournamentDetailRoute(it)) },
        onOpenMatchesTab = { navController.navigate(PitchXRoutes.MATCH_LIST) },
        onOpenTournamentsTab = { navController.navigate(PitchXRoutes.TOURNAMENTS) },
        onOpenPlayersTab = { navController.navigate(PitchXRoutes.PLAYERS) },
        onOpenAuth = { navController.navigate(PitchXRoutes.ACCOUNT) },
        onSyncNow = vm::syncNow,
        onOpenFindPlayers = vm::openFindPlayers,
        onDismissFindPlayers = vm::dismissFindPlayers,
        onPlayerSearchChange = vm::updatePlayerSearchQuery,
        onToggleFollow = vm::toggleFollow,
        onOpenLinkedProfile = { navController.navigate(PitchXRoutes.publicProfileRoute(it)) }
    )
}

@Composable
private fun AccountHubRoute(navController: NavHostController) {
    val vm: AccountHubViewModel = koinViewModel()
    val state by vm.uiState.collectAsState()
    AccountHubScreen(
        uiState = state,
        onSelectMode = vm::selectMode,
        onProfileChange = vm::updateProfileDraft,
        onSaveProfile = vm::saveProfile,
        onOpenUploadStats = vm::openUploadSheet,
        onOpenImportCricHeroes = vm::openImportSheet,
        onOpenSettings = { navController.navigate(PitchXRoutes.SETTINGS) },
        onOpenCloudSignIn = { navController.navigate(PitchXRoutes.AUTH) },
        onDismissUploadStats = vm::dismissUploadSheet,
        onSelectUploadFormat = vm::selectUploadFormat,
        onUploadDraftChange = vm::updateUploadDraft,
        onSaveUploadedStats = vm::saveUploadedStats,
        onDismissImportCricHeroes = vm::dismissImportSheet,
        onImportRawChange = vm::updateImportRawText,
        onImportDraftChange = vm::updateImportDraft,
        onParsePreview = vm::parseCricHeroesPreview,
        onConfirmImport = vm::confirmCricHeroesImport,
        onBack = { navController.popBackStack() }
    )
}

@Composable
private fun SettingsRoute(navController: NavHostController) {
    val vm: AccountHubViewModel = koinViewModel()
    val state by vm.uiState.collectAsState()
    SettingsScreen(
        uiState = state,
        onSelectTheme = vm::updateThemeMode,
        onOpenImportCricHeroes = vm::openImportSheet,
        onPrivacyChange = vm::togglePrivacySetting,
        onPreferencesChange = vm::updatePreferences,
        onExportJson = vm::exportUserDataJson,
        onConsumeExportedJson = vm::consumeExportedJson,
        onSignOutOrSignIn = {
            if (state.authState is com.pitchx.shared.domain.repository.AuthState.SignedIn) vm.signOut()
            else navController.navigate(PitchXRoutes.AUTH)
        },
        onDismissImport = vm::dismissImportSheet,
        onImportRawChange = vm::updateImportRawText,
        onImportDraftChange = vm::updateImportDraft,
        onParsePreview = vm::parseCricHeroesPreview,
        onConfirmImport = vm::confirmCricHeroesImport,
        onBack = { navController.popBackStack() }
    )
}

@Composable
private fun PublicProfileRoute(userId: String, onBack: () -> Unit) {
    val vm: PublicUserProfileViewModel = koinViewModel()
    val state by vm.uiState.collectAsState()
    LaunchedEffect(userId) { vm.load(userId) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    PublicUserProfileScreen(
        uiState = state,
        onToggleFollow = vm::toggleFollow,
        onShareCertificate = { cert -> CertificateCardRenderer.launchShareCertificate(ctx, cert, (state as? PublicProfileUiState.Content)?.bundle?.profile?.displayName ?: "Player") },
        onBack = onBack
    )
}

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
    LaunchedEffect(fixtureId, presetName) {
        val preset = presetName?.takeIf { it.isNotBlank() }?.let { runCatching { MatchPreset.valueOf(it) }.getOrNull() }
        if (!tournamentId.isNullOrBlank() && !fixtureId.isNullOrBlank() && !teamA.isNullOrBlank() && !teamB.isNullOrBlank()) {
            vm.prefillFromTournament(tournamentId, fixtureId, teamA, teamB, preset ?: MatchPreset.BOX)
        } else if (preset != null) {
            vm.onIntent(MatchSetupIntent.SelectPreset(preset))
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
