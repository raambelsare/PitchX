BEGIN;
SELECT plan(2);

-- Setup: Create two mock users in auth.users
INSERT INTO auth.users (id, email)
VALUES
    ('11111111-1111-1111-1111-111111111111'::uuid, 'userA@test.com'),
    ('22222222-2222-2222-2222-222222222222'::uuid, 'userB@test.com')
ON CONFLICT DO NOTHING;

-- Test 1: Owner (User A) can insert and read their own match
SET ROLE authenticated;
SET request.jwt.claim.sub = '11111111-1111-1111-1111-111111111111';

INSERT INTO public.matches (title, match_format, overs, owner_id)
VALUES ('User A Match', 'T20', 20, '11111111-1111-1111-1111-111111111111'::uuid);

SELECT results_eq(
    'SELECT COUNT(*)::integer FROM public.matches WHERE owner_id = ''11111111-1111-1111-1111-111111111111''::uuid',
    ARRAY[1],
    'Owner (User A) can read their own match'
);

-- Test 2: Another user (User B) cannot read User A's match under RLS
SET request.jwt.claim.sub = '22222222-2222-2222-2222-222222222222';

SELECT results_eq(
    'SELECT COUNT(*)::integer FROM public.matches',
    ARRAY[0],
    'Another user (User B) cannot read User A match'
);

SELECT * FROM finish();
ROLLBACK;
