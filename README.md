# PitchX 2.0 — Cricket Scoring & Tournament Management

PitchX 2.0 is an offline-first cricket scoring and tournament community app built with Kotlin Multiplatform (KMP), Jetpack Compose, and SQLDelight.

## Prerequisites
- **JDK:** Any JDK 17+ is supported to launch the Gradle wrapper. The Gradle daemon JVM itself is pinned to Adoptium OpenJDK 17 via `gradle/gradle-daemon-jvm.properties` and Gradle Toolchains (`jvmToolchain(17)`). If no local JDK is found, Gradle automatically downloads and provisions JDK 17 via Foojay. If needed, point `JAVA_HOME` to any installed JDK 17+ (such as the JetBrains Runtime bundled with Android Studio):
  ```bash
  export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
  ```
- **Android SDK:** API Level 37 (`android-37`), with Android Build Tools `34.0.0` or higher.
- **Gradle:** Pinned via Gradle Wrapper (Gradle 9.6.0).

## Project Setup
1. Clone the repository:
   ```bash
   git clone <repo-url>
   cd PitchX
   ```
2. Set up local properties:
   Copy `local.properties.template` to `local.properties` and specify your Android SDK path:
   ```properties
   sdk.dir=/Users/<username>/Library/Android/sdk
   ```
   *(Note: `local.properties` is strictly ignored by Git and never committed).*

## Build & Test Commands
- **Assemble Android Debug APK:**
  ```bash
  ./gradlew :androidApp:assembleDebug
  ```
- **Assemble All Shared Modules:**
  ```bash
  ./gradlew :shared:core:assemble :shared:domain:assemble :shared:data:assemble
  ```
- **Run All Shared Unit Tests:**
  ```bash
  ./gradlew testAndroidHostTest
  ```
- **Generate SQLDelight Interfaces:**
  ```bash
  ./gradlew generateSqlDelightInterface
  ```
- **Verify SQLDelight Migrations:**
  ```bash
  ./gradlew verifySqlDelightMigration
  ```
- **Verify No Platform Imports in Shared Common Logic:**
  ```bash
  grep -rn "^import android\.\|^import java\." shared/core/src/commonMain shared/domain/src/commonMain shared/data/src/commonMain
  ```

## Known Limitations
- Supabase connection is currently behind the domain repository interface `AuthRepository` with local offline SQLDelight persistence implemented. Live cloud sync will be integrated in Sprint 1.
- iOS framework targets are documented in `docs/ios-enablement.md` and prepared for future enablement without refactoring shared business logic.

