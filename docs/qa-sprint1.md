# PitchX 2.0 — Sprint 1 QA Checklist

## 1. Automated Verification

- [ ] `./gradlew generateSqlDelightInterface verifySqlDelightMigration` passes with 0 errors.
- [ ] `./gradlew :shared:domain:testAndroidHostTest` passes (100% of domain engine, rules, stats, setup validator, and scorecard projector tests).
- [ ] `./gradlew :shared:data:testAndroidHostTest` passes (SQLDelight migrations `0 -> 1 -> 2 -> 3`, append-only tombstone undo, atomic summary updates, player deduplication, legacy squad deserialization, kill-and-reopen driver persistence).
- [ ] `./gradlew :androidApp:testDebugUnitTest` passes (ViewModels: `MatchListViewModel`, `MatchSetupViewModel`, `ScoringViewModel`, `ScorecardViewModel`, Robolectric DB init).
- [ ] `./gradlew :androidApp:compileReleaseKotlin` succeeds with no demo seed logic in release bytecode.
- [ ] Forbidden imports check (`shared/*/src/commonMain`) returns 0 Android/Java imports.

## 2. Manual QA — Android Emulator & Device

### Match List
- [ ] Empty state renders `"No matches yet"` with `"Create Match"` CTA when no matches exist (Release build).
- [ ] Debug build seeds `demo_match_sprint_1` (`India vs Australia`) without duplicating on restart.
- [ ] Tapping Delete shows confirmation dialog; confirming removes the match and updates the list immediately.
- [ ] Derived status badge (`NOT STARTED`, `IN PROGRESS`, `COMPLETED`) and live score update immediately after scoring or undo.

### Match Setup
- [ ] Switching presets (`Leather`, `Tennis`, `Box`, `Custom`) populates editable `Overs`, `Balls/Over`, and `Max/Bowler`.
- [ ] Inline validation errors appear for blank/duplicate team names, `< 2` or `> 15` players, duplicate players, invalid overs/bowler limits, and missing toss winner.
- [ ] Typing an existing player name (e.g., different casing/whitespace) suggests and reuses the existing `Player.id`.
- [ ] Rotating the device or killing the process in the middle of Match Setup preserves all entered fields via `SavedStateHandle`.

### Offline Scoring & Cross-Boundary Undo
- [ ] Opening a new match prompts `SelectOpeners` (non-dismissible), then `SelectBowler` (non-dismissible).
- [ ] Scoring runs, boundaries, wides, no-balls (with Free Hit indicator), and wickets updates scoreboard, CRR/RRR, batter SR, and bowler economy.
- [ ] Completing an over prompts `SelectBowler` with the previous bowler disabled.
- [ ] Tapping `"Undo Last Ball"` inside `SelectNewBatter` or `SelectBowler` reverts the last event cleanly.
- [ ] Tapping `UNDO` after starting 2nd innings (0 balls bowled) reverts back to the end of 1st innings.
- [ ] Tapping `UNDO` on the match-winning ball clears the match result, restores `IN PROGRESS` status on the Match List, and re-enables the scoring keypad.

### Scorecard
- [ ] Tapping `"SCORECARD"` from `ScoringScreen` or tapping a `COMPLETED` match from `MatchListScreen` opens `ScorecardScreen`.
- [ ] Tabs switch between 1st and 2nd Innings.
- [ ] Dismissal text displays bowler and fielder names (e.g., `b Cummins`, `c Warner b Starc`, `lbw b Hazlewood`, `run out (Smith)`).
- [ ] Batters are accurately labeled as `not out`, `retired hurt`/`retired out`, or listed under `Did not bat`.

## 3. Manual QA — iOS Simulator

- [ ] Shared KMP domain & data frameworks compile cleanly for iOS simulator target.
- [ ] Core scoring, replay, and SQLDelight persistence behave identically to Android.
