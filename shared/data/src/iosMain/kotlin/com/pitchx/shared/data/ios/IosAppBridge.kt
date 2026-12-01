package com.pitchx.shared.data.ios

import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.core.result.PitchXError
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.domain.engine.*
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.model.settings.ThemeMode
import com.pitchx.shared.domain.model.settings.UserPreferences
import com.pitchx.shared.domain.model.social.*
import com.pitchx.shared.domain.model.tournament.*
import com.pitchx.shared.domain.repository.*
import com.pitchx.shared.domain.util.IdGenerator
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

data class IosScorecardBundle(
    val scorecard: MatchScorecardUiModel,
    val analytics: MatchAnalyticsUiModel
)

data class IosScoringBundle(
    val matchState: MatchState?,
    val activeInnings: InningsState?,
    val errorMessage: String? = null
)

data class IosAuthStatus(
    val isConfigured: Boolean,
    val isSignedIn: Boolean,
    val isOfflineGuest: Boolean,
    val userLabel: String?,
    val errorMessage: String? = null
)

data class IosTournamentDetailBundle(
    val tournament: Tournament,
    val fixtures: List<TournamentFixture>,
    val matchStatuses: Map<String, MatchStatus>,
    val pointsTable: List<PointsTableRow>,
    val leaderboards: TournamentLeaderboards
)

data class IosFeedBundle(
    val items: List<FeedMatchItem>,
    val followingIds: Set<String>
)

data class IosAccountBundle(
    val profile: UserProfile,
    val verifiedStats: PlayerCareerStats,
    val statRecords: List<CareerStatRecord>,
    val certificates: List<PlayerCertificate>,
    val preferences: UserPreferences,
    val authStatus: IosAuthStatus
)

class IosAppBridge : KoinComponent {
    private val matchScoringRepository: MatchScoringRepository by inject()
    private val eventStore: EventStore by inject()
    private val playerRepository: PlayerRepository by inject()
    private val authRepository: AuthRepository by inject()
    private val tournamentRepository: TournamentRepository by inject()
    private val settingsRepository: SettingsRepository by inject()
    private val socialFeedRepository: SocialFeedRepository by inject()
    private val accountProfileRepository: AccountProfileRepository by inject()
    private val supabaseConfig: SupabaseConfig by inject()
    private val idGenerator: IdGenerator by inject()

    suspend fun getPreferences(): UserPreferences = settingsRepository.getPreferences()

    suspend fun updateThemeMode(mode: ThemeMode): UserPreferences {
        settingsRepository.updateThemeMode(mode)
        return settingsRepository.getPreferences()
    }

    suspend fun updatePreferences(preferences: UserPreferences): UserPreferences {
        settingsRepository.updatePreferences(preferences)
        return settingsRepository.getPreferences()
    }

    suspend fun loadSocialFeed(): IosFeedBundle {
        socialFeedRepository.refreshFeed()
        return IosFeedBundle(
            items = socialFeedRepository.observeFeed().first(),
            followingIds = socialFeedRepository.observeFollowingIds().first()
        )
    }

    suspend fun searchUsers(query: String): List<UserProfile> =
        (socialFeedRepository.searchUsers(query) as? PitchXResult.Success)?.data.orEmpty()

    suspend fun toggleFollow(targetUserId: String): Boolean =
        (socialFeedRepository.toggleFollow(targetUserId) as? PitchXResult.Success)?.data ?: false

    suspend fun loadPublicProfile(userId: String): PublicPlayerProfileBundle? =
        (socialFeedRepository.loadPublicProfile(userId) as? PitchXResult.Success)?.data

    suspend fun loadAccountBundle(preset: MatchPreset? = null): IosAccountBundle {
        accountProfileRepository.loadInitialData()
        val profile = accountProfileRepository.observeMyProfile().first()
        val records = accountProfileRepository.observeCareerStatRecords().first()
        val certs = accountProfileRepository.observeCertificates().first()
        val prefs = settingsRepository.getPreferences()
        val authStatus = getAuthStatus()
        val completed = (tournamentRepository.getCompletedMatchStates() as? ScoringResult.Success)?.value.orEmpty()
        val verified = CareerStatsAggregator.aggregate(profile.userId, profile.displayName, completed, preset)
        return IosAccountBundle(profile, verified, records, certs, prefs, authStatus)
    }

    suspend fun saveProfile(profile: UserProfile): UserProfile? =
        (accountProfileRepository.saveProfile(profile) as? PitchXResult.Success)?.data

    suspend fun upsertCareerStatRecord(record: CareerStatRecord): Boolean =
        accountProfileRepository.upsertCareerStatRecord(record) is PitchXResult.Success

    fun isValidCricHeroesUrl(url: String): Boolean =
        CricHeroesImportParser.isValidCricHeroesUrl(url)

    fun parseCricHeroesRawText(userId: String, rawText: String, nowEpochMs: Long): CricHeroesImportPreview? =
        CricHeroesImportParser.parse(rawText, null, userId, nowEpochMs).getOrNull()

    suspend fun previewCricHeroesImport(rawInput: String?, manualFallback: CareerStatRecord?): CricHeroesImportPreview? =
        (accountProfileRepository.importCricHeroesData(rawInput, manualFallback) as? PitchXResult.Success)?.data

    suspend fun confirmCricHeroesImport(preview: CricHeroesImportPreview): Boolean =
        accountProfileRepository.confirmCricHeroesImport(preview) is PitchXResult.Success

    suspend fun exportUserDataJson(): String =
        (accountProfileRepository.exportUserDataJson() as? PitchXResult.Success)?.data ?: "{}"

    suspend fun loadDashboard(): DashboardUiModel {
        val matches = matchScoringRepository.observeMatchSummaries().first()
        val tournaments = tournamentRepository.observeTournaments().first()
        val players = (playerRepository.getAllPlayers() as? ScoringResult.Success)?.value.orEmpty()
        return DashboardProjector.project(matches, tournaments, players.size)
    }

    suspend fun loadMatchSummaries(): List<MatchSummary> =
        matchScoringRepository.observeMatchSummaries().first()

    suspend fun deleteMatch(matchId: String): Boolean =
        matchScoringRepository.deleteMatch(matchId) is ScoringResult.Success

    suspend fun loadTournaments(): List<Tournament> =
        tournamentRepository.observeTournaments().first()

    suspend fun createTournament(
        name: String,
        format: TournamentFormat,
        preset: MatchPreset,
        teams: List<String>
    ): Tournament? {
        val res = tournamentRepository.createTournament(name, format, preset, teams)
        return (res as? ScoringResult.Success)?.value
    }

    suspend fun deleteTournament(tournamentId: String): Boolean =
        tournamentRepository.deleteTournament(tournamentId) is ScoringResult.Success

    suspend fun loadTournamentDetail(tournamentId: String): IosTournamentDetailBundle? {
        val tournament = (tournamentRepository.getTournament(tournamentId) as? ScoringResult.Success)?.value ?: return null
        val fixtures = tournamentRepository.observeFixtures(tournamentId).first()
        val matches = (tournamentRepository.getTournamentMatches(tournamentId) as? ScoringResult.Success)?.value.orEmpty()
        return IosTournamentDetailBundle(
            tournament = tournament,
            fixtures = fixtures,
            matchStatuses = matches.associate { it.matchId to it.status },
            pointsTable = PointsTableCalculator.calculate(tournament.teams, matches),
            leaderboards = TournamentLeaderboardCalculator.calculate(matches)
        )
    }

    suspend fun linkFixtureToMatch(fixtureId: String, tournamentId: String, matchId: String): Boolean =
        tournamentRepository.linkFixtureToMatch(fixtureId, tournamentId, matchId) is ScoringResult.Success

    suspend fun createMatch(
        preset: MatchPreset,
        teamAName: String,
        teamBName: String,
        teamAPlayers: List<String>,
        teamBPlayers: List<String>,
        tossWinnerIsTeamA: Boolean,
        electedToBat: Boolean
    ): String? {
        val playersARes = playerRepository.resolveOrCreatePlayers(teamAPlayers)
        val playersBRes = playerRepository.resolveOrCreatePlayers(teamBPlayers)
        if (playersARes !is ScoringResult.Success || playersBRes !is ScoringResult.Success) return null
        val matchId = idGenerator.generate()
        val rules = preset.defaultRules.copy(
            playersPerSide = maxOf(playersARes.value.size, playersBRes.value.size).coerceAtLeast(2),
            allOutWickets = (minOf(playersARes.value.size, playersBRes.value.size) - 1).coerceAtLeast(1),
            preset = preset
        )
        val teamA = TeamRoster.fromPlayers("team_a", teamAName.trim(), playersARes.value)
        val teamB = TeamRoster.fromPlayers("team_b", teamBName.trim(), playersBRes.value)
        val tossWinner = if (tossWinnerIsTeamA) teamA.teamId else teamB.teamId
        val match = MatchState(matchId, rules, teamA, teamB, TossResult(tossWinner, electedToBat))
        val saved = matchScoringRepository.saveMatchState(match)
        return if (saved is ScoringResult.Success) matchId else null
    }

    suspend fun loadScoringState(matchId: String): IosScoringBundle {
        val res = matchScoringRepository.getMatchState(matchId)
        if (res !is ScoringResult.Success) return IosScoringBundle(null, null, "Match not found")
        val match = res.value
        val replayed = replayInnings(match)
        val fullMatch = match.copy(inningsList = replayed)
        return IosScoringBundle(fullMatch, replayed.lastOrNull())
    }

    suspend fun startInnings(
        matchId: String,
        inningsNumber: Int,
        strikerId: String,
        nonStrikerId: String,
        bowlerId: String
    ): IosScoringBundle {
        val base = (matchScoringRepository.getMatchState(matchId) as? ScoringResult.Success)?.value
            ?: return IosScoringBundle(null, null, "Match not found")
        val batTeam = resolveBattingTeam(base, inningsNumber)
        val bowlTeam = if (batTeam.teamId == base.teamA.teamId) base.teamB else base.teamA
        val startDraft = MatchEventDraft.InningsStarted(inningsNumber, batTeam.teamId, bowlTeam.teamId, strikerId, nonStrikerId)
        val app = eventStore.appendEvent(matchId, inningsNumber, startDraft)
        if (app is ScoringResult.Failure) return IosScoringBundle(null, null, app.error.toString())
        eventStore.appendEvent(matchId, inningsNumber, MatchEventDraft.BowlerSelected(bowlerId))
        return syncAndReturn(matchId)
    }

    suspend fun recordDelivery(
        matchId: String,
        inningsNumber: Int,
        outcome: DeliveryOutcome,
        dismissal: DismissalDetails? = null
    ): IosScoringBundle {
        val draft = MatchEventDraft.Delivery(outcome = outcome, runsRan = 0, dismissal = dismissal)
        val app = eventStore.appendEvent(matchId, inningsNumber, draft)
        if (app is ScoringResult.Failure) return IosScoringBundle(null, null, app.error.toString())
        return syncAndReturn(matchId)
    }

    suspend fun selectBowler(matchId: String, inningsNumber: Int, bowlerId: String): IosScoringBundle {
        val app = eventStore.appendEvent(matchId, inningsNumber, MatchEventDraft.BowlerSelected(bowlerId))
        if (app is ScoringResult.Failure) return IosScoringBundle(null, null, app.error.toString())
        return syncAndReturn(matchId)
    }

    suspend fun selectNewBatter(matchId: String, inningsNumber: Int, batterId: String): IosScoringBundle {
        val app = eventStore.appendEvent(matchId, inningsNumber, MatchEventDraft.NewBatter(batterId))
        if (app is ScoringResult.Failure) return IosScoringBundle(null, null, app.error.toString())
        return syncAndReturn(matchId)
    }

    suspend fun undoLastEvent(matchId: String, inningsNumber: Int): IosScoringBundle {
        val activeRes = eventStore.getActiveEvents(matchId, inningsNumber)
        if (activeRes !is ScoringResult.Success || activeRes.value.size <= 1) {
            return loadScoringState(matchId)
        }
        val lastEvent = activeRes.value.last()
        eventStore.voidEvents(matchId, inningsNumber, listOf(lastEvent.id))
        return syncAndReturn(matchId)
    }

    suspend fun loadScorecard(matchId: String): IosScorecardBundle? {
        val res = matchScoringRepository.getMatchState(matchId) as? ScoringResult.Success ?: return null
        val match = res.value
        val eventsMap = mutableMapOf<Int, List<MatchEvent>>()
        val replayed = mutableListOf<InningsState>()
        for (innNum in 1..4) {
            val evRes = eventStore.getActiveEvents(matchId, innNum)
            if (evRes !is ScoringResult.Success || evRes.value.isEmpty()) break
            eventsMap[innNum] = evRes.value
            val batTeam = resolveBattingTeam(match, innNum)
            val prev = if (innNum == 2) replayed.firstOrNull { it.inningsNumber == 1 } else null
            val derived = ScoringEngine.deriveInningsState(evRes.value, match.rules, batTeam, prev)
            if (derived is ScoringResult.Success) replayed.add(derived.value)
        }
        val fullMatch = match.copy(inningsList = replayed)
        return IosScorecardBundle(
            scorecard = ScorecardProjector.projectScorecard(fullMatch),
            analytics = MatchAnalyticsProjector.projectAnalytics(fullMatch, eventsMap)
        )
    }

    suspend fun getAuthStatus(): IosAuthStatus {
        authRepository.getCurrentUser()
        return authRepository.observeAuthState().first().toIosStatus()
    }

    suspend fun signInWithEmail(email: String, password: String): IosAuthStatus =
        handleAuthResult(authRepository.signInWithEmail(email, password))

    suspend fun sendEmailOtp(email: String): IosAuthStatus {
        val res = authRepository.sendEmailOtp(email)
        val status = authRepository.observeAuthState().first().toIosStatus()
        return if (res is PitchXResult.Failure) status.copy(errorMessage = res.error.msg()) else status
    }

    suspend fun verifyEmailOtp(email: String, otp: String): IosAuthStatus =
        handleAuthResult(authRepository.verifyEmailOtp(email, otp))

    suspend fun signInWithApple(idToken: String, nonce: String? = null): IosAuthStatus =
        handleAuthResult(authRepository.signInWithApple(idToken, nonce))

    suspend fun continueAsOfflineGuest(): IosAuthStatus {
        authRepository.continueAsOfflineGuest()
        return authRepository.observeAuthState().first().toIosStatus()
    }

    suspend fun signOut(): IosAuthStatus {
        authRepository.signOut()
        return authRepository.observeAuthState().first().toIosStatus()
    }

    private suspend fun syncAndReturn(matchId: String): IosScoringBundle {
        val base = (matchScoringRepository.getMatchState(matchId) as? ScoringResult.Success)?.value
            ?: return IosScoringBundle(null, null, "Match not found")
        val replayed = replayInnings(base)
        val result = computeMatchResult(base, replayed)
        val updated = base.copy(inningsList = replayed, matchResult = result)
        matchScoringRepository.saveMatchState(updated)
        return IosScoringBundle(updated, replayed.lastOrNull())
    }

    private suspend fun replayInnings(match: MatchState): List<InningsState> {
        val result = mutableListOf<InningsState>()
        for (innNum in 1..4) {
            val evRes = eventStore.getActiveEvents(match.matchId, innNum)
            if (evRes !is ScoringResult.Success || evRes.value.isEmpty()) break
            val batTeam = resolveBattingTeam(match, innNum)
            val prev = if (innNum == 2) result.firstOrNull { it.inningsNumber == 1 } else null
            val derived = ScoringEngine.deriveInningsState(evRes.value, match.rules, batTeam, prev)
            if (derived is ScoringResult.Success) result.add(derived.value)
        }
        return result
    }

    private fun computeMatchResult(match: MatchState, innings: List<InningsState>): MatchResult? {
        val inn1 = innings.firstOrNull { it.inningsNumber == 1 } ?: return null
        val inn2 = innings.firstOrNull { it.inningsNumber == 2 } ?: return null
        if (!inn2.isInningsComplete) return null
        return when {
            inn2.currentRuns > inn1.currentRuns -> {
                val wkRem = (match.rules.allOutWickets - inn2.wicketsFallen).coerceAtLeast(1)
                val ballsRem = (match.rules.maxOvers * match.rules.ballsPerOver - inn2.totalLegalDeliveries).coerceAtLeast(0)
                MatchResult.WinByWickets(inn2.battingTeamId, wkRem, ballsRem)
            }
            inn1.currentRuns > inn2.currentRuns -> MatchResult.WinByRuns(inn1.battingTeamId, inn1.currentRuns - inn2.currentRuns)
            else -> MatchResult.Tie
        }
    }

    private fun resolveBattingTeam(match: MatchState, inningsNumber: Int): TeamRoster {
        val inn1Bat = if (match.tossResult.electedToBat) match.teamA else match.teamB
        val inn2Bat = if (match.tossResult.electedToBat) match.teamB else match.teamA
        return if (inningsNumber == 1 || inningsNumber == 4) inn1Bat else inn2Bat
    }

    private suspend fun handleAuthResult(res: PitchXResult<AuthUser>): IosAuthStatus {
        val status = authRepository.observeAuthState().first().toIosStatus()
        return if (res is PitchXResult.Failure) status.copy(errorMessage = res.error.msg()) else status
    }

    private fun AuthState.toIosStatus(): IosAuthStatus = when (this) {
        is AuthState.SignedIn -> IosAuthStatus(supabaseConfig.isConfigured, true, false, user.email ?: user.id)
        AuthState.OfflineGuest -> IosAuthStatus(supabaseConfig.isConfigured, false, true, "Offline Guest")
        AuthState.SignedOut -> IosAuthStatus(supabaseConfig.isConfigured, false, false, null)
    }

    private fun PitchXError.msg(): String = when (this) {
        is PitchXError.Auth -> message
        is PitchXError.Network -> message
        is PitchXError.Database -> message
        is PitchXError.Domain -> message
        is PitchXError.Unknown -> message
    }
}
