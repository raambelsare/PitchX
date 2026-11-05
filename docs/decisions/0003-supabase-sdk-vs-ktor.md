# ADR 0003: Supabase Integration Strategy — Official Kotlin SDK vs Direct Ktor REST/Auth

## Status
Accepted

## Context
PitchX requires Supabase for Authentication (email/password, email OTP, phone OTP, Google, Apple), PostgreSQL data sync, and Storage. We evaluated whether to integrate the third-party community/maintained `supabase-kt` SDK or build directly on our configured Ktor HTTP client.

## Options Evaluated

### Option 1: `supabase-kt` (io.github.jan-tennert.supabase)
- **Status & Maintenance:** Active community project supporting multiplatform (Android, iOS Darwin, Desktop, Wasm).
- **License:** MIT.
- **Pros:** Comprehensive client library offering idiomatic Kotlin DSLs for Postgrest, GoTrue (Auth), Realtime, and Storage.
- **Cons:**
  - Pulls in its own transitively pegged Ktor, Kotlinx Serialization, and Coroutines versions, creating frequent dependency collision risks with modern AGP / Kotlin releases (e.g. Kotlin 2.2+ vs Ktor 3.x).
  - Heavy artifact footprint for simple REST queries.

### Option 2: Pure Domain Repository Interface + Ktor HTTP Client (Selected)
- **Status & Maintenance:** First-party JetBrains Ktor Client (`io.ktor:ktor-client-*`), directly maintained and pinned in our catalog.
- **License:** Apache 2.0.
- **Pros:**
  - Zero third-party SDK lock-in; perfectly adheres to Clean Architecture by placing `AuthRepository` and `MatchRepository` in pure Kotlin `:shared:domain`.
  - Supabase REST and Auth (GoTrue) endpoints are standard JSON HTTP specifications (`/auth/v1/token`, `/rest/v1/*`) that work over pure Ktor.
  - Future iOS target simply uses Ktor's Darwin engine with zero SDK translation layer.
- **Cons:**
  - Requires writing light data transfer objects (DTOs) for Supabase auth and postgrest endpoints in `:shared:data`.

## Decision
Keep `AuthRepository` strictly as an interface in `:shared:domain`. For remote Supabase networking, implement direct repository adapters in `:shared:data` using our centralized Ktor Client and Kotlinx Serialization. This eliminates dependency conflicts and maintains full iOS-readiness without third-party SDK impedance.

