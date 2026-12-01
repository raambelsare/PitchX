package com.pitchx.shared.data.auth

import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.core.result.PitchXError
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.domain.repository.AuthProvider
import com.pitchx.shared.domain.repository.AuthRepository
import com.pitchx.shared.domain.repository.AuthState
import com.pitchx.shared.domain.repository.AuthUser
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

class SupabaseAuthRepositoryImpl(
    private val config: SupabaseConfig,
    private val httpClient: HttpClient,
    private val sessionStorage: SessionStorage,
    private val json: Json = Json { ignoreUnknownKeys = true }
) : AuthRepository {

    private val authState = MutableStateFlow<AuthState>(AuthState.SignedOut)

    override fun observeAuthState(): Flow<AuthState> = authState.asStateFlow()

    suspend fun restoreSession() {
        val stored = sessionStorage.loadSession()
        authState.value = when {
            stored == null -> AuthState.SignedOut
            stored.isOfflineGuest -> AuthState.OfflineGuest
            stored.accessToken.isNotBlank() && stored.userId.isNotBlank() ->
                AuthState.SignedIn(stored.toAuthUser())
            else -> AuthState.SignedOut
        }
    }

    override suspend fun getCurrentUser(): AuthUser? {
        if (authState.value is AuthState.SignedOut) restoreSession()
        return (authState.value as? AuthState.SignedIn)?.user
    }

    override suspend fun continueAsOfflineGuest(): PitchXResult<Unit> {
        sessionStorage.saveSession(StoredSession(isOfflineGuest = true))
        authState.value = AuthState.OfflineGuest
        return PitchXResult.Success(Unit)
    }

    override suspend fun signInWithEmail(email: String, password: String): PitchXResult<AuthUser> =
        executeAuthCall(
            path = "/auth/v1/token?grant_type=password",
            body = EmailPasswordRequest(email.trim(), password),
            provider = AuthProvider.EMAIL_PASSWORD
        )

    override suspend fun signUpWithEmail(email: String, password: String): PitchXResult<AuthUser> =
        executeAuthCall(
            path = "/auth/v1/signup",
            body = EmailPasswordRequest(email.trim(), password),
            provider = AuthProvider.EMAIL_PASSWORD
        )

    override suspend fun sendEmailOtp(email: String): PitchXResult<Unit> {
        if (!config.isConfigured) {
            return authFailure("Supabase is not configured. Continue in offline mode.")
        }
        return runCatching {
            val response = postAuth("/auth/v1/otp", EmailOtpSendRequest(email.trim()))
            if (response.status.isSuccess()) {
                PitchXResult.Success(Unit)
            } else {
                authFailure(parseError(response, "Failed to send OTP"))
            }
        }.getOrElse { PitchXResult.Failure(PitchXError.Network(it.message ?: "Network error sending OTP", cause = it)) }
    }

    override suspend fun verifyEmailOtp(email: String, otp: String): PitchXResult<AuthUser> =
        executeAuthCall(
            path = "/auth/v1/verify",
            body = EmailOtpVerifyRequest(email.trim(), otp.trim()),
            provider = AuthProvider.EMAIL_OTP
        )

    override suspend fun signInWithGoogle(idToken: String, nonce: String?): PitchXResult<AuthUser> =
        executeAuthCall(
            path = "/auth/v1/token?grant_type=id_token",
            body = IdTokenAuthRequest(provider = "google", idToken = idToken, nonce = nonce),
            provider = AuthProvider.GOOGLE
        )

    override suspend fun signInWithApple(idToken: String, nonce: String?): PitchXResult<AuthUser> =
        executeAuthCall(
            path = "/auth/v1/token?grant_type=id_token",
            body = IdTokenAuthRequest(provider = "apple", idToken = idToken, nonce = nonce),
            provider = AuthProvider.APPLE
        )

    override suspend fun signOut(): PitchXResult<Unit> {
        val stored = sessionStorage.loadSession()
        if (config.isConfigured && stored != null && stored.accessToken.isNotBlank()) {
            runCatching {
                httpClient.post("${config.url.trimEnd('/')}/auth/v1/logout") {
                    header("apikey", config.anonKey)
                    header("Authorization", "Bearer ${stored.accessToken}")
                }
            }
        }
        sessionStorage.clearSession()
        authState.value = AuthState.SignedOut
        return PitchXResult.Success(Unit)
    }

    private suspend inline fun <reified T> executeAuthCall(
        path: String,
        body: T,
        provider: AuthProvider
    ): PitchXResult<AuthUser> {
        if (!config.isConfigured) {
            return authFailure("Supabase is not configured. Continue in offline mode.")
        }
        return runCatching {
            val response = postAuth(path, body)
            if (!response.status.isSuccess()) {
                return@runCatching authFailure(parseError(response, "Authentication failed"))
            }
            val payload = response.body<SupabaseAuthResponse>()
            val userDto = payload.user
                ?: return@runCatching authFailure("Missing user in auth response")
            val token = payload.accessToken.orEmpty()
            val displayName = userDto.userMetadata?.get("display_name")?.jsonPrimitive?.contentOrNull
            val stored = StoredSession(
                accessToken = token,
                refreshToken = payload.refreshToken.orEmpty(),
                userId = userDto.id,
                email = userDto.email,
                displayName = displayName,
                provider = provider.name,
                isOfflineGuest = false
            )
            sessionStorage.saveSession(stored)
            val user = stored.toAuthUser()
            authState.value = AuthState.SignedIn(user)
            PitchXResult.Success(user)
        }.getOrElse { PitchXResult.Failure(PitchXError.Network(it.message ?: "Authentication error", cause = it)) }
    }

    private fun authFailure(message: String): PitchXResult.Failure =
        PitchXResult.Failure(PitchXError.Auth(message))

    private suspend inline fun <reified T> postAuth(path: String, body: T): HttpResponse =
        httpClient.post("${config.url.trimEnd('/')}$path") {
            header("apikey", config.anonKey)
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    private suspend fun parseError(response: HttpResponse, fallback: String): String {
        val raw = runCatching { response.bodyAsText() }.getOrDefault("")
        val parsed = runCatching { json.decodeFromString<SupabaseErrorDto>(raw) }.getOrNull()
        return parsed?.bestMessage(fallback) ?: "$fallback (${response.status.value})"
    }

    private fun StoredSession.toAuthUser(): AuthUser = AuthUser(
        id = userId,
        email = email,
        displayName = displayName,
        provider = runCatching { AuthProvider.valueOf(provider) }.getOrDefault(AuthProvider.EMAIL_PASSWORD)
    )
}
