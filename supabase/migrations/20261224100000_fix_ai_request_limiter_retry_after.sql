-- Correct the retry-after value when a user has exhausted the UTC daily quota.
-- Also pin the SECURITY DEFINER function search_path and qualify catalog functions.
create or replace function public.consume_ai_request(
  p_user_id uuid,
  p_daily_limit integer default 15,
  p_cooldown_seconds integer default 8
)
returns table (allowed boolean, requests_used integer, retry_after_seconds integer)
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_now timestamptz := pg_catalog.now();
  v_today date := (pg_catalog.now() at time zone 'utc')::date;
  v_count integer;
  v_last timestamptz;
begin
  if p_user_id is null or p_daily_limit < 1 or p_cooldown_seconds < 0 then
    raise exception 'Invalid rate-limit arguments';
  end if;

  insert into public.ai_usage_limits as current_usage
    (user_id, utc_day, request_count, last_request_at, updated_at)
  values
    (p_user_id, v_today, 1, v_now, v_now)
  on conflict (user_id) do update
    set utc_day = v_today,
        request_count = case
          when current_usage.utc_day = v_today then current_usage.request_count + 1
          else 1
        end,
        last_request_at = v_now,
        updated_at = v_now
    where current_usage.utc_day <> v_today
       or (
         current_usage.request_count < p_daily_limit
         and (
           current_usage.last_request_at is null
           or current_usage.last_request_at <= v_now - pg_catalog.make_interval(secs => p_cooldown_seconds)
         )
       )
  returning current_usage.request_count into v_count;

  if found then
    return query select true, v_count, 0;
    return;
  end if;

  select request_count, last_request_at
    into v_count, v_last
    from public.ai_usage_limits
    where user_id = p_user_id;

  return query
    select false,
           coalesce(v_count, 0),
           case
             when v_count >= p_daily_limit
               then greatest(
                 1,
                 ceil(extract(epoch from (
                   ((pg_catalog.date_trunc('day', v_now at time zone 'utc') + interval '1 day') at time zone 'utc') - v_now
                 )))::integer
               )
             when v_last is null then 0
             else greatest(
               1,
               ceil(extract(epoch from (v_last + pg_catalog.make_interval(secs => p_cooldown_seconds) - v_now)))::integer
             )
           end;
end;
$$;

revoke all on function public.consume_ai_request(uuid, integer, integer) from public, anon, authenticated;
grant execute on function public.consume_ai_request(uuid, integer, integer) to service_role;
