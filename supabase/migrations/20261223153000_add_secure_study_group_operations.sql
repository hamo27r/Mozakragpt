-- Transactional study-group operations. Client access is routed through the authenticated Edge Function.
create or replace function public.create_study_group_secure(p_user_id uuid,p_name text,p_description text,p_invite_code_hash text)
returns jsonb language plpgsql security definer set search_path=public as $$
declare v_group_id uuid; v_count integer;
begin
  if p_user_id is null or p_name is null or char_length(btrim(p_name)) not between 3 and 60
     or p_description is null or char_length(p_description)>300
     or p_invite_code_hash is null or p_invite_code_hash !~ '^[0-9a-f]{64}$' then raise exception 'INVALID_GROUP_INPUT'; end if;
  select count(*) into v_count from public.group_members where user_id=p_user_id;
  if v_count>=20 then raise exception 'GROUP_LIMIT_REACHED'; end if;
  insert into public.study_groups(name,description,owner_id,invite_code_hash,member_count,max_members,status,created_at,updated_at)
  values(btrim(p_name),btrim(p_description),p_user_id,p_invite_code_hash,1,50,'active',now(),now()) returning id into v_group_id;
  insert into public.group_members(group_id,user_id,role,joined_at) values(v_group_id,p_user_id,'owner',now());
  return jsonb_build_object('groupId',v_group_id,'name',btrim(p_name),'memberCount',1);
end; $$;

create or replace function public.join_study_group_secure(p_user_id uuid,p_invite_code_hash text)
returns jsonb language plpgsql security definer set search_path=public as $$
declare v_group public.study_groups%rowtype; v_count integer;
begin
  if p_user_id is null or p_invite_code_hash is null or p_invite_code_hash !~ '^[0-9a-f]{64}$' then raise exception 'INVALID_INVITE_CODE'; end if;
  select * into v_group from public.study_groups where invite_code_hash=p_invite_code_hash for update;
  if not found or v_group.status<>'active' then raise exception 'GROUP_NOT_FOUND'; end if;
  if exists(select 1 from public.group_members where group_id=v_group.id and user_id=p_user_id) then
    return jsonb_build_object('groupId',v_group.id,'joined',false);
  end if;
  select count(*) into v_count from public.group_members where user_id=p_user_id;
  if v_count>=20 then raise exception 'GROUP_LIMIT_REACHED'; end if;
  if v_group.member_count>=least(v_group.max_members,50) then raise exception 'GROUP_FULL'; end if;
  insert into public.group_members(group_id,user_id,role,joined_at) values(v_group.id,p_user_id,'member',now());
  update public.study_groups set member_count=member_count+1,updated_at=now() where id=v_group.id;
  return jsonb_build_object('groupId',v_group.id,'joined',true);
end; $$;

create or replace function public.list_my_study_groups_secure(p_user_id uuid)
returns jsonb language sql security definer set search_path=public as $$
  select jsonb_build_object('groups',coalesce(jsonb_agg(jsonb_build_object(
    'groupId',sg.id,'name',sg.name,'description',sg.description,'owner',sg.owner_id=p_user_id,
    'memberCount',sg.member_count,'joinedAt',extract(epoch from gm.joined_at)*1000
  ) order by gm.joined_at desc),'[]'::jsonb))
  from public.group_members gm join public.study_groups sg on sg.id=gm.group_id
  where gm.user_id=p_user_id and sg.status='active';
$$;

create or replace function public.leave_study_group_secure(p_user_id uuid,p_group_id uuid)
returns jsonb language plpgsql security definer set search_path=public as $$
declare v_group public.study_groups%rowtype; v_deleted integer;
begin
  if p_user_id is null or p_group_id is null then raise exception 'INVALID_GROUP_ID'; end if;
  select * into v_group from public.study_groups where id=p_group_id for update;
  if not found then return jsonb_build_object('left',false); end if;
  if v_group.owner_id=p_user_id then raise exception 'OWNER_CANNOT_LEAVE'; end if;
  delete from public.group_members where group_id=p_group_id and user_id=p_user_id;
  get diagnostics v_deleted=row_count;
  if v_deleted>0 then update public.study_groups set member_count=greatest(1,member_count-1),updated_at=now() where id=p_group_id; end if;
  return jsonb_build_object('left',v_deleted>0);
end; $$;

create or replace function public.close_study_group_secure(p_user_id uuid,p_group_id uuid)
returns jsonb language plpgsql security definer set search_path=public as $$
declare v_owner uuid;
begin
  if p_user_id is null or p_group_id is null then raise exception 'INVALID_GROUP_ID'; end if;
  select owner_id into v_owner from public.study_groups where id=p_group_id for update;
  if not found then raise exception 'GROUP_NOT_FOUND'; end if;
  if v_owner<>p_user_id then raise exception 'NOT_GROUP_OWNER'; end if;
  delete from public.study_groups where id=p_group_id;
  return jsonb_build_object('closed',true);
end; $$;

revoke all on function public.create_study_group_secure(uuid,text,text,text) from public,anon,authenticated;
revoke all on function public.join_study_group_secure(uuid,text) from public,anon,authenticated;
revoke all on function public.list_my_study_groups_secure(uuid) from public,anon,authenticated;
revoke all on function public.leave_study_group_secure(uuid,uuid) from public,anon,authenticated;
revoke all on function public.close_study_group_secure(uuid,uuid) from public,anon,authenticated;
grant execute on function public.create_study_group_secure(uuid,text,text,text) to service_role;
grant execute on function public.join_study_group_secure(uuid,text) to service_role;
grant execute on function public.list_my_study_groups_secure(uuid) to service_role;
grant execute on function public.leave_study_group_secure(uuid,uuid) to service_role;
grant execute on function public.close_study_group_secure(uuid,uuid) to service_role;
