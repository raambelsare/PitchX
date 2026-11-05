# PitchX 2.0 Architecture Documentation

## 1. Overview
PitchX 2.0 is an offline-first cricket scoring, tournament management, and community platform engineered with Kotlin Multiplatform (KMP).

## 2. Layered Architecture & Modular Boundaries

The project enforces strict inward dependency constraints across 4 dedicated Gradle modules:

```
[ androidApp ] (Presentation: Jetpack Compose + Application)
      │
      ▼
[ :shared:data ] (Data: SQLDelight Local Store, Ktor Remote HTTP, Repository Impls)
   │        │
   │        ▼
   │   [ :shared:domain ] (Domain: Pure Kotlin Cricket Logic, Entities, Repo Interfaces)
   ▼        │
[ :shared:core ] (Core: Dispatcher Abstractions, Result/Error Types)
```

### Dependency Inward Rule
- `:shared:domain` has **zero** dependencies on `:shared:data`, Ktor, SQLDelight, or Android platform APIs. Scoring logic is 100% pure Kotlin.
- `:shared:core` holds shared primitives (Dispatchers, Results) without framework dependencies.
- `:shared:data` implements domain repository contracts (`MatchRepository`, future `AuthRepository`) utilizing SQLDelight for local caching and Ktor for Supabase REST endpoints.
- `:androidApp` depends on `:shared:core`, `:shared:domain`, and `:shared:data`, starting Koin DI and presenting UI via Jetpack Compose.

## 3. Offline-First Approach
1. **Local as Source of Truth**: All matches, innings, and deliveries are written to SQLDelight immediately.
2. **Background Sync**: Network operations update local records upon verification with `synced` flags.
3. **Reactive Flow**: UI observes SQLite tables directly via Kotlin Coroutine Flows (`asFlow().mapToList()`).

## 4. Platform Separation & Future iOS Readiness
- Shared code resides in `commonMain`.
- Android specifics (SQLite driver, OkHttp engine, Android context) reside strictly in `androidMain`.
- No `android.*` or `java.*` imports in `commonMain`.

