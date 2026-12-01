# PitchX 2.0 — Supabase Database & Auth Setup Guide

PitchX works **100% offline** by default. When you are ready to enable cloud sync, multi-device restore, Email OTP, Google Sign-In, Apple Sign-In, and live public spectator mode, follow these steps.

---

## 1. Supabase Project & Schema Setup

1. Create a new project at [Supabase](https://supabase.com/dashboard).
2. Open **SQL Editor** in your Supabase Dashboard and run the migrations in order:
   1. `supabase/migrations/20261105000000_initial_schema.sql` (creates `public.matches` with owner RLS)
   2. `supabase/migrations/20261201000000_sync_and_spectator.sql` (adds `is_public`, `public.players`, append-only `public.match_events`, and spectator `SELECT` policies)
3. Go to **Project Settings → API** and copy:
   - **Project URL** (`https://<project-ref>.supabase.co`)
   - **`anon` / `public` key**

> [!CAUTION]
> **NEVER** embed the `service_role` secret key in Android (`local.properties`, `BuildConfig`), iOS (`Config.xcconfig`), or any client source file. Client apps must only use the `anon` public key protected by Row Level Security (RLS).

---

## 2. Local App Configuration

### Android (`local.properties`)
Copy `local.properties.template` to `local.properties` (git-ignored) and add:
```properties
sdk.dir=/Users/<username>/Library/Android/sdk
SUPABASE_URL=https://<project-ref>.supabase.co
SUPABASE_ANON_KEY=<your-anon-public-key>
```
`androidApp/build.gradle.kts` injects these into `BuildConfig.SUPABASE_URL` and `BuildConfig.SUPABASE_ANON_KEY` (defaulting to `""` when absent).

### iOS (`iosApp/Config.xcconfig` / Xcode Scheme)
1. Create `iosApp/Config.xcconfig` (git-ignored):
   ```text
   SUPABASE_URL = https:/$()/your-project-ref.supabase.co
   SUPABASE_ANON_KEY = your-anon-public-key
   ```
2. Or pass `SUPABASE_URL` and `SUPABASE_ANON_KEY` via Xcode **Edit Scheme → Run → Arguments → Environment Variables** and pass them into `KoinIosHelper.shared.doInitKoin(supabaseUrl: ..., supabaseAnonKey: ...)`.

---

## 3. Email OTP Automation (6-Digit Codes)

1. In Supabase Dashboard, go to **Authentication → Providers → Email** and ensure **Email** is enabled.
2. Go to **Authentication → Email Templates → Magic Link**.
3. Replace `{{ .ConfirmationURL }}` with `{{ .Token }}` in the email body so users receive a **6-digit OTP code** (matching PitchX's in-app OTP verification screen) instead of a redirect link.
4. For production delivery beyond Supabase's built-in rate limits, configure **Project Settings → Authentication → SMTP Settings** with a custom SMTP provider such as **Resend** or **Brevo**.

---

## 4. Google Sign-In (Gmail) Setup

1. Open [Google Cloud Console](https://console.cloud.google.com/) → **APIs & Services → OAuth consent screen** and configure your app name and scopes (`email`, `profile`, `openid`).
2. Create **OAuth 2.0 Client IDs**:
   - **Web application**: Add `https://<project-ref>.supabase.co/auth/v1/callback` as an Authorized redirect URI. Copy the **Client ID** and **Client Secret**.
   - **Android**: Enter package name `com.pitchx.android` (and `com.pitchx.android.debug` for debug builds) plus the SHA-1 fingerprint from:
     ```bash
     ./gradlew :androidApp:signingReport
     ```
   - **iOS**: Enter bundle ID `com.pitchx.ios`.
3. In Supabase Dashboard → **Authentication → Providers → Google**:
   - Enable Google, paste the **Web Client ID** and **Client Secret**, and add any iOS/Android Client IDs under **Authorized Client IDs** for native `id_token` exchange (`POST /auth/v1/token?grant_type=id_token`).

---

## 5. Apple Sign-In Setup (`com.pitchx.ios`)

1. In Xcode, select the `iosApp` target → **Signing & Capabilities → + Capability → Sign in with Apple**.
2. In [Apple Developer Portal](https://developer.apple.com/account/):
   - Ensure App ID `com.pitchx.ios` has **Sign in with Apple** enabled.
   - Create a **Services ID** (e.g., `com.pitchx.ios.auth`) and configure the Return URL as `https://<project-ref>.supabase.co/auth/v1/callback`.
   - Create a **Key** (`.p8` file) with **Sign in with Apple** enabled and note the **Key ID** and **Team ID**.
3. In Supabase Dashboard → **Authentication → Providers → Apple**:
   - Enable Apple and enter the Services ID / Bundle ID, Team ID, Key ID, and `.p8` private key.
4. `iosApp/AuthView.swift` uses `SignInWithAppleButton` (`AuthenticationServices`) and passes the `identityToken` directly to `IosAppBridge.signInWithApple(...)` → `POST /auth/v1/token?grant_type=id_token`.

---

## 6. Testing Sync & Spectator Mode

1. **Offline Creation:** Create and score a match while signed out or offline. Verify it appears in **Home → Live Now** / **Matches** and survives app restarts.
2. **Cloud Sync:** Sign in via **Account / Sign In**, then tap the **Sync** chip on `HomeDashboardScreen` (or **Sync Now** on `MatchListScreen`) to push `match_record` and `match_event_record` rows (`synced_at IS NULL` → stamped on success).
3. **Public Spectator Mode:**
   - Open `ScorecardScreen` for a match and tap **Make Public**, then tap **COPY ID** to copy the Match ID.
   - On another device (or after signing out), tap **Watch Live**, paste the Match ID, and confirm `ScorecardScreen` opens in **SPECTATOR MODE (READ-ONLY)** using the pulled cloud events.
