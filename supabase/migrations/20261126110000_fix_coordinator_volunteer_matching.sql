-- Coordinator RLS hides other users' account rows. Use a role-gated read to
-- check active accounts and return only the matching fields used by the screen.
-- Keep contact_number in the response shape for existing desktop clients.
create or replace function public.find_eligible_volunteers(
  p_request_id uuid,
  p_skill_id bigint,
  p_service_area_id bigint,
  p_scheduled_start_at timestamptz default null,
  p_scheduled_end_at timestamptz default null
)
returns table (
  volunteer_account_id uuid,
  display_name text,
  contact_number text,
  approval_status public.volunteer_approval_status,
  availability_status public.volunteer_availability_status,
  availability_notes text,
  available_from timestamptz,
  available_until timestamptz,
  profile_version bigint,
  skill_ids bigint[],
  skill_names text[],
  service_area_ids bigint[],
  service_area_names text[],
  active_assignment_count bigint
)
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  if auth.uid() is null or private.current_app_role() is distinct from 'COORDINATOR' then
    raise exception 'Coordinator authorization required' using errcode = '42501';
  end if;
  if p_skill_id is null or p_service_area_id is null then
    raise exception 'A required skill and service area must be selected' using errcode = '22023';
  end if;
  if (p_scheduled_start_at is null) <> (p_scheduled_end_at is null)
      or (p_scheduled_start_at is not null and p_scheduled_start_at >= p_scheduled_end_at) then
    raise exception 'Assignment schedule is invalid' using errcode = '22007';
  end if;
  if not exists (
    select 1 from public.assistance_requests request
    where request.id = p_request_id and request.status = 'VERIFIED' and request.priority is not null
  ) then
    raise exception 'Request is not eligible for assignment' using errcode = '23514';
  end if;

  return query
  select profile.account_id, account.display_name, null::text, profile.approval_status,
    profile.availability_status, profile.availability_notes, profile.available_from,
    profile.available_until, profile.version,
    skills.ids, skills.names, areas.ids, areas.names,
    (select count(*) from public.volunteer_assignments workload
      where workload.volunteer_account_id = profile.account_id
        and workload.status in ('PENDING_ACCEPTANCE', 'ACCEPTED', 'IN_PROGRESS'))
  from public.volunteer_profiles profile
  join public.accounts account on account.id = profile.account_id
    and account.role = 'VOLUNTEER' and account.status = 'ACTIVE'
  cross join lateral (
    select array_agg(skill.id order by skill.id) as ids,
      array_agg(skill.name order by skill.id) as names
    from public.volunteer_skills link
    join public.skills skill on skill.id = link.skill_id and skill.active
    where link.volunteer_account_id = profile.account_id
  ) skills
  cross join lateral (
    select array_agg(area.id order by area.id) as ids,
      array_agg(area.name order by area.id) as names
    from public.volunteer_service_areas link
    join public.service_areas area on area.id = link.service_area_id and area.active
    where link.volunteer_account_id = profile.account_id
  ) areas
  where profile.approval_status = 'APPROVED'
    and profile.availability_status = 'AVAILABLE'
    and p_skill_id = any(skills.ids)
    and p_service_area_id = any(areas.ids)
    and (p_scheduled_start_at is null or (
      (profile.available_from is null or profile.available_from <= p_scheduled_start_at)
      and (profile.available_until is null or profile.available_until >= p_scheduled_end_at)
    ))
    and not exists (
      select 1 from public.volunteer_assignments existing_assignment
      where existing_assignment.volunteer_account_id = profile.account_id
        and existing_assignment.status in ('PENDING_ACCEPTANCE', 'ACCEPTED', 'IN_PROGRESS')
        and (
          p_scheduled_start_at is null
          or existing_assignment.active_window is null
          or existing_assignment.active_window && tstzrange(p_scheduled_start_at, p_scheduled_end_at, '[)')
        )
    )
  order by active_assignment_count, account.display_name;
end;
$$;

revoke all on function public.find_eligible_volunteers(uuid, bigint, bigint, timestamptz, timestamptz)
  from public, anon, service_role;
grant execute on function public.find_eligible_volunteers(uuid, bigint, bigint, timestamptz, timestamptz)
  to authenticated;
