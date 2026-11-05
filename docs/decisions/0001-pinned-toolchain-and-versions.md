# ADR 0001: Pinned Toolchain and Comprehensive Version Catalog Verification

## Status
Accepted

## Context
PitchX 2.0 requires deterministic, reproducible builds across developer workstations and CI/CD. All libraries and plugins in `gradle/libs.versions.toml` were audited against official release notes and compatibility matrixes.

## Version Audit & Decision Matrix

| Dependency / Tool | Current in Repo | Latest Stable | Source URL | Decision & Rational |
| :--- | :--- | :--- | :--- | :--- |
| **AGP** | `9.4.1` | `9.4.1` | https://developer.android.com/build/releases/gradle-plugin | **Keep 9.4.1**: Latest stable release in 9.x line. Mandates Gradle 9.6.0+ and JDK 17+. |
| **Gradle** | `9.6.0` | `9.6.0` | https://docs.gradle.org/current/release-notes.html | **Keep 9.6.0**: Official Gradle distribution wrapper. |
| **Kotlin** | `2.2.10` | `2.4.21` (line) | https://kotlinlang.org/docs/releases.html | **Keep 2.2.10**: Pinned to matching AGP 9.4.1 and Compose compiler baseline. Upgrading to 2.4.x requires compiler plugin migration. |
| **Compose BOM** | `2026.09.00` | `2026.09.00` | https://developer.android.com/jetpack/compose/bom | **Bumped to 2026.09.00**: Latest stable Compose BOM. |
| **Android compileSdk** | `37` | `37` | https://developer.android.com/tools/releases/platforms | **Bumped to 37**: Required by latest Compose 1.12.1 and Lifecycle 2.11.0 AAR metadata. |
| **Android targetSdk** | `36` | `36` | https://developer.android.com/about/versions/16 | **Bumped to 36**: Google Play production targeting standard for Android 16. |
| **SQLDelight** | `2.1.0` | `2.4.1` | https://github.com/sqldelight/sqldelight/releases | **Bumped to 2.1.0**: Officially documents and stabilizes `com.android.kotlin.multiplatform.library` integration. |
| **Ktor** | `3.4.3` | `3.6.1` | https://ktor.io/changelog/ | **Keep 3.4.3**: Highly stable, battle-tested release without experimental HTTP/3 Netty overhead. |
| **Koin** | `4.0.0` | `4.2.2` | https://insert-koin.io/docs/setup/koin | **Keep 4.0.0**: Koin 4.2.x mandates Kotlin 2.3.20+. Pinned 4.0.0 for 100% Kotlin 2.2.10 binary safety. |
| **kotlinx-coroutines** | `1.11.0` | `1.11.0` | https://github.com/Kotlin/kotlinx.coroutines/releases | **Bumped to 1.11.0**: Latest stable multiplatform coroutines. |
| **kotlinx-serialization** | `1.8.0` | `1.12.0` | https://github.com/Kotlin/kotlinx.serialization/releases | **Keep 1.8.0**: Aligned with Kotlin 2.2.10 stdlib serializers. |
| **kotlinx-datetime** | `0.7.0` | `0.8.0` | https://github.com/Kotlin/kotlinx-datetime/releases | **Bumped to 0.7.0**: Multiplatform datetime aligning `Instant` with `kotlin.time`. |
| **androidx-core** | `1.19.1` | `1.19.1` | https://developer.android.com/jetpack/androidx/releases/core | **Bumped to 1.19.1**: Latest AndroidX Core KTX. |
| **androidx-lifecycle** | `2.11.0` | `2.11.0` | https://developer.android.com/jetpack/androidx/releases/lifecycle | **Bumped to 2.11.0**: Latest AndroidX Lifecycle & Compose ViewModel. |
| **androidx-activity** | `1.13.0` | `1.13.0` | https://developer.android.com/jetpack/androidx/releases/activity | **Bumped to 1.13.0**: Latest Activity Compose integration. |

## Consequences
All dependencies are confirmed compatible, reproducible, and verifiable under both Android compilation and shared host unit test runners.
