-- Secure community feed, activity points and group leaderboard.
create table if not exists public.group_activity_events (
  group_id uuid not null references public.study_groups(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  activity_day date not null,
  activity_type text not null check (activity_type in ('quiz','flashcard','focus','note','planner','lecture')),
  created_at timestamptz not null default now(),
  primary key (group_id, user_id, activity_day, activity_type)
);
alter table public.group_activity_events enable row level security;
revoke all on public.group_activity_events from public, anon, authenticated;
grant all on public.group_activity_events to service_role;

create or replace function public.create_group_post_secure(
  p_user_id uuid, p_group_id uuid, p_body text, p_post_type text default 'note'
) returns jsonb language plpgsql security definer set search_path=public as $$
declare v_role text; v_post public.group_posts%rowtype;
begin
  if p_user_id is null or p_group_id is null or p_body is null
     or char_length(btrim(p_body)) not between 1 and 4000
     or p_post_type not in ('note','announcement') then
    raise exception 'INVALID_GROUP_POST';
  end if;
  select gm.role into v_role
    from public.group_members gm join public.study_groups sg on sg.id=gm.group_id
   where gm.group_id=p_group_id and gm.user_id=p_user_id and sg.status='active';
  if not found then raise exception 'NOT_GROUP_MEMBER'; end if;
  if p_post_type='announcement' and v_role<>'owner' then raise exception 'NOT_GROUP_OWNER'; end if;
  insert into public.group_posts(group_id,author_id,body,post_type,created_at,updated_at)
  values(p_group_id,p_user_id,btrim(p_body),p_post_type,now(),now())
  returning * into v_post;
  return jsonb_build_object('postId',v_post.id,'body',v_post.body,'postType',v_post.post_type,'createdAt',v_post.created_at);
end; $$;

create or replace function public.list_group_posts_secure(
  p_user_id uuid, p_group_id uuid, p_limit integer default 30
) returns jsonb language plpgsql security definer set search_path=public as $$
declare v_posts jsonb;
begin
  if p_user_id is null or p_group_id is null then raise exception 'INVALID_GROUP_ID'; end if;
  if not exists(select 1 from public.group_members where group_id=p_group_id and user_id=p_user_id) then
    raise exception 'NOT_GROUP_MEMBER';
  end if;
  select coalesce(jsonb_agg(row_to_json(posts)::jsonb order by posts.created_at desc),'[]'::jsonb)
    into v_posts
    from (
      select gp.id as "postId", gp.body, gp.post_type as "postType",
             coalesce(p.display_name,'Student') as "authorName",
             gp.created_at as "createdAt"
        from public.group_posts gp
        left join public.profiles p on p.id=gp.author_id
       where gp.group_id=p_group_id
       order by gp.created_at desc
       limit greatest(1,least(coalesce(p_limit,30),50))
    ) posts;
  return jsonb_build_object('posts',v_posts);
end; $$;

create or replace function public.record_group_activity_secure(
  p_user_id uuid, p_group_id uuid, p_activity_type text
) returns jsonb language plpgsql security definer set search_path=public as $$
declare
  v_day date := (now() at time zone 'utc')::date;
  v_points integer;
  v_awarded boolean := false;
  v_name text;
  v_progress public.group_progress%rowtype;
begin
  if p_user_id is null or p_group_id is null
     or p_activity_type not in ('quiz','flashcard','focus','note','planner','lecture') then
    raise exception 'INVALID_GROUP_ACTIVITY';
  end if;
  if not exists(select 1 from public.group_members where group_id=p_group_id and user_id=p_user_id) then
    raise exception 'NOT_GROUP_MEMBER';
  end if;
  v_points := case p_activity_type
    when 'quiz' then 5 when 'focus' then 3 when 'flashcard' then 2
    when 'lecture' then 2 when 'note' then 1 else 1 end;
  insert into public.group_activity_events(group_id,user_id,activity_day,activity_type)
  values(p_group_id,p_user_id,v_day,p_activity_type)
  on conflict do nothing;
  v_awarded := found;
  select coalesce(display_name,'Student') into v_name from public.profiles where id=p_user_id;
  insert into public.group_progress(
    group_id,user_id,display_name,points,streak,last_activity_day,last_activity_type,updated_at
  ) values(
    p_group_id,p_user_id,coalesce(v_name,'Student'),case when v_awarded then v_points else 0 end,
    1,v_day,p_activity_type,now()
  )
  on conflict(group_id,user_id) do update set
    display_name=excluded.display_name,
    points=public.group_progress.points + case when v_awarded then v_points else 0 end,
    streak=case
      when public.group_progress.last_activity_day=v_day then public.group_progress.streak
      when public.group_progress.last_activity_day=v_day-1 then public.group_progress.streak+1
      else 1 end,
    last_activity_day=greatest(public.group_progress.last_activity_day,v_day),
    last_activity_type=case when v_awarded then p_activity_type else public.group_progress.last_activity_type end,
    updated_at=now()
  returning * into v_progress;
  return jsonb_build_object(
    'awarded',v_awarded,'points',v_progress.points,'streak',v_progress.streak,
    'lastActivityDay',v_progress.last_activity_day
  );
end; $$;

create or replace function public.list_group_leaderboard_secure(
  p_user_id uuid, p_group_id uuid
) returns jsonb language plpgsql security definer set search_path=public as $$
declare v_rows jsonb;
begin
  if p_user_id is null or p_group_id is null then raise exception 'INVALID_GROUP_ID'; end if;
  if not exists(select 1 from public.group_members where group_id=p_group_id and user_id=p_user_id) then
    raise exception 'NOT_GROUP_MEMBER';
  end if;
  select coalesce(jsonb_agg(row_to_json(r)::jsonb order by r.points desc,r.streak desc,r.display_name asc),'[]'::jsonb)
    into v_rows
    from (
      select gp.user_id as "userId",coalesce(gp.display_name,'Student') as "displayName",
             gp.points,gp.streak,gp.last_activity_day as "lastActivityDay"
        from public.group_progress gp
       where gp.group_id=p_group_id
       order by gp.points desc,gp.streak desc,gp.display_name asc
       limit 25
    ) r;
  return jsonb_build_object('leaderboard',v_rows);
end; $$;

revoke all on function public.create_group_post_secure(uuid,uuid,text,text) from public,anon,authenticated;
revoke all on function public.list_group_posts_secure(uuid,uuid,integer) from public,anon,authenticated;
revoke all on function public.record_group_activity_secure(uuid,uuid,text) from public,anon,authenticated;
revoke all on function public.list_group_leaderboard_secure(uuid,uuid) from public,anon,authenticated;
grant execute on function public.create_group_post_secure(uuid,uuid,text,text) to service_role;
grant execute on function public.list_group_posts_secure(uuid,uuid,integer) to service_role;
grant execute on function public.record_group_activity_secure(uuid,uuid,text) to service_role;
grant execute on function public.list_group_leaderboard_secure(uuid,uuid) to service_role;
