create or replace function public.list_group_posts_secure(
  p_user_id uuid, p_group_id uuid, p_limit integer default 30
) returns jsonb language plpgsql security definer set search_path=public as $$
declare v_posts jsonb;
begin
  if p_user_id is null or p_group_id is null then raise exception 'INVALID_GROUP_ID'; end if;
  if not exists(select 1 from public.group_members where group_id=p_group_id and user_id=p_user_id) then
    raise exception 'NOT_GROUP_MEMBER';
  end if;
  select coalesce(jsonb_agg(
    jsonb_build_object(
      'postId',posts.id,
      'body',posts.body,
      'postType',posts.post_type,
      'authorName',posts.author_name,
      'createdAt',posts.created_at
    ) order by posts.created_at desc
  ),'[]'::jsonb)
    into v_posts
    from (
      select gp.id,gp.body,gp.post_type,
             coalesce(p.display_name,'Student') as author_name,
             gp.created_at
        from public.group_posts gp
        left join public.profiles p on p.id=gp.author_id
       where gp.group_id=p_group_id
       order by gp.created_at desc
       limit greatest(1,least(coalesce(p_limit,30),50))
    ) posts;
  return jsonb_build_object('posts',v_posts);
end; $$;
