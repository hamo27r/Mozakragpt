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
  on conflict (owner_id) do nothing
  returning * into v_invite;

  if not found then
    select * into v_invite
    from public.ambassador_invites
    where owner_id = p_user_id
    for update;
  end if;

  return jsonb_build_object(
    'code', v_invite.code,
    'referrals', v_invite.referrals,
    'active', v_invite.active
  );
end;
$$;

revoke all on function public.create_ambassador_invite_secure(uuid, text, text) from public, anon, authenticated;
grant execute on function public.create_ambassador_invite_secure(uuid, text, text) to service_role;
