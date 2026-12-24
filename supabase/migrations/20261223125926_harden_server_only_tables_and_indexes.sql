-- Server-only data, explicit privileges, and lookup indexes.
create table public.ai_usage_limits (
  user_id uuid primary key references auth.users(id) on delete cascade,
  utc_day date not null,
  request_count integer not null default 0 check (request_count >= 0),
  last_request_at timestamptz,
  updated_at timestamptz not null default now()
);

create table public.ambassador_invites (
  owner_id uuid primary key references auth.users(id) on delete cascade,
  code text not null unique check (char_length(code) between 8 and 20),
  code_hash text not null unique,
  referrals integer not null default 0 check (referrals >= 0),
  active boolean not null default true,
  created_at timestamptz not null default now()
);

create table public.ambassador_referrals (
  referred_user_id uuid primary key references auth.users(id) on delete cascade,
  owner_id uuid not null references public.ambassador_invites(owner_id) on delete cascade,
  created_at timestamptz not null default now(),
  constraint ambassador_no_self_referral check (referred_user_id <> owner_id)
);

alter table public.ai_usage_limits enable row level security;
alter table public.ambassador_invites enable row level security;
alter table public.ambassador_referrals enable row level security;

create policy ai_usage_limits_server_only on public.ai_usage_limits
  for all to anon, authenticated using (false) with check (false);
create policy ambassador_invites_server_only on public.ambassador_invites
  for all to anon, authenticated using (false) with check (false);
create policy ambassador_referrals_server_only on public.ambassador_referrals
  for all to anon, authenticated using (false) with check (false);
create policy user_study_data_server_only on public.user_study_data
  for all to anon, authenticated using (false) with check (false);

revoke all on public.profiles from public, anon, authenticated;
grant select, insert, update on public.profiles to authenticated;
revoke all on public.study_groups, public.group_members, public.group_posts,
  public.group_progress from public, anon, authenticated;
grant all on public.study_groups, public.group_members, public.group_posts,
  public.group_progress to service_role;

revoke all on public.user_study_data, public.ai_usage_limits,
  public.ambassador_invites, public.ambassador_referrals
  from public, anon, authenticated;
grant all on public.user_study_data, public.ai_usage_limits,
  public.ambassador_invites, public.ambassador_referrals to service_role;

create index study_groups_owner_idx on public.study_groups(owner_id);
create index group_members_user_idx on public.group_members(user_id, joined_at desc);
create index group_posts_author_idx on public.group_posts(author_id);
create index group_posts_group_created_idx on public.group_posts(group_id, created_at desc);
create index group_progress_user_idx on public.group_progress(user_id);
create index ambassador_referrals_owner_idx on public.ambassador_referrals(owner_id, created_at desc);
