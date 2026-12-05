import SwiftUI
import AuthenticationServices
import PitchXShared

struct AuthView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var colorScheme
    private let bridge = IosAppBridge()

    @State private var status: IosAuthStatus?
    @State private var email = ""
    @State private var password = ""
    @State private var otpCode = ""
    @State private var isOtpMode = false
    @State private var otpSent = false
    @State private var isLoading = false

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.oledBlack.ignoresSafeArea()
                ScrollView {
                    VStack(spacing: 16) {
                        Image("PitchXLogo")
                            .resizable()
                            .scaledToFit()
                            .frame(width: 72, height: 72)
                            .clipShape(RoundedRectangle(cornerRadius: 18))
                            .overlay(RoundedRectangle(cornerRadius: 18).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))

                        if let status, !status.isConfigured {
                            Text("Cloud sync is not configured in this build. PitchX works 100% offline.")
                                .font(.footnote)
                                .foregroundColor(PitchXTheme.textSecondary)
                                .padding(16)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(PitchXTheme.cardSurface)
                                .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                                .cornerRadius(24)
                        }

                        if let status, status.isSignedIn {
                            signedInCard(label: status.userLabel ?? "Signed In")
                        } else {
                            authFormCard
                        }

                        if let err = status?.errorMessage {
                            Text(err)
                                .font(.caption)
                                .foregroundColor(PitchXTheme.accentRed)
                        }

                        SignInWithAppleButton(.signIn) { request in
                            request.requestedScopes = [.fullName, .email]
                        } onCompletion: { result in
                            handleAppleSignIn(result)
                        }
                        .signInWithAppleButtonStyle(colorScheme == .dark ? .white : .black)
                        .frame(height: 50)
                        .cornerRadius(16)

                        Button("Continue Offline") {
                            Task {
                                status = try? await bridge.continueAsOfflineGuest()
                                dismiss()
                            }
                        }
                        .frame(maxWidth: .infinity)
                        .frame(height: 50)
                        .background(PitchXTheme.cardSurface)
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                        .foregroundColor(PitchXTheme.textPrimary)
                        .cornerRadius(16)
                    }
                    .frame(maxWidth: 440)
                    .padding(.horizontal, 16)
                    .padding(.top, 16)
                    .padding(.bottom, 108)
                }
            }
            .navigationTitle("Account")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") { dismiss() }
                }
            }
            .task {
                status = try? await bridge.getAuthStatus()
            }
        }
    }

    private func signedInCard(label: String) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Signed In")
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.neonGreen)
            Text(label)
                .foregroundColor(PitchXTheme.textPrimary)
            Button("Sign Out") {
                Task { status = try? await bridge.signOut() }
            }
            .foregroundColor(.white)
            .frame(maxWidth: .infinity)
            .padding(10)
            .background(PitchXTheme.accentRed)
            .cornerRadius(8)
        }
        .padding(16)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private var authFormCard: some View {
        VStack(spacing: 12) {
            TextField("Email", text: $email)
                .textInputAutocapitalization(.never)
                .keyboardType(.emailAddress)
                .padding(10)
                .background(PitchXTheme.keypadBg)
                .cornerRadius(8)

            if isOtpMode {
                if otpSent {
                    TextField("6-digit OTP", text: $otpCode)
                        .keyboardType(.numberPad)
                        .padding(10)
                        .background(PitchXTheme.keypadBg)
                        .cornerRadius(8)
                    actionButton("Verify OTP") {
                        Task { status = try? await bridge.verifyEmailOtp(email: email, otp: otpCode) }
                    }
                } else {
                    actionButton("Send Email OTP") {
                        Task {
                            status = try? await bridge.sendEmailOtp(email: email)
                            if status?.errorMessage == nil { otpSent = true }
                        }
                    }
                }
            } else {
                SecureField("Password", text: $password)
                    .padding(10)
                    .background(PitchXTheme.keypadBg)
                    .cornerRadius(8)
                actionButton("Sign In") {
                    Task { status = try? await bridge.signInWithEmail(email: email, password: password) }
                }
            }

            Button(isOtpMode ? "Use Password Instead" : "Sign in with Email OTP") {
                isOtpMode.toggle()
                otpSent = false
            }
            .font(.footnote)
            .foregroundColor(PitchXTheme.neonGreen)
        }
        .padding(16)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private func actionButton(_ title: String, action: @escaping () -> Void) -> some View {
        Button(title, action: action)
            .font(.headline.bold())
            .foregroundColor(.black)
            .frame(maxWidth: .infinity)
            .frame(height: 48)
            .background(PitchXTheme.voltGreen)
            .cornerRadius(16)
            .disabled(isLoading)
    }

    private func handleAppleSignIn(_ result: Result<ASAuthorization, Error>) {
        switch result {
        case .success(let auth):
            if let cred = auth.credential as? ASAuthorizationAppleIDCredential,
               let tokenData = cred.identityToken,
               let idToken = String(data: tokenData, encoding: .utf8) {
                Task { status = try? await bridge.signInWithApple(idToken: idToken, nonce: nil) }
            }
        case .failure(let error):
            status = IosAuthStatus(
                isConfigured: status?.isConfigured ?? false,
                isSignedIn: false,
                isOfflineGuest: false,
                userLabel: nil,
                errorMessage: error.localizedDescription
            )
        }
    }
}
