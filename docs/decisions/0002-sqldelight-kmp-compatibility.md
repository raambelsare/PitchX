# ADR 0002: SQLDelight Version & Android KMP Plugin Compatibility

## Status
Accepted

## Context
In modern Android Gradle Plugin releases (AGP 9.0+), the legacy `com.android.library` plugin cannot be paired with `org.jetbrains.kotlin.multiplatform`. Google replaced it with `com.android.kotlin.multiplatform.library`.

We evaluated SQLDelight versions for compatibility with this setup and resolved why SQLDelight is pegged at `2.1.0` rather than `2.4.1`.

## Documentation & Release Notes Citations
1. **SQLDelight GitHub Releases:**
   - [SQLDelight Release 2.1.0](https://github.com/sqldelight/sqldelight/releases/tag/2.1.0) (Checked: 2026-11-05)
   - [SQLDelight Release 2.4.1](https://github.com/sqldelight/sqldelight/releases/tag/2.4.1) (Checked: 2026-11-05)
2. **Official Documentation:**
   - [SQLDelight Multiplatform SQLite Setup](https://sqldelight.github.io/sqldelight/2.1.0/multiplatform_sqlite/) (Checked: 2026-11-05)

## Compatibility Analysis & Evidence
1. **Why 2.1.0 is Selected:**
   - SQLDelight `2.1.0` seamlessly hooks into `com.android.kotlin.multiplatform.library` inside `:shared:data`.
   - The tasks `:shared:data:generateCommonMainPitchXDatabaseInterface` and `:shared:data:generateSqlDelightInterface` compile and generate typesafe queries for `PitchXDatabase`.
2. **Why 2.4.1 Cannot Be Used Under AGP 9.4.1:**
   - When attempting to upgrade to `app.cash.sqldelight:2.4.1`, Gradle classpath resolution fails with strict dependency conflict:
     ```
     Cannot find a version of 'org.jetbrains:annotations' that satisfies the version constraints:
     Constraint path: 'root' (classpath) --> 'org.jetbrains:annotations:{strictly 13.0}' because of the following reason: Pinned to the embedded Kotlin
     Dependency path: 'root' (classpath) --> 'com.android.application:9.4.1' --> 'org.jetbrains:annotations:23.0.0'
     ```
   - SQLDelight 2.4.x transitively requires newer Kotlin compiler daemon dependencies that conflict with AGP 9.4.1's embedded Kotlin classpath constraints.
3. **sun.misc.Unsafe Warning Status:**
   - When running builds under **JDK 17** (`eclipse_adoptium-17-aarch64-os_x.2`), the terminal deprecation warning:
     `WARNING: sun.misc.Unsafe::objectFieldOffset has been called by com.intellij.util.containers.Unsafe`
     **disappears completely**. The warning only surfaces under JDK 25 due to JEP 471 restrictions introduced in Java 24+. Under JDK 17, SQLDelight runs cleanly without any Unsafe warning.

## Decision
Keep SQLDelight pinned at `2.1.0` in `:shared:data`.
