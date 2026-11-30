-- Supabase Phase 7 Migration: Players, Match Sync Columns, Append-Only Match Events, and Spectator RLS
-- Version: 20261201000000
BEGIN;

-- 1. Extend public.matches with full match state and public spectator flag
ALTER TABLE public.matches
    ADD COLUMN IF NOT EXISTS is_public BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN IF NOT EXISTS rules_json JSONB,
    ADD COLUMN IF NOT EXISTS team_a_json JSONB,
    ADD COLUMN IF NOT EXISTS team_b_json JSONB,
    ADD COLUMN IF NOT EXISTS toss_winner_team_id TEXT,
    ADD COLUMN IF NOT EXISTS toss_elected_to_bat BOOLEAN,
    ADD COLUMN IF NOT EXISTS match_status TEXT NOT NULL DEFAULT 'SETUP',
    ADD COLUMN IF NOT EXISTS match_result_json JSONB,
    ADD COLUMN IF NOT EXISTS client_created_at BIGINT;

CREATE INDEX IF NOT EXISTS idx_matches_is_public ON public.matches(is_public) WHERE is_public = true;

CREATE POLICY "Public matches are readable by anyone"
    ON public.matches
    FOR SELECT
    TO anon, authenticated
    USING (is_public = true);

-- 2. Reusable players directory table
CREATE TABLE IF NOT EXISTS public.players (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now())
);

CREATE INDEX IF NOT EXISTS idx_players_owner_id ON public.players(owner_id);

ALTER TABLE public.players ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Players are managed by owner"
    ON public.players
    FOR ALL
    TO authenticated
    USING ((SELECT auth.uid()) = owner_id)
    WITH CHECK ((SELECT auth.uid()) = owner_id);

-- 3. Append-only match_events table with tombstone voided_at
CREATE TABLE IF NOT EXISTS public.match_events (
    id UUID PRIMARY KEY,
    match_id UUID NOT NULL REFERENCES public.matches(id) ON DELETE CASCADE,
    owner_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    innings_number INTEGER NOT NULL CHECK (innings_number > 0),
    sequence_number BIGINT NOT NULL CHECK (sequence_number > 0),
    timestamp_epoch_ms BIGINT NOT NULL,
    event_type TEXT NOT NULL,
    event_payload_json JSONB NOT NULL,
    voided_at TIMESTAMPTZ,
    voided_by_event_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now()),
    CONSTRAINT uq_match_events_seq UNIQUE (match_id, innings_number, sequence_number)
);

CREATE INDEX IF NOT EXISTS idx_match_events_match_seq
    ON public.match_events(match_id, innings_number, sequence_number);
CREATE INDEX IF NOT EXISTS idx_match_events_owner_id
    ON public.match_events(owner_id);

ALTER TABLE public.match_events ENABLE ROW LEVEL SECURITY;

-- Owner can read, insert, and tombstone-update their own match events (append-only: no DELETE policy)
CREATE POLICY "Match events are readable by owner"
    ON public.match_events
    FOR SELECT
    TO authenticated
    USING ((SELECT auth.uid()) = owner_id);

CREATE POLICY "Match events are insertable by owner"
    ON public.match_events
    FOR INSERT
    TO authenticated
    WITH CHECK ((SELECT auth.uid()) = owner_id);

CREATE POLICY "Match events are updatable by owner for void tombstones"
    ON public.match_events
    FOR UPDATE
    TO authenticated
    USING ((SELECT auth.uid()) = owner_id)
    WITH CHECK ((SELECT auth.uid()) = owner_id);

-- Anyone (anon or authenticated) can read events for public matches
CREATE POLICY "Public match events are readable by anyone"
    ON public.match_events
    FOR SELECT
    TO anon, authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.matches m
            WHERE m.id = match_events.match_id AND m.is_public = true
        )
    );

COMMIT;
