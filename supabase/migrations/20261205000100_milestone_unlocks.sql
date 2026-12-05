-- MOMENTUM — ten rank milestones and persistent unlock history.
-- Apply after 20261201000100_momentum_audit_hardening.sql.
--
-- An unlock is permanent and belongs to exactly one chapter. The client may request a row, but
-- PostgreSQL owns the canonical milestone timestamp: chapter start + the catalog's exact number of
-- 86,400-second days. No client-supplied date, calendar-month arithmetic, or day counter is trusted.

begin;

-- ── Rank catalog ────────────────────────────────────────────────────────────
-- Stable ids are shared with MilestoneCatalog.kt. Never rename or reuse an id; add a new row and a
-- forward migration instead. `required_days` is elapsed 24-hour days, not calendar dates.
create table if not exists public.milestone_definitions (
    id text primary key,
    display_name text not null,
    required_days integer not null,
    sort_order smallint not null,
    created_at timestamptz not null default now(),
    constraint milestone_definitions_id_stable check (
        id in (
            'LEVEL_1', 'LEVEL_2', 'LEVEL_3', 'LEVEL_4', 'LEVEL_5',
            'CROWN', 'ACE', 'ACE_MASTER', 'ACE_DOMINATOR', 'CONQUEROR'
        )
    ),
    constraint milestone_definitions_required_days_positive check (required_days > 0),
    constraint milestone_definitions_sort_order_range check (sort_order between 1 and 10),
    constraint milestone_definitions_sort_order_unique unique (sort_order)
);

insert into public.milestone_definitions (id, display_name, required_days, sort_order)
values
    ('LEVEL_1',       'LEVEL 1',       1,   1),
    ('LEVEL_2',       'LEVEL 2',       3,   2),
    ('LEVEL_3',       'LEVEL 3',       7,   3),
    ('LEVEL_4',       'LEVEL 4',       15,  4),
    ('LEVEL_5',       'LEVEL 5',       21,  5),
    ('CROWN',         'CROWN',         30,  6),
    ('ACE',           'ACE',           45,  7),
    ('ACE_MASTER',    'ACE MASTER',    60,  8),
    ('ACE_DOMINATOR', 'ACE DOMINATOR', 120, 9),
    ('CONQUEROR',     'CONQUEROR',     365, 10)
on conflict (id) do update
set display_name = excluded.display_name,
    required_days = excluded.required_days,
    sort_order = excluded.sort_order;

-- ── Unlock history ──────────────────────────────────────────────────────────
create table if not exists public.milestone_unlocks (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
    attempt_id uuid not null,
    milestone_id text not null references public.milestone_definitions (id) on delete restrict,
    unlocked_at timestamptz not null,
    created_at timestamptz not null default now(),
    -- The composite key ties an unlock to the same owner as its chapter. The referenced unique
    -- constraint is created by the audit-hardening migration.
    constraint milestone_unlocks_attempt_owner_fk
        foreign key (attempt_id, user_id)
        references public.streak_attempts (id, user_id)
        on delete cascade,
    constraint milestone_unlocks_attempt_milestone_key
        unique (attempt_id, milestone_id)
);

create index if not exists milestone_unlocks_user_unlocked_idx
    on public.milestone_unlocks (user_id, unlocked_at desc);

-- ── Canonical timestamp and threshold enforcement ───────────────────────────
-- The row is inserted only after the chapter has actually survived the required elapsed time. When
-- a client records a catch-up after several milestones, each row is checked independently. The
-- timestamp is rewritten from the server's chapter start so every device and every retry stores the
-- same exact instant. A five-second allowance matches the existing RPC clock-skew policy.
create or replace function public.validate_milestone_unlock()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_id uuid;
    v_started_at timestamptz;
    v_required_days integer;
    v_expected_at timestamptz;
begin
    v_user_id := auth.uid();
    if v_user_id is null or new.user_id is distinct from v_user_id then
        raise exception 'milestone_unlock_owner_mismatch' using errcode = '42501';
    end if;

    select attempt.started_at
      into v_started_at
      from public.streak_attempts as attempt
     where attempt.id = new.attempt_id
       and attempt.user_id = v_user_id;

    if not found then
        raise exception 'milestone_unlock_attempt_not_found' using errcode = '23503';
    end if;

    select definition.required_days
      into v_required_days
      from public.milestone_definitions as definition
     where definition.id = new.milestone_id;

    if not found then
        raise exception 'milestone_unlock_unknown_milestone' using errcode = '23503';
    end if;

    -- Multiplication by seconds keeps the interval an absolute duration. `started_at + interval
    -- '1 day'` would be calendar-aware and could become 23 or 25 hours across a DST boundary.
    v_expected_at := v_started_at
        + (v_required_days::bigint * 86400) * interval '1 second';

    if v_expected_at > now() + interval '5 seconds' then
        raise exception 'milestone_unlock_not_reached' using errcode = '23514';
    end if;

    new.unlocked_at := v_expected_at;
    new.created_at := now();
    return new;
end;
$$;

drop trigger if exists milestone_unlocks_validate on public.milestone_unlocks;
create trigger milestone_unlocks_validate
    before insert on public.milestone_unlocks
    for each row execute function public.validate_milestone_unlock();

-- ── Row-level security ──────────────────────────────────────────────────────
alter table public.milestone_definitions enable row level security;
alter table public.milestone_unlocks enable row level security;

drop policy if exists milestone_definitions_select_authenticated on public.milestone_definitions;
create policy milestone_definitions_select_authenticated on public.milestone_definitions
    for select to authenticated
    using (true);

drop policy if exists milestone_unlocks_select_own on public.milestone_unlocks;
create policy milestone_unlocks_select_own on public.milestone_unlocks
    for select to authenticated
    using ((select auth.uid()) = user_id);

drop policy if exists milestone_unlocks_insert_own on public.milestone_unlocks;
create policy milestone_unlocks_insert_own on public.milestone_unlocks
    for insert to authenticated
    with check ((select auth.uid()) = user_id);

-- Deliberately no update or delete policies: an earned rank is immutable.

-- ── Privileges ──────────────────────────────────────────────────────────────
-- Reads are scoped by RLS. Unlocks are insert-only for clients, so even a future accidental grant
-- cannot rewrite history. The server-side service_role keeps its Supabase default grant, but this
-- app never ships or uses that key.
revoke all on table public.milestone_definitions from anon, authenticated;
revoke all on table public.milestone_unlocks from anon, authenticated;

grant select on table public.milestone_definitions to authenticated;
grant select on table public.milestone_unlocks to authenticated;
-- Column-level insert prevents a client from supplying identity, row id, or creation metadata.
grant insert (attempt_id, milestone_id, unlocked_at) on table public.milestone_unlocks to authenticated;

revoke all on function public.validate_milestone_unlock() from public, anon, authenticated;

comment on table public.milestone_definitions is
    'Immutable ten-rank catalog. Stable ids are shared with the Android MilestoneCatalog.';
comment on table public.milestone_unlocks is
    'Permanent rank unlock history. One row per (chapter, rank); insert-only for authenticated clients.';

commit;
