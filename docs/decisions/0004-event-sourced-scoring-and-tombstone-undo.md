# ADR 0004: Event-Sourced Scoring and Append-Only Tombstone Undo

- **Status:** Accepted
- **Date:** 2026-11-30
- **Sprint:** Sprint 1

## Context

Offline cricket scoring requires deterministic state reconstruction across app restarts, strict validation of cricket laws (over boundaries, free hits, run-out end placement, bowler limits), and reliable multi-step undo—including undoing across innings boundaries and undoing a match-winning delivery. Mutating rows in place (`UPDATE ... SET is_voided = 1` or overwriting scorecard snapshots) risks partial state corruption and breaks auditability.

## Decision

1. **Append-Only Event Store (`match_event_record`):**
   Every scoring action (`InningsStarted`, `BowlerSelected`, `Delivery`, `NewBatter`, `BatterRetired`) is persisted as an immutable row with a monotonically increasing `(match_id, innings_number, sequence_number)` inside a SQLite transaction.

2. **Tombstone Undo (`EventVoided`):**
   Undo never mutates or deletes prior event rows. Instead, `EventStoreImpl.voidEvents` appends an `EventVoided(targetEventId)` tombstone record. On read, `activeEvents` is computed by excluding all `EventVoided` rows and any event whose `id` is referenced by a tombstone.

3. **Pure Deterministic Replay (`ScoringEngine.deriveInningsState`):**
   `InningsState` is derived purely from `activeEvents` + frozen `MatchRules` + `TeamRoster`.

4. **Atomic Summary Sync:**
   Inside the same SQLite transaction as `insertEvent` / tombstone insertion, `EventStoreImpl` recomputes and upserts the `innings_record` summary and `match_record.match_result_json` so the Match List displays live scores and derived `MatchStatus` without replaying every match's full event stream.

5. **Cross-Boundary Undo:**
   - Voiding `InningsStarted` of innings `> 1` deletes the empty `innings_record` for that innings and reverts the UI to the completed prior innings.
   - Voiding a match-completing delivery clears `match_result_json` to `NULL`, reverting derived `MatchState.status` back to `IN_PROGRESS` and restoring the scoring keypad.

## Consequences

- **Positive:** Zero destructive mutations on the event log; 100% deterministic recovery after process kill; undo works uniformly across deliveries, wickets, overs, innings boundaries, and match completion.
- **Negative:** Replaying an innings scales linearly with events in that innings (~120–150 events for T20), which is sub-millisecond in memory and acceptable for all limited-overs formats.
