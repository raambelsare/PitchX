# ADR 0002: SQLDelight Version & Android KMP Plugin Compatibility

## Status
Accepted

## Context
In modern Android Gradle Plugin releases (AGP 9.0+), the legacy `com.android.library` plugin cannot be paired with `org.jetbrains.kotlin.multiplatform`. Google replaced it with `com.android.kotlin.multiplatform.library`.

We evaluated SQLDelight versions for compatibility with this setup under Kotlin 2.4.21.

## Documentation & Release Notes Citations
1. **SQLDelight GitHub Releases:**
   - [SQLDelight Release 2.4.1](https://github.com/sqldelight/sqldelight/releases/tag/2.4.1) (Checked: 2026-11-07)
   - [SQLDelight Release 2.1.0](https://github.com/sqldelight/sqldelight/releases/tag/2.1.0) (Checked: 2026-11-05)
2. **Official Documentation:**
   - [SQLDelight Multiplatform SQLite Setup](https://sqldelight.github.io/sqldelight/2.4.1/multiplatform_sqlite/) (Checked: 2026-11-07)

## Compatibility Analysis & Evidence
1. **Status Under Kotlin 2.4.21:**
   - Upgrading Kotlin to `2.4.21` resolved compiler daemon classpath constraints.
   - SQLDelight `2.4.1` builds, executes `:shared:data:generateCommonMainPitchXDatabaseInterface`, generates typesafe queries for `PitchXDatabase`, and passes all host unit tests and Android debug APK packaging.
2. **sun.misc.Unsafe Warning Status:**
   - With the Gradle daemon JVM pinned to **JDK 17** via `gradle/gradle-daemon-jvm.properties` and Foojay toolchains, the terminal deprecation warning:
     `WARNING: sun.misc.Unsafe::objectFieldOffset has been called by com.intellij.util.containers.Unsafe`
     **disappears completely**. The warning only surfaces under JDK 25 due to JEP 471 restrictions introduced in Java 24+. Under JDK 17, SQLDelight runs cleanly without any Unsafe warning.

## Decision
Upgrade SQLDelight to `2.4.1` across all modules.
