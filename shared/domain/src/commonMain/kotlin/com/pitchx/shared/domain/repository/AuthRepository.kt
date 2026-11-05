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
    val phoneNumber: String? = null,
    val provider: AuthProvider
)

interface AuthRepository {
    fun observeAuthState(): Flow<AuthUser?>
    suspend fun getCurrentUser(): AuthUser?

    suspend fun signInWithEmailPassword(email: String, password: String): PitchXResult<AuthUser>
    suspend fun signUpWithEmailPassword(email: String, password: String): PitchXResult<AuthUser>
    suspend fun sendEmailOtp(email: String): PitchXResult<Unit>
    suspend fun verifyEmailOtp(email: String, otp: String): PitchXResult<AuthUser>
    suspend fun sendPhoneOtp(phone: String): PitchXResult<Unit>
    suspend fun verifyPhoneOtp(phone: String, otp: String): PitchXResult<AuthUser>
    suspend fun signInWithGoogle(idToken: String): PitchXResult<AuthUser>
    suspend fun signInWithApple(idToken: String, nonce: String): PitchXResult<AuthUser>
    suspend fun signOut(): PitchXResult<Unit>
}

