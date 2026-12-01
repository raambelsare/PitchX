package com.pitchx.shared.data.auth

import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.core.result.PitchXError
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.data.remote.HttpClientEngineProvider
import com.pitchx.shared.data.remote.PitchXHttpClientFactory
import com.pitchx.shared.domain.repository.AuthState
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class SupabaseAuthRepositoryImplTest {

    private val configured = SupabaseConfig(
        url = "https://example.supabase.co",
        anonKey = "anon-key-123"
    )

    private fun buildClient(engine: MockEngine) = PitchXHttpClientFactory.createClient(
        object : HttpClientEngineProvider {
            override fun getEngine(): HttpClientEngine = engine
        }
    )

    @Test
    fun unconfiguredConfigReturnsErrorAndStaysSignedOut() = runTest {
        val engine = MockEngine { error("Network should not be called when unconfigured") }
        val repo = SupabaseAuthRepositoryImpl(SupabaseConfig(), buildClient(engine), InMemorySessionStorage())

        val result = repo.signInWithEmail("a@b.com", "secret")
        assertIs<PitchXResult.Failure>(result)
        assertEquals(AuthState.SignedOut, repo.observeAuthState().first())
    }

    @Test
    fun signInWithEmailSuccessPersistsSessionAndUpdatesAuthState() = runTest {
        val storage = InMemorySessionStorage()
        val engine = MockEngine { request ->
            assertEquals("anon-key-123", request.headers["apikey"])
            respond(
                content = """
                    {
                      "access_token": "tok_abc",
                      "refresh_token": "ref_xyz",
                      "user": {
                        "id": "user-1",
                        "email": "scorer@pitchx.app",
                        "user_metadata": { "display_name": "Scorer One" }
                      }
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val repo = SupabaseAuthRepositoryImpl(configured, buildClient(engine), storage)

        val result = repo.signInWithEmail("scorer@pitchx.app", "password123")
        assertIs<PitchXResult.Success<*>>(result)
        val state = repo.observeAuthState().first()
        assertIs<AuthState.SignedIn>(state)
        assertEquals("user-1", state.user.id)
        assertEquals("Scorer One", state.user.displayName)
        assertEquals("tok_abc", storage.loadSession()?.accessToken)
    }

    @Test
    fun signInWithEmail401ReturnsErrorAndDoesNotPersist() = runTest {
        val storage = InMemorySessionStorage()
        val engine = MockEngine {
            respond(
                content = """{"error_description":"Invalid login credentials"}""",
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val repo = SupabaseAuthRepositoryImpl(configured, buildClient(engine), storage)

        val result = repo.signInWithEmail("bad@pitchx.app", "wrong")
        assertIs<PitchXResult.Failure>(result)
        val err = assertIs<PitchXError.Auth>(result.error)
        assertEquals("Invalid login credentials", err.message)
        assertNull(storage.loadSession())
    }

    @Test
    fun sendAndVerifyEmailOtpUpdatesAuthState() = runTest {
        val storage = InMemorySessionStorage()
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/auth/v1/otp" -> respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                "/auth/v1/verify" -> respond(
                    content = """{"access_token":"otp_tok","refresh_token":"otp_ref","user":{"id":"u2","email":"otp@pitchx.app"}}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
                else -> respond("{}", HttpStatusCode.NotFound)
            }
        }
        val repo = SupabaseAuthRepositoryImpl(configured, buildClient(engine), storage)

        assertIs<PitchXResult.Success<Unit>>(repo.sendEmailOtp("otp@pitchx.app"))
        val verify = repo.verifyEmailOtp("otp@pitchx.app", "123456")
        assertIs<PitchXResult.Success<*>>(verify)
        assertEquals("u2", repo.getCurrentUser()?.id)
    }

    @Test
    fun continueAsOfflineGuestAndSignOutTransitions() = runTest {
        val storage = InMemorySessionStorage()
        val engine = MockEngine { respond("{}", HttpStatusCode.OK) }
        val repo = SupabaseAuthRepositoryImpl(configured, buildClient(engine), storage)

        repo.continueAsOfflineGuest()
        assertEquals(AuthState.OfflineGuest, repo.observeAuthState().first())
        assertNull(repo.getCurrentUser())

        repo.signOut()
        assertEquals(AuthState.SignedOut, repo.observeAuthState().first())
        assertNull(storage.loadSession())
    }

    @Test
    fun restoreSessionLoadsPersistedUser() = runTest {
        val storage = InMemorySessionStorage()
        storage.saveSession(
            StoredSession(
                accessToken = "saved_tok",
                refreshToken = "saved_ref",
                userId = "u-saved",
                email = "saved@pitchx.app"
            )
        )
        val engine = MockEngine { error("No network needed") }
        val repo = SupabaseAuthRepositoryImpl(configured, buildClient(engine), storage)

        repo.restoreSession()
        val state = repo.observeAuthState().first()
        assertIs<AuthState.SignedIn>(state)
        assertEquals("u-saved", state.user.id)
    }

    @Test
    fun signInWithGoogleAndAppleExchangesIdToken() = runTest {
        val storage = InMemorySessionStorage()
        val engine = MockEngine { req ->
            assertEquals("/auth/v1/token", req.url.encodedPath)
            assertEquals("id_token", req.url.parameters["grant_type"])
            respond(
                content = """{"access_token":"oauth_tok","refresh_token":"oauth_ref","user":{"id":"u-oauth","email":"oauth@pitchx.app"}}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val repo = SupabaseAuthRepositoryImpl(configured, buildClient(engine), storage)

        val googleRes = repo.signInWithGoogle("google-id-token", "nonce-1")
        assertIs<PitchXResult.Success<*>>(googleRes)
        assertEquals("u-oauth", repo.getCurrentUser()?.id)

        val appleRes = repo.signInWithApple("apple-id-token", "nonce-2")
        assertIs<PitchXResult.Success<*>>(appleRes)
        assertEquals("oauth_tok", storage.loadSession()?.accessToken)
    }

    @Test
    fun signInWithApple401ReturnsAuthFailure() = runTest {
        val engine = MockEngine {
            respond(
                content = """{"error_description":"Invalid Apple id_token"}""",
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val repo = SupabaseAuthRepositoryImpl(configured, buildClient(engine), InMemorySessionStorage())
        val res = repo.signInWithApple("bad-token")
        assertIs<PitchXResult.Failure>(res)
        assertEquals("Invalid Apple id_token", assertIs<PitchXError.Auth>(res.error).message)
    }
}
