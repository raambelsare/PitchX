package com.pitchx.android.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchx.android.R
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
        containerColor = PitchXColors.PitchXOledBlack,
        topBar = {
            TopAppBar(
                title = { Text("Cloud Sync & Account", color = PitchXColors.PitchXTextPrimary, fontWeight = FontWeight.Bold) },
                navigationIcon = { TextButton(onClick = onBack) { Text("←", color = PitchXColors.PitchXTextPrimary, fontSize = 20.sp) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PitchXColors.PitchXOledBlack)
            )
        }
    ) { padding ->
        AuthBody(
            uiState, onEmailChange, onPasswordChange, onOtpChange, onToggleOtpMode,
            onToggleSignUp, onSubmitPassword, onSendOtp, onVerifyOtp, onContinueOffline,
            onSignOut, onBack, Modifier.fillMaxSize().padding(padding)
        )
    }
}

@Composable
private fun AuthBody(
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
    onBack: () -> Unit,
    modifier: Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AuthLogoBadge()
            if (!uiState.isConfigured) OfflineConfigBanner()
            when (val auth = uiState.authState) {
                is AuthState.SignedIn -> SignedInCard(auth.user.email ?: auth.user.id, onSignOut)
                else -> AuthFormCard(uiState, onEmailChange, onPasswordChange, onOtpChange, onToggleOtpMode, onToggleSignUp, onSubmitPassword, onSendOtp, onVerifyOtp)
            }
            uiState.errorMessage?.let { Text(it, color = PitchXColors.PitchXAccentRed, fontSize = 13.sp) }
            uiState.infoMessage?.let { Text(it, color = PitchXColors.PitchXVoltGreen, fontSize = 13.sp) }
            OutlinedButton(
                onClick = { onContinueOffline(); onBack() },
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Continue Offline", color = PitchXColors.PitchXTextPrimary) }
        }
    }
}

@Composable
private fun AuthLogoBadge() {
    Image(
        painter = painterResource(R.drawable.pitchx_logo),
        contentDescription = "PitchX",
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, PitchXColors.PitchXHairlineBorder, RoundedCornerShape(18.dp))
    )
}

@Composable
private fun OfflineConfigBanner() {
    Card(
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            "Cloud sync is not configured in this build. PitchX works 100% offline.",
            color = PitchXColors.PitchXTextSecondary,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun SignedInCard(label: String, onSignOut: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Signed In", color = PitchXColors.PitchXNeonGreen, fontWeight = FontWeight.Bold)
            Text(label, color = PitchXColors.PitchXTextPrimary, fontSize = 16.sp)
            Button(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXAccentRed),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Sign Out", color = Color.White, fontWeight = FontWeight.Bold) }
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
    Card(
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardSurface),
        border = BorderStroke(1.dp, PitchXColors.PitchXHairlineBorder),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = uiState.email, onValueChange = onEmailChange, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (uiState.isOtpMode) {
                OtpFormFields(uiState, onOtpChange, onSendOtp, onVerifyOtp)
            } else {
                PasswordFormFields(uiState, onPasswordChange, onSubmitPassword, onToggleSignUp)
            }
            TextButton(onClick = onToggleOtpMode) {
                Text(if (uiState.isOtpMode) "Use Email & Password instead" else "Sign in with Email OTP", color = PitchXColors.PitchXVoltGreen)
            }
        }
    }
}

@Composable
private fun OtpFormFields(
    uiState: AuthUiState,
    onOtpChange: (String) -> Unit,
    onSendOtp: () -> Unit,
    onVerifyOtp: () -> Unit
) {
    val enabled = !uiState.isLoading && uiState.isConfigured
    if (uiState.otpSent) {
        OutlinedTextField(value = uiState.otpCode, onValueChange = onOtpChange, label = { Text("6-digit OTP") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = onVerifyOtp, enabled = enabled, shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen)
        ) { Text("Verify OTP", color = Color.Black, fontWeight = FontWeight.Bold) }
    } else {
        Button(
            onClick = onSendOtp, enabled = enabled, shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen)
        ) { Text("Send Email OTP", color = Color.Black, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun PasswordFormFields(
    uiState: AuthUiState,
    onPasswordChange: (String) -> Unit,
    onSubmitPassword: () -> Unit,
    onToggleSignUp: () -> Unit
) {
    OutlinedTextField(
        value = uiState.password, onValueChange = onPasswordChange, label = { Text("Password") },
        visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth()
    )
    Button(
        onClick = onSubmitPassword, enabled = !uiState.isLoading && uiState.isConfigured,
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen)
    ) { Text(if (uiState.isSignUpMode) "Create Account" else "Sign In", color = Color.Black, fontWeight = FontWeight.Bold) }
    TextButton(onClick = onToggleSignUp) {
        Text(if (uiState.isSignUpMode) "Already have an account? Sign In" else "Need an account? Sign Up", color = PitchXColors.PitchXTextSecondary)
    }
}
