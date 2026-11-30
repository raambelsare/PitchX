package com.pitchx.android.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchx.shared.core.config.SupabaseConfig
import com.pitchx.shared.core.result.PitchXError
import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.domain.repository.AuthRepository
import com.pitchx.shared.domain.repository.AuthState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val authState: AuthState = AuthState.SignedOut,
    val isConfigured: Boolean = false,
    val email: String = "",
    val password: String = "",
    val otpCode: String = "",
    val isOtpMode: Boolean = false,
    val otpSent: Boolean = false,
    val isSignUpMode: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val supabaseConfig: SupabaseConfig,
    private val coroutineScope: CoroutineScope? = null
) : ViewModel() {

    private val scope get() = coroutineScope ?: viewModelScope
    private val _uiState = MutableStateFlow(AuthUiState(isConfigured = supabaseConfig.isConfigured))
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            authRepository.getCurrentUser()
            authRepository.observeAuthState().collect { state ->
                _uiState.update { it.copy(authState = state) }
            }
        }
    }

    fun updateEmail(value: String) = _uiState.update { it.copy(email = value, errorMessage = null) }
    fun updatePassword(value: String) = _uiState.update { it.copy(password = value, errorMessage = null) }
    fun updateOtpCode(value: String) = _uiState.update { it.copy(otpCode = value, errorMessage = null) }
    fun toggleOtpMode() = _uiState.update { it.copy(isOtpMode = !it.isOtpMode, otpSent = false, errorMessage = null) }
    fun toggleSignUpMode() = _uiState.update { it.copy(isSignUpMode = !it.isSignUpMode, errorMessage = null) }

    fun submitEmailPassword() {
        val state = _uiState.value
        if (state.email.isBlank() || state.password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Email and password are required") }
            return
        }
        runAuthTask {
            if (state.isSignUpMode) authRepository.signUpWithEmail(state.email, state.password)
            else authRepository.signInWithEmail(state.email, state.password)
        }
    }

    fun sendOtp() {
        val email = _uiState.value.email
        if (email.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter your email first") }
            return
        }
        scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val res = authRepository.sendEmailOtp(email)) {
                is PitchXResult.Success -> _uiState.update { it.copy(isLoading = false, otpSent = true, infoMessage = "OTP sent to $email") }
                is PitchXResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = res.error.displayMessage()) }
            }
        }
    }

    fun verifyOtp() {
        val state = _uiState.value
        if (state.email.isBlank() || state.otpCode.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Email and OTP code are required") }
            return
        }
        runAuthTask { authRepository.verifyEmailOtp(state.email, state.otpCode) }
    }

    fun continueOffline() {
        scope.launch {
            authRepository.continueAsOfflineGuest()
            _uiState.update { it.copy(infoMessage = "Continuing in offline mode", errorMessage = null) }
        }
    }

    fun signOut() {
        scope.launch {
            authRepository.signOut()
            _uiState.update { it.copy(password = "", otpCode = "", otpSent = false, infoMessage = "Signed out") }
        }
    }

    private fun runAuthTask(block: suspend () -> PitchXResult<*>) {
        scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val res = block()) {
                is PitchXResult.Success -> _uiState.update { it.copy(isLoading = false, infoMessage = "Signed in") }
                is PitchXResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = res.error.displayMessage()) }
            }
        }
    }

    private fun PitchXError.displayMessage(): String = when (this) {
        is PitchXError.Auth -> message
        is PitchXError.Network -> message
        is PitchXError.Database -> message
        is PitchXError.Domain -> message
        is PitchXError.Unknown -> message
    }
}
