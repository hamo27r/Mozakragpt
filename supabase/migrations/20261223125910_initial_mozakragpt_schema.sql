-- Initial Mozakragpt relational schema. Mirrors the deployed baseline.
create table public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  display_name text not null default 'Student'
    check (char_length(display_name) between 1 and 60),
  avatar_path text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.study_groups (
  id uuid primary key default gen_random_uuid(),
  name text not null check (char_length(name) between 3 and 60),
  description text not null default '' check (char_length(description) <= 300),
  owner_id uuid not null references auth.users(id) on delete restrict,
  invite_code_hash text not null unique,
  member_count integer not null default 1 check (member_count between 0 and 50),
  max_members integer not null default 50 check (max_members between 1 and 50),
  status text not null default 'active' check (status in ('active', 'closed')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.group_members (
  group_id uuid not null references public.study_groups(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  role text not null default 'member' check (role in ('owner', 'member')),
  joined_at timestamptz not null default now(),
  primary key (group_id, user_id)
);

create table public.group_posts (
  id uuid primary key default gen_random_uuid(),
  group_id uuid not null references public.study_groups(id) on delete cascade,
  author_id uuid not null references auth.users(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 4000),
  post_type text not null default 'note' check (post_type in ('note', 'announcement')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.group_progress (
  group_id uuid not null references public.study_groups(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  display_name text not null default 'Student'
    check (char_length(display_name) between 1 and 60),
  points integer not null default 0 check (points >= 0),
  streak integer not null default 0 check (streak >= 0),
  last_activity_day date,
  last_activity_type text
    check (last_activity_type in ('quiz', 'flashcard', 'focus', 'note', 'planner', 'lecture')),
  updated_at timestamptz not null default now(),
  primary key (group_id, user_id)
);

create table public.user_study_data (
  user_id uuid primary key references auth.users(id) on delete cascade,
  payload jsonb not null,
  format_version integer not null default 1 check (format_version > 0),
  updated_at timestamptz not null default now()
);

alter table public.profiles enable row level security;
alter table public.study_groups enable row level security;
alter table public.group_members enable row level security;
alter table public.group_posts enable row level security;
alter table public.group_progress enable row level security;
alter table public.user_study_data enable row level security;

create policy profile_select_own on public.profiles
  for select to authenticated using ((select auth.uid()) = id);
create policy profile_insert_own on public.profiles
  for insert to authenticated with check ((select auth.uid()) = id);
create policy profile_update_own on public.profiles
  for update to authenticated using ((select auth.uid()) = id)
  with check ((select auth.uid()) = id);

create policy groups_select_member on public.study_groups
  for select to authenticated
  using (status = 'active' and exists (
    select 1 from public.group_members gm
    where gm.group_id = study_groups.id and gm.user_id = (select auth.uid())
  ));
create policy members_select_self on public.group_members
  for select to authenticated using (user_id = (select auth.uid()));
create policy posts_select_member on public.group_posts
  for select to authenticated using (exists (
    select 1 from public.group_members gm
    where gm.group_id = group_posts.group_id and gm.user_id = (select auth.uid())
  ));
create policy progress_select_member on public.group_progress
  for select to authenticated using (exists (
    select 1 from public.group_members gm
    where gm.group_id = group_progress.group_id and gm.user_id = (select auth.uid())
  ));

grant select, insert, update on public.profiles to authenticated;
grant all on public.profiles, public.study_groups, public.group_members,
  public.group_posts, public.group_progress, public.user_study_data to service_role;
