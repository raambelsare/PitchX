-- Migration: 20261202000000_social_feed_profiles_and_import.sql
-- Adds user profiles, social following graph, linked match participants,
-- self-reported/CricHeroes imported career stats, certificates, and user settings.
BEGIN;

CREATE TABLE IF NOT EXISTS public.user_profiles (
    user_id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    username TEXT UNIQUE NOT NULL,
    display_name TEXT NOT NULL,
    bio TEXT DEFAULT '',
    city TEXT DEFAULT '',
    batting_style TEXT DEFAULT '',
    bowling_style TEXT DEFAULT '',
    avatar_url TEXT,
    is_profile_public BOOLEAN NOT NULL DEFAULT TRUE,
    show_imported_stats BOOLEAN NOT NULL DEFAULT TRUE,
    allow_followers BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.user_profiles
    ADD COLUMN IF NOT EXISTS allow_followers BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE IF NOT EXISTS public.user_follows (
    follower_id UUID NOT NULL REFERENCES public.user_profiles(user_id) ON DELETE CASCADE,
    following_id UUID NOT NULL REFERENCES public.user_profiles(user_id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (follower_id, following_id),
    CONSTRAINT no_self_follow CHECK (follower_id <> following_id)
);

ALTER TABLE public.players
    ADD COLUMN IF NOT EXISTS linked_user_id UUID REFERENCES public.user_profiles(user_id) ON DELETE SET NULL;

CREATE TABLE IF NOT EXISTS public.match_participants (
    match_id UUID NOT NULL REFERENCES public.matches(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.user_profiles(user_id) ON DELETE CASCADE,
    player_id TEXT NOT NULL,
    team_name TEXT NOT NULL,
    runs_scored INT NOT NULL DEFAULT 0,
    balls_faced INT NOT NULL DEFAULT 0,
    wickets_taken INT NOT NULL DEFAULT 0,
    runs_conceded INT NOT NULL DEFAULT 0,
    overs_bowled TEXT NOT NULL DEFAULT '0.0',
    played_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (match_id, user_id)
);

CREATE TABLE IF NOT EXISTS public.career_stat_records (
    id TEXT NOT NULL DEFAULT gen_random_uuid()::text,
    user_id UUID NOT NULL REFERENCES public.user_profiles(user_id) ON DELETE CASCADE,
    source TEXT NOT NULL CHECK (source IN ('MANUAL', 'CRICHEROES_IMPORT')),
    format TEXT NOT NULL CHECK (format IN ('LEATHER', 'TENNIS', 'BOX', 'CUSTOM', 'ALL')),
    matches INT NOT NULL DEFAULT 0,
    innings INT NOT NULL DEFAULT 0,
    runs_scored INT NOT NULL DEFAULT 0,
    high_score INT NOT NULL DEFAULT 0,
    fifties INT NOT NULL DEFAULT 0,
    hundreds INT NOT NULL DEFAULT 0,
    fours INT NOT NULL DEFAULT 0,
    sixes INT NOT NULL DEFAULT 0,
    wickets_taken INT NOT NULL DEFAULT 0,
    best_bowling TEXT NOT NULL DEFAULT '0/0',
    economy_rate NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    catches INT NOT NULL DEFAULT 0,
    imported_payload_json JSONB,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, id),
    UNIQUE (user_id, source, format)
);

CREATE TABLE IF NOT EXISTS public.player_certificates (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    user_id UUID NOT NULL REFERENCES public.user_profiles(user_id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    category TEXT NOT NULL CHECK (category IN ('BATTING', 'BOWLING', 'TOURNAMENT', 'MILESTONE', 'CRICHEROES')),
    match_id UUID REFERENCES public.matches(id) ON DELETE SET NULL,
    awarded_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    metadata_json JSONB DEFAULT '{}'::jsonb
);

CREATE TABLE IF NOT EXISTS public.user_settings (
    user_id UUID PRIMARY KEY REFERENCES public.user_profiles(user_id) ON DELETE CASCADE,
    theme_mode TEXT NOT NULL DEFAULT 'OLED_DARK' CHECK (theme_mode IN ('OLED_DARK', 'LIGHT', 'SYSTEM')),
    haptic_scoring BOOLEAN NOT NULL DEFAULT TRUE,
    auto_sync_wifi_only BOOLEAN NOT NULL DEFAULT FALSE,
    notify_follower_matches BOOLEAN NOT NULL DEFAULT TRUE,
    notify_tournaments BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_user_follows_follower ON public.user_follows(follower_id);
CREATE INDEX IF NOT EXISTS idx_match_participants_user_played ON public.match_participants(user_id, played_at DESC);

ALTER TABLE public.user_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_follows ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.match_participants ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.career_stat_records ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.player_certificates ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_settings ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Public profiles viewable by everyone" ON public.user_profiles;
CREATE POLICY "Public profiles viewable by everyone"
    ON public.user_profiles FOR SELECT
    USING (is_profile_public = TRUE OR (SELECT auth.uid()) = user_id);

DROP POLICY IF EXISTS "Users manage own profile" ON public.user_profiles;
CREATE POLICY "Users manage own profile"
    ON public.user_profiles FOR ALL
    USING ((SELECT auth.uid()) = user_id) WITH CHECK ((SELECT auth.uid()) = user_id);

DROP POLICY IF EXISTS "Anyone can read follow graph" ON public.user_follows;
CREATE POLICY "Anyone can read follow graph"
    ON public.user_follows FOR SELECT USING (TRUE);

DROP POLICY IF EXISTS "Users manage own follows" ON public.user_follows;
CREATE POLICY "Users manage own follows"
    ON public.user_follows FOR ALL
    USING ((SELECT auth.uid()) = follower_id) WITH CHECK ((SELECT auth.uid()) = follower_id);

DROP POLICY IF EXISTS "Participants viewable for public matches or followers" ON public.match_participants;
CREATE POLICY "Participants viewable for public matches or followers"
    ON public.match_participants FOR SELECT USING (TRUE);

DROP POLICY IF EXISTS "Match owners insert participants" ON public.match_participants;
CREATE POLICY "Match owners insert participants"
    ON public.match_participants FOR INSERT
    WITH CHECK (EXISTS (
        SELECT 1 FROM public.matches m WHERE m.id = match_participants.match_id AND m.owner_id = (SELECT auth.uid())
    ));

DROP POLICY IF EXISTS "Public career stats viewable" ON public.career_stat_records;
CREATE POLICY "Public career stats viewable"
    ON public.career_stat_records FOR SELECT
    USING (EXISTS (
        SELECT 1 FROM public.user_profiles p
        WHERE p.user_id = career_stat_records.user_id
          AND (p.is_profile_public = TRUE OR p.user_id = (SELECT auth.uid()))
    ));

DROP POLICY IF EXISTS "Users manage own career stats" ON public.career_stat_records;
CREATE POLICY "Users manage own career stats"
    ON public.career_stat_records FOR ALL
    USING ((SELECT auth.uid()) = user_id) WITH CHECK ((SELECT auth.uid()) = user_id);

DROP POLICY IF EXISTS "Public certificates viewable" ON public.player_certificates;
CREATE POLICY "Public certificates viewable"
    ON public.player_certificates FOR SELECT USING (TRUE);

DROP POLICY IF EXISTS "Users manage own certificates" ON public.player_certificates;
CREATE POLICY "Users manage own certificates"
    ON public.player_certificates FOR ALL
    USING ((SELECT auth.uid()) = user_id) WITH CHECK ((SELECT auth.uid()) = user_id);

DROP POLICY IF EXISTS "Users manage own settings" ON public.user_settings;
CREATE POLICY "Users manage own settings"
    ON public.user_settings FOR ALL
    USING ((SELECT auth.uid()) = user_id) WITH CHECK ((SELECT auth.uid()) = user_id);

COMMIT;
