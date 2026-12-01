-- MOMENTUM — core schema, ownership rules, and row-level security.
-- Apply with the Supabase CLI (`supabase db push`) or paste into the SQL editor.
-- This migration deliberately contains no seed data and no service-role secrets.

begin;

create extension if not exists pgcrypto;

-- ── Profiles ────────────────────────────────────────────────────────────────
create table if not exists public.profiles (
    id uuid primary key references auth.users (id) on delete cascade,
    display_name text not null,
    timezone text not null,
    onboarding_completed boolean not null default false,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint profiles_display_name_length check (char_length(btrim(display_name)) between 1 and 50),
    constraint profiles_timezone_not_blank check (char_length(btrim(timezone)) > 0)
);

-- ── Streak attempts ─────────────────────────────────────────────────────────
create table if not exists public.streak_attempts (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users (id) on delete cascade,
    started_at timestamptz not null,
    start_timezone text not null,
    ended_at timestamptz,
    end_reason text,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint streak_end_after_start check (ended_at is null or ended_at >= started_at),
    constraint streak_end_reason check (
        (ended_at is null and end_reason is null)
        or (ended_at is not null and end_reason in ('RELAPSE', 'OTHER'))
    ),
    constraint streak_timezone_not_blank check (char_length(btrim(start_timezone)) > 0)
);

-- Exactly one active chapter per person, enforced independently of the app.
create unique index if not exists one_active_streak_per_user
    on public.streak_attempts (user_id)
    where ended_at is null;

create index if not exists streak_attempts_user_started_idx
    on public.streak_attempts (user_id, started_at desc);

-- ── Relapse events ──────────────────────────────────────────────────────────
create table if not exists public.relapse_events (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users (id) on delete cascade,
    attempt_id uuid not null references public.streak_attempts (id) on delete cascade,
    occurred_at timestamptz not null,
    reported_at timestamptz not null default now(),
    note text,
    created_at timestamptz not null default now(),
    constraint relapse_note_length check (note is null or char_length(note) <= 500)
);

create index if not exists relapse_events_user_occurred_idx
    on public.relapse_events (user_id, occurred_at desc);
create index if not exists relapse_events_attempt_idx
    on public.relapse_events (attempt_id);

-- ── Updated-at maintenance ──────────────────────────────────────────────────
create or replace function public.touch_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
    new.updated_at := now();
    return new;
end;
$$;

drop trigger if exists profiles_touch_updated_at on public.profiles;
create trigger profiles_touch_updated_at
    before update on public.profiles
    for each row execute function public.touch_updated_at();

drop trigger if exists streak_attempts_touch_updated_at on public.streak_attempts;
create trigger streak_attempts_touch_updated_at
    before update on public.streak_attempts
    for each row execute function public.touch_updated_at();

-- ── Profile creation on sign-up ─────────────────────────────────────────────
-- The app also creates a missing profile defensively, but this trigger makes every
-- new auth user whole even before the first client call.
create or replace function public.handle_new_momentum_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_name text;
begin
    v_name := nullif(btrim(coalesce(new.raw_user_meta_data ->> 'display_name', '')), '');
    if v_name is null then
        v_name := nullif(btrim(split_part(coalesce(new.email, ''), '@', 1)), '');
    end if;
    if v_name is null then
        v_name := 'Friend';
    end if;

    insert into public.profiles (id, display_name, timezone, onboarding_completed)
    values (new.id, left(v_name, 50), 'UTC', false)
    on conflict (id) do nothing;

    return new;
end;
$$;

drop trigger if exists on_auth_user_created_momentum on auth.users;
create trigger on_auth_user_created_momentum
    after insert on auth.users
    for each row execute function public.handle_new_momentum_user();

-- ── Row-level security ──────────────────────────────────────────────────────
alter table public.profiles enable row level security;
alter table public.streak_attempts enable row level security;
alter table public.relapse_events enable row level security;

drop policy if exists profiles_select_own on public.profiles;
create policy profiles_select_own on public.profiles
    for select to authenticated
    using ((select auth.uid()) = id);

drop policy if exists profiles_insert_own on public.profiles;
create policy profiles_insert_own on public.profiles
    for insert to authenticated
    with check ((select auth.uid()) = id);

drop policy if exists profiles_update_own on public.profiles;
create policy profiles_update_own on public.profiles
    for update to authenticated
    using ((select auth.uid()) = id)
    with check ((select auth.uid()) = id);

drop policy if exists profiles_delete_own on public.profiles;
create policy profiles_delete_own on public.profiles
    for delete to authenticated
    using ((select auth.uid()) = id);

drop policy if exists streak_attempts_select_own on public.streak_attempts;
create policy streak_attempts_select_own on public.streak_attempts
    for select to authenticated
    using ((select auth.uid()) = user_id);

drop policy if exists streak_attempts_insert_own on public.streak_attempts;
create policy streak_attempts_insert_own on public.streak_attempts
    for insert to authenticated
    with check ((select auth.uid()) = user_id);

drop policy if exists streak_attempts_update_own on public.streak_attempts;
create policy streak_attempts_update_own on public.streak_attempts
    for update to authenticated
    using ((select auth.uid()) = user_id)
    with check ((select auth.uid()) = user_id);

drop policy if exists streak_attempts_delete_own on public.streak_attempts;
create policy streak_attempts_delete_own on public.streak_attempts
    for delete to authenticated
    using ((select auth.uid()) = user_id);

drop policy if exists relapse_events_select_own on public.relapse_events;
create policy relapse_events_select_own on public.relapse_events
    for select to authenticated
    using ((select auth.uid()) = user_id);

drop policy if exists relapse_events_insert_own on public.relapse_events;
create policy relapse_events_insert_own on public.relapse_events
    for insert to authenticated
    with check ((select auth.uid()) = user_id);

drop policy if exists relapse_events_update_own on public.relapse_events;
create policy relapse_events_update_own on public.relapse_events
    for update to authenticated
    using ((select auth.uid()) = user_id)
    with check ((select auth.uid()) = user_id);

drop policy if exists relapse_events_delete_own on public.relapse_events;
create policy relapse_events_delete_own on public.relapse_events
    for delete to authenticated
    using ((select auth.uid()) = user_id);

-- ── Table privileges ────────────────────────────────────────────────────────
-- Reads are scoped by RLS. Profiles are editable by their owner. Streak and relapse
-- writes must go through the transactional RPCs in the next migration, so direct
-- table mutation is denied even though the RLS write policies above remain as
-- defence in depth if privileges are ever widened.
revoke all on table public.profiles from anon, authenticated;
revoke all on table public.streak_attempts from anon, authenticated;
revoke all on table public.relapse_events from anon, authenticated;

grant select, insert, update on table public.profiles to authenticated;
grant select on table public.streak_attempts to authenticated;
grant select on table public.relapse_events to authenticated;

commit;
