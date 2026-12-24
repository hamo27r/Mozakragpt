create table if not exists public.ambassador_usage_limits (
  user_id uuid primary key references auth.users(id) on delete cascade,
  utc_day date not null default (now() at time zone 'utc')::date,
  request_count integer not null default 0 check (request_count >= 0),
  last_request_at timestamptz,
  updated_at timestamptz not null default now()
);
alter table public.ambassador_usage_limits enable row level security;
revoke all on public.ambassador_usage_limits from public, anon, authenticated;

create or replace function public.consume_ambassador_request(
  p_user_id uuid, p_daily_limit integer default 20, p_cooldown_seconds integer default 2
)
returns table(allowed boolean, requests_used integer, retry_after_seconds integer)
language plpgsql security definer set search_path = public, pg_temp as $$
declare
  v_now timestamptz := now();
  v_today date := (now() at time zone 'utc')::date;
  v_count integer;
  v_last timestamptz;
begin
  if p_user_id is null or p_daily_limit < 1 or p_cooldown_seconds < 0 then
    raise exception 'INVALID_RATE_LIMIT_ARGUMENTS';
  end if;
  insert into public.ambassador_usage_limits as u(user_id, utc_day, request_count, last_request_at, updated_at)
  values(p_user_id, v_today, 1, v_now, v_now)
  on conflict(user_id) do update set
    utc_day = v_today,
    request_count = case when u.utc_day = v_today then u.request_count + 1 else 1 end,
    last_request_at = v_now,
    updated_at = v_now
  where u.utc_day <> v_today or
    (u.request_count < p_daily_limit and
     (u.last_request_at is null or u.last_request_at <= v_now - make_interval(secs => p_cooldown_seconds)))
  returning u.request_count into v_count;
  if found then return query select true, v_count, 0; return; end if;
  select request_count, last_request_at into v_count, v_last
  from public.ambassador_usage_limits where user_id = p_user_id;
  return query select false, coalesce(v_count, 0),
    case when v_last is null then 0 else greatest(1, ceil(extract(epoch from
      (v_last + make_interval(secs => p_cooldown_seconds) - v_now)))::integer) end;
end; $$;

revoke all on function public.consume_ambassador_request(uuid, integer, integer) from public, anon, authenticated;
grant execute on function public.consume_ambassador_request(uuid, integer, integer) to service_role;
