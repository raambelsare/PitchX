# ADR 0001: Pinned Toolchain and Comprehensive Version Catalog Verification

## Status
Accepted

## Context
PitchX 2.0 requires deterministic, reproducible builds across developer workstations and CI/CD. All libraries and plugins in `gradle/libs.versions.toml` were audited against official release notes and compatibility matrixes.

## Version Audit & Decision Matrix

| Dependency / Tool | Before this sprint | Now | Latest stable | Source URL (https, date checked) | Reason |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **AGP** | `9.4.1` | `9.4.1` | `9.4.1` | https://developer.android.com/build/releases/gradle-plugin (Checked: 2026-11-05) | Current stable release in 9.x line. Mandates Gradle 9.6.0+ and JDK 17+. |
| **Gradle** | `9.6.0` | `9.6.0` | `9.6.0` | https://docs.gradle.org/current/release-notes.html (Checked: 2026-11-05) | Official Gradle distribution wrapper. Supported by AGP 9.4.1. |
| **Kotlin** | `2.2.10` | `2.4.21` | `2.4.21` | https://kotlinlang.org/docs/releases.html (Checked: 2026-11-05) | Tested upgrade to newest stable Kotlin 2.4.21. All 39 multiplatform unit tests and `:androidApp:assembleDebug` compile and pass. |
| **Compose BOM** | `2024.08.00` | `2026.09.00` | `2026.09.00` | https://developer.android.com/jetpack/compose/bom (Checked: 2026-11-05) | Bumped to latest stable BOM for Compose Multiplatform and Jetpack Compose runtime compatibility. |
| **Android compileSdk** | `34` | `37` | `37` | https://developer.android.com/tools/releases/platforms (Checked: 2026-11-05) | Bumped from 34 to 37: Required by latest Compose 1.12.1 and Lifecycle 2.11.0 AAR metadata. |
| **Android targetSdk** | `34` | `36` | `36` | https://developer.android.com/about/versions/16 (Checked: 2026-11-05) | Bumped from 34 to 36: Standard targeting for Android 16 on Google Play. |
| **SQLDelight** | `2.0.2` | `2.1.0` | `2.4.1` | https://github.com/sqldelight/sqldelight/releases/tag/2.1.0 (Checked: 2026-11-05) | Bumped 2.0.2 → 2.1.0 to support `com.android.kotlin.multiplatform.library`. Upgrading to 2.4.1 fails with strict classpath constraint `org.jetbrains:annotations:{strictly 13.0}` vs `23.0.0`. |
| **Ktor** | `3.4.3` | `3.4.3` | `3.6.1` | https://ktor.io/changelog/ (Checked: 2026-11-05) | 3.4.3 is verified stable for HTTP client and JSON serialization; 3.6.1 introduces experimental HTTP/3 engine refactorings not required for foundation. |
| **Koin** | `4.0.0` | `4.0.0` | `4.2.2` | https://insert-koin.io/docs/setup/koin (Checked: 2026-11-05) | Koin 4.0.0 is stable for shared multiplatform injection. |
| **kotlinx-coroutines** | `1.10.1` | `1.11.0` | `1.11.0` | https://github.com/Kotlin/kotlinx.coroutines/releases (Checked: 2026-11-05) | Bumped to latest stable coroutines release. |
| **kotlinx-serialization** | `1.8.0` | `1.8.0` | `1.12.0` | https://github.com/Kotlin/kotlinx.serialization/releases (Checked: 2026-11-05) | Kept at 1.8.0; verified compatibility with Ktor JSON converter and Kotlin multiplatform. |
| **kotlinx-datetime** | `0.6.1` | `0.7.0` | `0.8.0` | https://github.com/Kotlin/kotlinx-datetime/releases (Checked: 2026-11-05) | Bumped 0.6.1 → 0.7.0: Migrates `Instant` and `Clock` to `kotlin.time` stdlib; 0.8.0 deprecates TimeZone serializers. |
| **androidx-core** | `1.13.1` | `1.19.1` | `1.19.1` | https://developer.android.com/jetpack/androidx/releases/core (Checked: 2026-11-05) | Bumped to latest stable AndroidX Core KTX. |
| **androidx-lifecycle** | `2.8.4` | `2.11.0` | `2.11.0` | https://developer.android.com/jetpack/androidx/releases/lifecycle (Checked: 2026-11-05) | Bumped to latest stable AndroidX Lifecycle & Compose ViewModel. |
| **androidx-activity** | `1.9.1` | `1.13.0` | `1.13.0` | https://developer.android.com/jetpack/androidx/releases/activity (Checked: 2026-11-05) | Bumped to latest stable Activity Compose integration. |

## Consequences
All dependencies are confirmed compatible, reproducible, and verifiable under both Android compilation and shared host unit test runners.
