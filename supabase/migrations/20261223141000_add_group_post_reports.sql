create table if not exists public.group_post_reports (
  id uuid primary key default gen_random_uuid(),
  group_id uuid not null references public.study_groups(id) on delete cascade,
  post_id uuid not null references public.group_posts(id) on delete cascade,
  reporter_id uuid not null references auth.users(id) on delete cascade,
  reason text not null check (reason in ('spam', 'harassment', 'unsafe', 'misinformation', 'other')),
  details text not null default '' check (char_length(details) <= 500),
  status text not null default 'pending' check (status in ('pending', 'reviewed', 'actioned', 'dismissed')),
  created_at timestamptz not null default now(),
  unique (post_id, reporter_id)
);

alter table public.group_post_reports enable row level security;
revoke all on table public.group_post_reports from public, anon, authenticated;
grant select, insert, update, delete on table public.group_post_reports to service_role;

create or replace function public.report_group_post_secure(
  p_reporter_id uuid,
  p_post_id uuid,
  p_reason text,
  p_details text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_group_id uuid;
  v_report_id uuid;
begin
  if p_reporter_id is null or p_post_id is null
     or p_reason not in ('spam', 'harassment', 'unsafe', 'misinformation', 'other')
     or char_length(coalesce(p_details, '')) > 500 then
    raise exception 'INVALID_POST_REPORT';
  end if;

  select group_id into v_group_id
  from public.group_posts
  where id = p_post_id;

  if v_group_id is null then
    raise exception 'GROUP_POST_NOT_FOUND';
  end if;

  if not exists (
    select 1 from public.group_members
    where group_id = v_group_id and user_id = p_reporter_id
  ) then
    raise exception 'NOT_GROUP_MEMBER';
  end if;

  insert into public.group_post_reports(group_id, post_id, reporter_id, reason, details)
  values (v_group_id, p_post_id, p_reporter_id, p_reason, trim(coalesce(p_details, '')))
  on conflict (post_id, reporter_id) do nothing
  returning id into v_report_id;

  if v_report_id is null then
    raise exception 'POST_ALREADY_REPORTED';
  end if;

  return jsonb_build_object('reported', true, 'reportId', v_report_id);
end;
$$;

revoke all on function public.report_group_post_secure(uuid, uuid, text, text) from public, anon, authenticated;
grant execute on function public.report_group_post_secure(uuid, uuid, text, text) to service_role;
