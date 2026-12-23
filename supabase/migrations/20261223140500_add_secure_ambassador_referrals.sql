create or replace function public.create_ambassador_invite_secure(
  p_user_id uuid,
  p_code text,
  p_code_hash text
)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_invite public.ambassador_invites%rowtype;
begin
  if p_user_id is null
     or p_code is null or p_code !~ '^[A-F0-9]{12}$'
     or p_code_hash is null or p_code_hash !~ '^[a-f0-9]{64}$' then
    raise exception 'INVALID_AMBASSADOR_INVITE';
  end if;

  insert into public.ambassador_invites(owner_id, code, code_hash, referrals, active)
  values (p_user_id, p_code, p_code_hash, 0, true)
  on conflict (owner_id) do update
    set code = excluded.code,
        code_hash = excluded.code_hash,
        active = true
  returning * into v_invite;

  return jsonb_build_object(
    'code', v_invite.code,
    'referrals', v_invite.referrals,
    'active', v_invite.active
  );
end;
$$;

create or replace function public.get_ambassador_invite_secure(p_user_id uuid)
returns jsonb
language sql
security definer
set search_path = public, pg_temp
as $$
  select case when i.owner_id is null then null else jsonb_build_object(
    'code', i.code,
    'referrals', i.referrals,
    'active', i.active
  ) end
  from (select p_user_id as user_id) requested
  left join public.ambassador_invites i on i.owner_id = requested.user_id;
$$;

create or replace function public.redeem_ambassador_invite_secure(
  p_referred_user_id uuid,
  p_code_hash text
)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_owner_id uuid;
  v_inserted integer;
begin
  if p_referred_user_id is null
     or p_code_hash is null or p_code_hash !~ '^[a-f0-9]{64}$' then
    raise exception 'INVALID_AMBASSADOR_INVITE';
  end if;

  select owner_id into v_owner_id
  from public.ambassador_invites
  where code_hash = p_code_hash and active = true
  for update;

  if v_owner_id is null then
    raise exception 'AMBASSADOR_INVITE_NOT_FOUND';
  end if;
  if v_owner_id = p_referred_user_id then
    raise exception 'AMBASSADOR_SELF_REFERRAL';
  end if;

  insert into public.ambassador_referrals(owner_id, referred_user_id)
  values (v_owner_id, p_referred_user_id)
  on conflict (referred_user_id) do nothing;

  get diagnostics v_inserted = row_count;
  if v_inserted = 0 then
    raise exception 'AMBASSADOR_ALREADY_REDEEMED';
  end if;

  update public.ambassador_invites
  set referrals = referrals + 1
  where owner_id = v_owner_id;

  return jsonb_build_object('redeemed', true);
end;
$$;

revoke all on function public.create_ambassador_invite_secure(uuid, text, text) from public, anon, authenticated;
revoke all on function public.get_ambassador_invite_secure(uuid) from public, anon, authenticated;
revoke all on function public.redeem_ambassador_invite_secure(uuid, text) from public, anon, authenticated;
grant execute on function public.create_ambassador_invite_secure(uuid, text, text) to service_role;
grant execute on function public.get_ambassador_invite_secure(uuid) to service_role;
grant execute on function public.redeem_ambassador_invite_secure(uuid, text) to service_role;
