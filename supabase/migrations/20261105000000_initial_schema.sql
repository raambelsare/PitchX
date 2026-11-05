-- Supabase Match & Scoring Table Initial Migration
-- Version: 20261105000000
BEGIN;

CREATE TABLE IF NOT EXISTS public.matches (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title TEXT NOT NULL,
    match_format TEXT NOT NULL,
    overs INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now())
);

ALTER TABLE public.matches ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Allow public read-access for matches"
    ON public.matches FOR SELECT
    USING (true);

COMMIT;

