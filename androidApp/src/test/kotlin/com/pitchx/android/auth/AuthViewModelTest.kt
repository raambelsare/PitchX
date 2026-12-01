package com.pitchx.android.auth

import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.core.result.PitchXError
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.domain.repository.AuthRepository
import com.pitchx.shared.domain.repository.AuthState
import com.pitchx.shared.domain.repository.AuthUser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private class FakeAuthRepository : AuthRepository {
        private val state = MutableStateFlow<AuthState>(AuthState.SignedOut)
        override fun observeAuthState(): Flow<AuthState> = state.asStateFlow()
        override suspend fun getCurrentUser(): AuthUser? = (state.value as? AuthState.SignedIn)?.user

        override suspend fun continueAsOfflineGuest(): PitchXResult<Unit> {
            state.value = AuthState.OfflineGuest
            return PitchXResult.Success(Unit)
        }

        override suspend fun signInWithEmail(email: String, password: String): PitchXResult<AuthUser> {
            val user = AuthUser(id = "u1", email = email)
            state.value = AuthState.SignedIn(user)
            return PitchXResult.Success(user)
        }

        override suspend fun signUpWithEmail(email: String, password: String): PitchXResult<AuthUser> =
            signInWithEmail(email, password)

        override suspend fun sendEmailOtp(email: String): PitchXResult<Unit> = PitchXResult.Success(Unit)

        override suspend fun verifyEmailOtp(email: String, otp: String): PitchXResult<AuthUser> =
            signInWithEmail(email, otp)

        override suspend fun signInWithGoogle(idToken: String, nonce: String?): PitchXResult<AuthUser> =
            PitchXResult.Failure(PitchXError.Auth("stub"))

        override suspend fun signInWithApple(idToken: String, nonce: String?): PitchXResult<AuthUser> =
            PitchXResult.Failure(PitchXError.Auth("stub"))

        override suspend fun signOut(): PitchXResult<Unit> {
            state.value = AuthState.SignedOut
            return PitchXResult.Success(Unit)
        }
    }

    @Test
    fun emailSignInAndSignOutUpdatesUiState() = runTest(UnconfinedTestDispatcher()) {
        val repo = FakeAuthRepository()
        val vm = AuthViewModel(repo, SupabaseConfig("https://x.supabase.co", "key"), backgroundScope)

        assertTrue(vm.uiState.value.isConfigured)
        vm.updateEmail("scorer@pitchx.app")
        vm.updatePassword("secret123")
        vm.submitEmailPassword()

        assertTrue(vm.uiState.value.authState is AuthState.SignedIn)
        vm.signOut()
        assertEquals(AuthState.SignedOut, vm.uiState.value.authState)
    }

    @Test
    fun continueOfflineSetsOfflineGuestWithoutConfig() = runTest(UnconfinedTestDispatcher()) {
        val repo = FakeAuthRepository()
        val vm = AuthViewModel(repo, SupabaseConfig(), backgroundScope)

        assertFalse(vm.uiState.value.isConfigured)
        vm.continueOffline()
        assertEquals(AuthState.OfflineGuest, vm.uiState.value.authState)
    }

    @Test
    fun otpFlowSendsAndVerifiesCode() = runTest(UnconfinedTestDispatcher()) {
        val repo = FakeAuthRepository()
        val vm = AuthViewModel(repo, SupabaseConfig("https://x.supabase.co", "key"), backgroundScope)

        vm.toggleOtpMode()
        vm.updateEmail("otp@pitchx.app")
        vm.sendOtp()
        assertTrue(vm.uiState.value.otpSent)

        vm.updateOtpCode("654321")
        vm.verifyOtp()
        assertTrue(vm.uiState.value.authState is AuthState.SignedIn)
    }
}
