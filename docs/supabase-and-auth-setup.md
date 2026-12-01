# PitchX — Supabase Database, Storage & Auth Setup Guide

PitchX works **100% offline** by default. Follow this guide when you are ready to enable Supabase cloud sync, multi-device restore, Email OTP, Google Sign-In, Apple Sign-In, Following Feed, Public Player Profiles, Career Stats, Certificates, and Spectator Mode.

---

## 1. Supabase Project & Schema Migrations

1. Create a new project (for example, `ap-south-1`) in the [Supabase Dashboard](https://supabase.com/dashboard).
2. Open **SQL Editor** and run all three migrations in **exact chronological order**:
   1. `supabase/migrations/20261105000000_initial_schema.sql` — creates `public.matches` with owner RLS policies.
   2. `supabase/migrations/20261201000000_sync_and_spectator.sql` — adds `is_public`, `public.players`, append-only `public.match_events`, and spectator `SELECT` policies.
   3. `supabase/migrations/20261202000000_social_feed_profiles_and_import.sql` — creates `public.user_profiles`, `public.user_follows`, `public.match_participants`, `public.career_stat_records`, `public.player_certificates`, `public.user_settings`, adds `linked_user_id` on `public.players`, indexes, and owner/public RLS policies.
3. Open **Project Settings → API** and note:
   - **Project URL** (`https://<project-ref>.supabase.co`)
   - **`anon` / `public` key**

> [!CAUTION]
> **NEVER** commit or embed the `service_role` secret key in Android (`local.properties`, `BuildConfig`), iOS (`Config.xcconfig`), or any source file. Client apps must only use the `anon` public key protected by Supabase Row Level Security (RLS).

---

## 2. Local App Configuration (Git-Ignored)

### Android (`local.properties`)
Copy `local.properties.template` to `local.properties` (already listed in `.gitignore`) and configure:
```properties
sdk.dir=/Users/<username>/Library/Android/sdk
SUPABASE_URL=https://<project-ref>.supabase.co
SUPABASE_ANON_KEY=<your-anon-public-key>
```
`androidApp/build.gradle.kts` reads these values at build time into `BuildConfig.SUPABASE_URL` and `BuildConfig.SUPABASE_ANON_KEY` (defaulting safely to `""` for offline-only builds).

### iOS (`iosApp/Config.xcconfig` or Xcode Scheme)
1. Create `iosApp/Config.xcconfig` (already listed in `.gitignore`):
   ```text
   SUPABASE_URL = https:/$()/your-project-ref.supabase.co
   SUPABASE_ANON_KEY = your-anon-public-key
   ```
2. Alternatively, add `SUPABASE_URL` and `SUPABASE_ANON_KEY` in Xcode under **Edit Scheme → Run → Arguments → Environment Variables** so `KoinIosHelper.shared.doInitKoin(supabaseUrl: ..., supabaseAnonKey: ...)` picks them up at launch.

---

## 3. 6-Digit Email OTP Automation

1. In Supabase Dashboard, go to **Authentication → Providers → Email** and enable **Email**.
2. Go to **Authentication → Email Templates → Magic Link**.
3. Replace `{{ .ConfirmationURL }}` in the template body with `{{ .Token }}` so users receive a **6-digit numeric OTP code** for PitchX's in-app OTP verification screen rather than a web magic link.
4. For higher production email throughput and reliable inbox placement, configure **Project Settings → Authentication → SMTP Settings** with an external SMTP provider such as [Resend](https://resend.com/docs/send-with-supabase-smtp) or [Brevo](https://www.brevo.com/).

---

## 4. Google Sign-In Setup

1. Open [Google Cloud Console](https://console.cloud.google.com/) → **APIs & Services → OAuth consent screen**, configure the PitchX app name, support email, and scopes (`email`, `profile`, `openid`).
2. Create **OAuth 2.0 Client IDs**:
   - **Web application**: Add `https://<project-ref>.supabase.co/auth/v1/callback` as an Authorized redirect URI. Copy the Web **Client ID** and **Client Secret**.
   - **Android**: Enter package name `com.pitchx.android` (and `com.pitchx.android.debug` for local debug builds) along with the SHA-1 certificate fingerprint from:
     ```bash
     ./gradlew :androidApp:signingReport
     ```
   - **iOS**: Enter bundle identifier `com.pitchx.ios`.
3. In Supabase Dashboard → **Authentication → Providers → Google**:
   - Enable Google, paste the **Web Client ID** and **Client Secret**, and add your Android and iOS Client IDs to **Authorized Client IDs** so native `id_token` sign-in (`POST /auth/v1/token?grant_type=id_token`) validates cleanly.

---

## 5. Apple Sign-In Setup (`com.pitchx.ios`)

1. In Xcode, open the `iosApp` target → **Signing & Capabilities → + Capability → Sign in with Apple**.
2. In the [Apple Developer Portal](https://developer.apple.com/account/):
   - Verify App ID `com.pitchx.ios` has **Sign in with Apple** enabled.
   - Create a **Services ID** (for example `com.pitchx.ios.auth`) and set its Return URL to `https://<project-ref>.supabase.co/auth/v1/callback`.
   - Create a private **Key** (`.p8` file, git-ignored) with **Sign in with Apple** enabled and record the **Key ID** and **Team ID**.
3. In Supabase Dashboard → **Authentication → Providers → Apple**:
   - Enable Apple and fill in your Bundle ID / Services ID, Team ID, Key ID, and the `.p8` private key contents.
4. PitchX's iOS auth screen (`SignInWithAppleButton` via `AuthenticationServices`) sends the Apple `identityToken` through `IosAppBridge.signInWithApple(...)` to `POST /auth/v1/token?grant_type=id_token`.

---

## 6. Storage Buckets (`avatars` & `certificates`)

Create two Storage buckets for profile photos and shareable milestone certificate exports:

1. In Supabase Dashboard → **Storage → New bucket** (or via **SQL Editor** below), create:
   - `avatars` (Public bucket = **ON**)
   - `certificates` (Public bucket = **ON**)
2. Run the following RLS policies in **SQL Editor** so any user can view public images while only the authenticated owner can upload, update, or delete files inside their own `<auth.uid()>/...` folder:

```sql
INSERT INTO storage.buckets (id, name, public)
VALUES ('avatars', 'avatars', TRUE), ('certificates', 'certificates', TRUE)
ON CONFLICT (id) DO NOTHING;

CREATE POLICY "Public read for avatars and certificates"
    ON storage.objects FOR SELECT
    USING (bucket_id IN ('avatars', 'certificates'));

CREATE POLICY "Owner write for avatars and certificates"
    ON storage.objects FOR INSERT
    TO authenticated
    WITH CHECK (
        bucket_id IN ('avatars', 'certificates')
        AND (storage.foldername(name))[1] = auth.uid()::text
    );

CREATE POLICY "Owner update and delete for avatars and certificates"
    ON storage.objects FOR UPDATE
    TO authenticated
    USING (
        bucket_id IN ('avatars', 'certificates')
        AND (storage.foldername(name))[1] = auth.uid()::text
    );

CREATE POLICY "Owner delete for avatars and certificates"
    ON storage.objects FOR DELETE
    TO authenticated
    USING (
        bucket_id IN ('avatars', 'certificates')
        AND (storage.foldername(name))[1] = auth.uid()::text
    );
```

---

## 7. End-to-End Verification Checklist

Verify every PitchX feature after configuring your Supabase project and signing in on Android and iOS:

1. **Offline-First & Match Sync:**
   - Create and score a match offline, confirm it appears on **Home** and **Matches**, sign in under **Account**, tap the **Sync** chip, and confirm `match_record` + `match_event_record` sync to `public.matches` / `public.match_events`.
2. **Spectator Mode:**
   - Enable **Make Public** on `ScorecardScreen`, tap **Copy ID**, open **Watch Live** on another device/session, paste the Match ID, and verify read-only live scorecard updates.
3. **Following Feed (`user_follows` & `match_participants`):**
   - Open **Home → Following → Find Players**, search a public `@username`, tap **Follow** (writes `public.user_follows`), score and sync a match involving a linked player (`linked_user_id`), and confirm the match card appears in the follower's **Following** feed.
4. **Public Profile Preview & Privacy Toggles (`user_profiles`):**
   - Open **Account → Edit Profile**, save display name/handle/batting & bowling styles, toggle **Public Profile** and **Show Imported & Self-Reported Stats** in **Settings**, switch to **Public Preview** (or tap a followed player's handle), and confirm **Verified** vs **Self-Reported / Imported** stat tabs and milestone badges render properly.
5. **Manual Career Stats Upload (`career_stat_records`):**
   - Open **Account → Upload Career Stats**, select `Leather`, `Tennis`, or `Box`, enter runs/wickets/milestones, tap **Save Career Stats**, and confirm records upsert with `source = 'MANUAL'`.
6. **CricHeroes Link-to-Browser Auto-Fill Importer (`CRICHEROES_IMPORT` & `player_certificates`):**
   - Open **Import from CricHeroes**, paste a `cricheroes.com` or `cricheroes.in` profile link (or tap **Paste Link**), tap **Open & Extract Stats**, wait for the profile stats to render inside the in-app browser, tap **Copy Stats & Return**, verify all extracted fields auto-populate Step 3 cleanly, edit if needed, and tap **Save Imported Stats**. Confirm imported records persist with `source = 'CRICHEROES_IMPORT'` and detected milestone badges appear in `player_certificates`.
7. **Theme Mode & Settings Sync (`user_settings`):**
   - Switch between **OLED Dark**, **Light**, and **System** in **Settings → Appearance**, confirm immediate app-wide recomposition without flicker, restart the app, and confirm the setting restores locally and syncs to `public.user_settings`.
