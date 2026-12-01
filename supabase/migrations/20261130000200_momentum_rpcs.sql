-- MOMENTUM — trusted-time RPCs.
-- All mutations are transactional, identity comes from auth.uid(), and no client-supplied
-- user id is trusted. Functions are SECURITY DEFINER with an empty search_path and fully
-- qualified references.

begin;

-- Trusted server time for anchoring the live display.
create or replace function public.get_server_time()
returns timestamptz
language sql
stable
security definer
set search_path = ''
as $$
    select now();
$$;

-- Starts exactly one active chapter. Future starts are rejected using server time
-- (with a small clock-skew allowance). An advisory lock and a partial unique index
-- both protect against duplicate active attempts under concurrent requests.
create or replace function public.start_streak(
    p_started_at timestamptz,
    p_timezone text
)
returns public.streak_attempts
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user uuid := auth.uid();
    v_timezone text := btrim(coalesce(p_timezone, ''));
    v_attempt public.streak_attempts;
begin
    if v_user is null then
        raise exception 'not authenticated' using errcode = '42501';
    end if;
    if p_started_at is null then
        raise exception 'a start time is required' using errcode = '22023';
    end if;
    if p_started_at > now() + interval '5 seconds' then
        raise exception 'a streak cannot start in the future' using errcode = '22007';
    end if;
    if v_timezone = '' or not exists (
        select 1 from pg_catalog.pg_timezone_names tz where tz.name = v_timezone
    ) then
        raise exception 'invalid timezone' using errcode = '22023';
    end if;

    perform pg_advisory_xact_lock(hashtextextended(v_user::text, 0));

    if exists (
        select 1 from public.streak_attempts a
        where a.user_id = v_user and a.ended_at is null
    ) then
        raise exception 'an active streak already exists' using errcode = '23505';
    end if;

    insert into public.streak_attempts (user_id, started_at, start_timezone)
    values (v_user, p_started_at, v_timezone)
    returning * into v_attempt;

    return v_attempt;
end;
$$;

-- Ends the active chapter and records the reset in one transaction. No new streak is
-- ever created here. The chapter's original start timestamp and timezone are untouched.
create or replace function public.record_relapse(
    p_attempt_id uuid,
    p_occurred_at timestamptz,
    p_note text default null
)
returns public.relapse_events
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user uuid := auth.uid();
    v_note text := nullif(btrim(coalesce(p_note, '')), '');
    v_attempt public.streak_attempts;
    v_event public.relapse_events;
begin
    if v_user is null then
        raise exception 'not authenticated' using errcode = '42501';
    end if;
    if p_attempt_id is null or p_occurred_at is null then
        raise exception 'an attempt and occurrence time are required' using errcode = '22023';
    end if;
    if v_note is not null and char_length(v_note) > 500 then
        raise exception 'note is too long' using errcode = '22023';
    end if;

    select * into v_attempt
    from public.streak_attempts a
    where a.id = p_attempt_id and a.user_id = v_user
    for update;

    if not found then
        raise exception 'streak attempt not found' using errcode = 'P0002';
    end if;
    if v_attempt.ended_at is not null then
        raise exception 'this chapter has already ended' using errcode = '23505';
    end if;
    if p_occurred_at < v_attempt.started_at then
        raise exception 'a reset cannot occur before the chapter began' using errcode = '22007';
    end if;
    if p_occurred_at > now() + interval '5 seconds' then
        raise exception 'a reset cannot occur in the future' using errcode = '22007';
    end if;

    update public.streak_attempts
    set ended_at = p_occurred_at,
        end_reason = 'RELAPSE',
        updated_at = now()
    where id = v_attempt.id;

    insert into public.relapse_events (user_id, attempt_id, occurred_at, reported_at, note)
    values (v_user, v_attempt.id, p_occurred_at, now(), v_note)
    returning * into v_event;

    return v_event;
end;
$$;

-- Only signed-in users may call these functions. The service role is intentionally
-- not required by the app.
revoke all on function public.get_server_time() from public;
revoke all on function public.start_streak(timestamptz, text) from public;
revoke all on function public.record_relapse(uuid, timestamptz, text) from public;

grant execute on function public.get_server_time() to authenticated;
grant execute on function public.start_streak(timestamptz, text) to authenticated;
grant execute on function public.record_relapse(uuid, timestamptz, text) to authenticated;

commit;
