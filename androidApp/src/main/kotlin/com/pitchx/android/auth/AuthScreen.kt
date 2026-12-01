package com.pitchx.android.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.shared.domain.repository.AuthState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    uiState: AuthUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onOtpChange: (String) -> Unit,
    onToggleOtpMode: () -> Unit,
    onToggleSignUp: () -> Unit,
    onSubmitPassword: () -> Unit,
    onSendOtp: () -> Unit,
    onVerifyOtp: () -> Unit,
    onContinueOffline: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = PitchXColors.PitchXDarkBg,
        topBar = {
            TopAppBar(
                title = { Text("Cloud Sync & Account", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("←", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXCardBg)
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!uiState.isConfigured) {
                    Surface(color = PitchXColors.PitchXCardBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Cloud sync is not configured in this build. PitchX works 100% offline.",
                            color = PitchXColors.PitchXTextSecondary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                when (val auth = uiState.authState) {
                    is AuthState.SignedIn -> SignedInCard(auth.user.email ?: auth.user.id, onSignOut)
                    else -> AuthFormCard(uiState, onEmailChange, onPasswordChange, onOtpChange, onToggleOtpMode, onToggleSignUp, onSubmitPassword, onSendOtp, onVerifyOtp)
                }
                uiState.errorMessage?.let { Text(it, color = PitchXColors.PitchXAccentRed, fontSize = 13.sp) }
                uiState.infoMessage?.let { Text(it, color = PitchXColors.PitchXNeonGreen, fontSize = 13.sp) }
                OutlinedButton(onClick = { onContinueOffline(); onBack() }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Continue Offline", color = PitchXColors.PitchXTextPrimary)
                }
            }
        }
    }
}

@Composable
private fun SignedInCard(label: String, onSignOut: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Signed In", color = PitchXColors.PitchXNeonGreen, fontWeight = FontWeight.Bold)
            Text(label, color = PitchXColors.PitchXTextPrimary, fontSize = 16.sp)
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXAccentRed),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Sign Out", color = Color.White) }
        }
    }
}

@Composable
private fun AuthFormCard(
    uiState: AuthUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onOtpChange: (String) -> Unit,
    onToggleOtpMode: () -> Unit,
    onToggleSignUp: () -> Unit,
    onSubmitPassword: () -> Unit,
    onSendOtp: () -> Unit,
    onVerifyOtp: () -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardBg), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = uiState.email, onValueChange = onEmailChange, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (uiState.isOtpMode) {
                if (uiState.otpSent) {
                    OutlinedTextField(value = uiState.otpCode, onValueChange = onOtpChange, label = { Text("6-digit OTP") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(onClick = onVerifyOtp, enabled = !uiState.isLoading && uiState.isConfigured, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXNeonGreen)) {
                        Text("Verify OTP", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(onClick = onSendOtp, enabled = !uiState.isLoading && uiState.isConfigured, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXNeonGreen)) {
                        Text("Send Email OTP", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                OutlinedTextField(value = uiState.password, onValueChange = onPasswordChange, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(onClick = onSubmitPassword, enabled = !uiState.isLoading && uiState.isConfigured, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXNeonGreen)) {
                    Text(if (uiState.isSignUpMode) "Create Account" else "Sign In", color = Color.Black, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onToggleSignUp) {
                    Text(if (uiState.isSignUpMode) "Already have an account? Sign In" else "Need an account? Sign Up", color = PitchXColors.PitchXTextSecondary)
                }
            }
            TextButton(onClick = onToggleOtpMode) {
                Text(if (uiState.isOtpMode) "Use Email & Password instead" else "Sign in with Email OTP", color = PitchXColors.PitchXNeonGreen)
            }
        }
    }
}
