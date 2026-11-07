-- Supabase Match & Scoring Table Initial Migration
-- Version: 20261105000000
-- Enforces deny-by-default RLS with authenticated user policies only
BEGIN;

CREATE TABLE IF NOT EXISTS public.matches (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title TEXT NOT NULL,
    match_format TEXT NOT NULL,
    overs INTEGER NOT NULL,
    balls_per_over INTEGER NOT NULL DEFAULT 6 CHECK (balls_per_over > 0),
    wide_penalty_runs INTEGER NOT NULL DEFAULT 1,
    no_ball_penalty_runs INTEGER NOT NULL DEFAULT 1,
    has_free_hit BOOLEAN NOT NULL DEFAULT true,
    owner_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now())
);

-- Index on owner_id for efficient query filtering and joins
CREATE INDEX IF NOT EXISTS idx_matches_owner_id ON public.matches(owner_id);

-- Enable RLS (Deny-by-default)
ALTER TABLE public.matches ENABLE ROW LEVEL SECURITY;

-- Allow authenticated owners to manage their own matches using (SELECT auth.uid()) for optimal caching
CREATE POLICY "Matches are accessible by owner"
    ON public.matches
    FOR ALL
    TO authenticated
    USING ((SELECT auth.uid()) = owner_id)
    WITH CHECK ((SELECT auth.uid()) = owner_id);

COMMIT;
