# PitchX 2.0 — Agent Working Rules

These rules are non-negotiable for any agent working in this repository:

1. **Test Integrity**: Never delete, skip or weaken a test to get a build green. If a test fails, explain why and fix the code or the test.
2. **Acceptance Criteria**: Never rewrite or relabel acceptance criteria. Report against them exactly as written.
3. **External Sourcing**: Every external claim (a cricket rule, a library version, API compatibility) needs a working HTTPS link. If you cannot source it, mark it "TODO verify".
4. **Verifiable Reporting**: Report raw command output, not summaries. A command not run is `NOT VERIFIED`.
5. **Phase Control**: Stop after each phase and wait for explicit user approval before beginning the next phase.
6. **Git Discipline**: Commit after each approved phase with a clear message and report the commit hash.
7. **Dependencies**: Ask before adding any new dependency and justify it in one line.
