-- MOMENTUM — audit hardening.
-- Apply after the schema and RPC migrations. These statements tighten boundaries that the
-- earlier migrations left implicit; they do not change the data model or the Android UI.

begin;

-- ── Function privileges ────────────────────────────────────────────────────
-- Trigger helpers are never part of the client API. Supabase grants EXECUTE on new
-- functions to anon/authenticated by default, so revoking from PUBLIC alone is not
-- enough: revoke the explicit role grants as well.
revoke all on function public.touch_updated_at() from public, anon, authenticated;
revoke all on function public.handle_new_momentum_user() from public, anon, authenticated;

-- Re-assert the RPC boundary. The previous migration revoked only from PUBLIC, which
-- does not remove Supabase's default EXECUTE grants to anon/authenticated.
revoke all on function public.get_server_time() from public, anon, authenticated;
revoke all on function public.start_streak(timestamptz, text) from public, anon, authenticated;
revoke all on function public.record_relapse(uuid, timestamptz, text) from public, anon, authenticated;

grant execute on function public.get_server_time() to authenticated;
grant execute on function public.start_streak(timestamptz, text) to authenticated;
grant execute on function public.record_relapse(uuid, timestamptz, text) to authenticated;

-- ── One reset per chapter ──────────────────────────────────────────────────
-- record_relapse already rejects an ended chapter, but the database should enforce the
-- same rule if a future code path ever bypasses the RPC.
create unique index if not exists one_relapse_per_attempt
    on public.relapse_events (attempt_id);
drop index if exists public.relapse_events_attempt_idx;

-- ── Relapse ownership consistency ──────────────────────────────────────────
-- A relapse row must belong to the same user as its chapter. The RPC checks this, and
-- this composite foreign key makes the invariant structural.
do $$
begin
    if not exists (
        select 1 from pg_constraint
        where conname = 'streak_attempts_id_user_unique'
          and conrelid = 'public.streak_attempts'::regclass
    ) then
        alter table public.streak_attempts
            add constraint streak_attempts_id_user_unique unique (id, user_id);
    end if;

    if not exists (
        select 1 from pg_constraint
        where conname = 'relapse_events_attempt_owner_fk'
          and conrelid = 'public.relapse_events'::regclass
    ) then
        alter table public.relapse_events
            add constraint relapse_events_attempt_owner_fk
            foreign key (attempt_id, user_id)
            references public.streak_attempts (id, user_id)
            on delete cascade;
    end if;
end;
$$;

-- ── RPC-only writes ────────────────────────────────────────────────────────
-- Streak and relapse mutations must pass through the transactional RPCs. Remove the
-- permissive write policies so an accidental future GRANT cannot reopen direct writes.
drop policy if exists streak_attempts_insert_own on public.streak_attempts;
drop policy if exists streak_attempts_update_own on public.streak_attempts;
drop policy if exists streak_attempts_delete_own on public.streak_attempts;

drop policy if exists relapse_events_insert_own on public.relapse_events;
drop policy if exists relapse_events_update_own on public.relapse_events;
drop policy if exists relapse_events_delete_own on public.relapse_events;

commit;
