# PitchX 2.0 Database Migrations

This directory contains version-controlled SQL migrations for Supabase Postgres backend.

## Conventions
- Sequential timestamps or numbers: `YYYYMMDDHHMMSS_description.sql` (e.g. `20261105000000_create_matches.sql`).
- All migrations must be idempotent or run in a transactional DDL block (`BEGIN; ... COMMIT;`).
- Rollback or down scripts should be tested against local Supabase CLI instances before pushing.
- No secrets, credentials, or service keys in SQL files.

