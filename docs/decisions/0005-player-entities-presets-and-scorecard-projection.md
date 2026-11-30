# ADR 0005: First-Class Player Entities, Match Presets, and Pure Scorecard Projection

- **Status:** Accepted
- **Date:** 2026-11-30
- **Sprint:** Sprint 1

## Context

Early Sprint 1 prototypes represented players as raw string IDs (`List<String>`), stored a mutable `match_status` flag, and lacked a full innings scorecard view. As PitchX moves toward local/box cricket matches with reusable player directories and editable presets, we need:
- Clean `Player(id, name)` identities without premature profile bloat (no roles or batting/bowling styles yet).
- Immutable per-match roster snapshots so editing a player later never alters historical match records.
- Derived match status and pure in-memory scorecard projections without extra persistence tables.

## Decision

1. **Minimal Player Directory (`player_record`, `2.sqm`):**
   `Player(val id: String, val name: String)` is stored in `player_record(id, name, created_at)`. Inline player entry during Match Setup matches existing names case-insensitively (trimmed) and reuses existing `Player.id`s before generating new UUIDs.

2. **Frozen Roster Snapshots & Legacy Compatibility:**
   `TeamRoster` carries `players: List<Player>` alongside `squad: List<String>` and `battingOrder: List<String>`. `TeamRosterDto` serializes the full `PlayerDto` snapshot into `match_record` JSON and falls back to `id -> Player(id, id)` when reading legacy `List<String>` squads.

3. **Match Presets & Setup Draft Persistence:**
   `MatchPreset` (`LEATHER`, `TENNIS`, `BOX`, `CUSTOM`) populates editable `MatchRules` validated by `MatchSetupValidator`. `MatchSetupDraft` is serialized as JSON inside `SavedStateHandle` to survive rotation and process death without a dedicated SQLite draft table.

4. **Derived Match Status:**
   `MatchState.status` (`NOT_STARTED`, `IN_PROGRESS`, `COMPLETED`) is derived directly from `inningsList` and `matchResult` rather than trusting a stored flag.

5. **Pure In-Memory Scorecard Projection:**
   `DismissalDetails` records `bowlerId: String?` (null for run outs and retirements; credited bowler for bowler wickets). `projectScorecard(matchState)` computes `MatchScorecardUiModel` purely in memory—classifying `NOT_OUT`, `OUT`, `RETIRED`, and `DID_NOT_BAT` batters, bowling figures, and extras—with zero additional database tables.

## Consequences

- **Positive:** Historical matches remain self-contained snapshots; legacy data remains readable; scorecard rendering cannot drift out of sync with the event log.
- **Negative:** Player name edits in future sprints will not retroactively rename players in already-saved match snapshots unless explicitly migrated.
