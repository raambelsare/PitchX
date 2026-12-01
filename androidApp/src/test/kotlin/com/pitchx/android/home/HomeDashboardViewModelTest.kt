package com.pitchx.android.home

import com.pitchx.shared.core.result.PitchXError
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.domain.engine.BattingCareerStats
import com.pitchx.shared.domain.engine.BowlingCareerStats
import com.pitchx.shared.domain.engine.PlayerCareerStats
import com.pitchx.shared.domain.model.scoring.*
import com.pitchx.shared.domain.model.social.*
import com.pitchx.shared.domain.model.tournament.Tournament
import com.pitchx.shared.domain.model.tournament.TournamentFixture
import com.pitchx.shared.domain.model.tournament.TournamentFormat
import com.pitchx.shared.domain.repository.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeDashboardViewModelTest {

    private class FakeMatchRepo : MatchScoringRepository {
        val summaries = MutableStateFlow(
            listOf(
                MatchSummary("m1", "Alpha vs Beta", "Alpha", "Beta", 10, 6, 1000L, MatchStatus.IN_PROGRESS),
                MatchSummary("m2", "Gamma vs Delta", "Gamma", "Delta", 10, 6, 900L, MatchStatus.COMPLETED)
            )
        )
        override suspend fun saveMatchState(matchState: MatchState) = ScoringResult.Success(Unit)
        override suspend fun getMatchState(matchId: String) = ScoringResult.Failure(ScoringError.MatchNotFound(matchId))
        override suspend fun updateMatchResult(matchId: String, matchResult: MatchResult) = ScoringResult.Success(Unit)
        override fun observeMatchSummaries(): Flow<List<MatchSummary>> = summaries.asStateFlow()
        override suspend fun deleteMatch(matchId: String) = ScoringResult.Success(Unit)
    }

    private class FakeTournamentRepo : TournamentRepository {
        val list = MutableStateFlow(
            listOf(Tournament("t1", "Box Cup", TournamentFormat.ROUND_ROBIN, MatchPreset.BOX, listOf("A", "B"), 1000L))
        )
        override fun observeTournaments(): Flow<List<Tournament>> = list.asStateFlow()
        override suspend fun getTournament(id: String) = ScoringResult.Failure(ScoringError.MatchNotFound(id))
        override suspend fun createTournament(name: String, format: TournamentFormat, preset: MatchPreset, teams: List<String>) =
            ScoringResult.Failure(ScoringError.MatchNotFound(name))
        override suspend fun deleteTournament(id: String) = ScoringResult.Success(Unit)
        override fun observeFixtures(tournamentId: String): Flow<List<TournamentFixture>> = MutableStateFlow(emptyList())
        override suspend fun linkFixtureToMatch(fixtureId: String, tournamentId: String, matchId: String) = ScoringResult.Success(Unit)
        override suspend fun getTournamentMatches(tournamentId: String) = ScoringResult.Success(emptyList<MatchState>())
        override suspend fun getCompletedMatchStates() = ScoringResult.Success(emptyList<MatchState>())
    }

    private class FakePlayerRepo : PlayerRepository {
        override suspend fun getAllPlayers() = ScoringResult.Success(listOf(Player("p1", "A"), Player("p2", "B")))
        override suspend fun findByNameIgnoreCase(name: String) = ScoringResult.Success(null)
        override suspend fun resolveOrCreatePlayers(names: List<String>) = ScoringResult.Success(emptyList<Player>())
    }

    private class FakeAuthRepo : AuthRepository {
        override fun observeAuthState(): Flow<AuthState> = MutableStateFlow(AuthState.OfflineGuest)
        override suspend fun getCurrentUser(): AuthUser? = null
        override suspend fun continueAsOfflineGuest() = PitchXResult.Success(Unit)
        override suspend fun signInWithEmail(email: String, password: String) = PitchXResult.Failure(PitchXError.Auth("no"))
        override suspend fun signUpWithEmail(email: String, password: String) = PitchXResult.Failure(PitchXError.Auth("no"))
        override suspend fun sendEmailOtp(email: String) = PitchXResult.Success(Unit)
        override suspend fun verifyEmailOtp(email: String, otp: String) = PitchXResult.Failure(PitchXError.Auth("no"))
        override suspend fun signInWithGoogle(idToken: String, nonce: String?) = PitchXResult.Failure(PitchXError.Auth("no"))
        override suspend fun signInWithApple(idToken: String, nonce: String?) = PitchXResult.Failure(PitchXError.Auth("no"))
        override suspend fun signOut() = PitchXResult.Success(Unit)
    }

    private class FakeSyncRepo : MatchSyncRepository {
        override fun observeSyncStatus(): Flow<SyncStatus> = MutableStateFlow(SyncStatus())
        override suspend fun refreshSyncStatus() = Unit
        override suspend fun pushPendingChanges(): SyncResult = SyncResult.OfflineOrUnconfigured
        override suspend fun pullMatchEvents(matchId: String): SyncResult = SyncResult.OfflineOrUnconfigured
        override suspend fun setMatchPublic(matchId: String, isPublic: Boolean) = PitchXResult.Success(Unit)
        override suspend fun isMatchPublic(matchId: String) = false
    }

    private class FakeSocialFeedRepo : SocialFeedRepository {
        val following = MutableStateFlow(setOf<String>())
        val feed = MutableStateFlow(
            listOf(
                FeedMatchItem(
                    matchId = "m_feed",
                    title = "Strikers vs Royals",
                    format = MatchPreset.TENNIS,
                    resultSummary = "Strikers won by 12 runs",
                    teamAScore = "112/4 (10.0)",
                    teamBScore = "100/7 (10.0)",
                    playedAt = 2000L,
                    participants = listOf(LinkedParticipant("p1", "Virat K", "u_virat", "Strikers", 48, 22, 1, "2.0"))
                )
            )
        )
        override fun observeFeed(): Flow<List<FeedMatchItem>> = feed.asStateFlow()
        override fun observeFollowingIds(): Flow<Set<String>> = following.asStateFlow()
        override suspend fun refreshFeed() = PitchXResult.Success(feed.value)
        override suspend fun searchUsers(query: String) = PitchXResult.Success(listOf(UserProfile("u_virat", "virat", "Virat K")))
        override suspend fun toggleFollow(targetUserId: String): PitchXResult<Boolean> {
            val next = if (targetUserId in following.value) following.value - targetUserId else following.value + targetUserId
            following.value = next
            return PitchXResult.Success(targetUserId in next)
        }
        override suspend fun loadPublicProfile(userId: String) =
            PitchXResult.Success(PublicPlayerProfileBundle(UserProfile(userId, "virat", "Virat K"), PlayerCareerStats(userId, "Virat K", null, BattingCareerStats(), BowlingCareerStats(), 0), emptyList(), emptyList(), true))
    }

    @Test
    fun aggregatesDashboardStatsAndHandlesSync() = runTest(UnconfinedTestDispatcher()) {
        val vm = HomeDashboardViewModel(FakeMatchRepo(), FakeTournamentRepo(), FakePlayerRepo(), FakeAuthRepo(), FakeSyncRepo(), FakeSocialFeedRepo(), backgroundScope)

        val dash = vm.uiState.value.dashboard
        assertEquals(1, dash.liveMatches.size)
        assertEquals(1, dash.recentCompletedMatches.size)
        assertEquals(1, dash.activeTournaments.size)
        assertEquals(2, dash.quickStats.totalMatches)
        assertEquals(2, dash.quickStats.totalPlayers)

        vm.selectTopTab(HomeTopTab.FEED)
        assertEquals(HomeTopTab.FEED, vm.uiState.value.selectedTopTab)
        vm.openFindPlayers()
        assertEquals(1, vm.uiState.value.playerSearchResults.size)
        vm.toggleFollow("u_virat")
        assertEquals(setOf("u_virat"), vm.uiState.value.followingIds)

        vm.syncNow()
        assertEquals("Offline mode: saved locally", vm.uiState.value.syncMessage)
    }
}
