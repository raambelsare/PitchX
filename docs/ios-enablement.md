# iOS Enablement Guide for PitchX Shared Framework

When native iOS (SwiftUI) is integrated in subsequent sprints, follow this checklist:

## 1. Multiplatform Targets Setup
In `:shared:core`, `:shared:domain`, and `:shared:data` `build.gradle.kts`:
- Add iOS targets:
  ```kotlin
  listOf(
      iosArm64(),
      iosSimulatorArm64(),
      iosX64()
  ).forEach { target ->
      target.binaries.framework {
          baseName = "PitchXShared"
          isStatic = true // Or dynamic framework linkage
          export(project(":shared:domain"))
          export(project(":shared:core"))
      }
  }
  ```

## 2. Platform Drivers & Engines
- **SQLDelight Native Driver**:
  - Add `app.cash.sqldelight:native-driver` to `iosMain` dependencies in `:shared:data`.
  - Implement `IosDatabaseDriverFactory : DatabaseDriverFactory` returning `NativeSqliteDriver(PitchXDatabase.Schema, "pitchx.db")`.
- **Ktor Darwin Engine**:
  - Add `io.ktor:ktor-client-darwin` to `iosMain` dependencies in `:shared:data`.
  - Implement `DarwinEngineProvider : HttpClientEngineProvider` returning `Darwin.create()`.

## 3. Swift Flow & Suspend Interop
- Use SKIE (`co.touchlab.skie`) or KMP-NativeCoroutines plugin to expose Kotlin Coroutines `Flow` and `suspend` functions seamlessly as Swift `AsyncSequence` and `async/await`.
- Initialize Koin from SwiftUI `App` init:
  ```swift
  init() {
      StartKoinKt.startKoin(...)
  }
  ```

