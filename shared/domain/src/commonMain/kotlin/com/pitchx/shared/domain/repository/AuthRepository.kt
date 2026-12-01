package com.pitchx.shared.domain.repository

import com.pitchx.shared.core.result.PitchXResult
import kotlinx.coroutines.flow.Flow

enum class AuthProvider {
    EMAIL_PASSWORD,
    EMAIL_OTP,
    PHONE_OTP,
    GOOGLE,
    APPLE
}

data class AuthUser(
    val id: String,
    val email: String? = null,
    val displayName: String? = null,
    val phoneNumber: String? = null,
    val provider: AuthProvider = AuthProvider.EMAIL_PASSWORD
)

sealed interface AuthState {
    data object SignedOut : AuthState
    data class SignedIn(val user: AuthUser) : AuthState
    data object OfflineGuest : AuthState
}

interface AuthRepository {
    fun observeAuthState(): Flow<AuthState>
    suspend fun getCurrentUser(): AuthUser?

    suspend fun continueAsOfflineGuest(): PitchXResult<Unit>
    suspend fun signInWithEmail(email: String, password: String): PitchXResult<AuthUser>
    suspend fun signUpWithEmail(email: String, password: String): PitchXResult<AuthUser>
    suspend fun sendEmailOtp(email: String): PitchXResult<Unit>
    suspend fun verifyEmailOtp(email: String, otp: String): PitchXResult<AuthUser>
    suspend fun signInWithGoogle(idToken: String, nonce: String? = null): PitchXResult<AuthUser>
    suspend fun signInWithApple(idToken: String, nonce: String? = null): PitchXResult<AuthUser>
    suspend fun signOut(): PitchXResult<Unit>
}
