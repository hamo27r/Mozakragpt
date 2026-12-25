-- Community study resources: student submissions with moderation before public listing.
-- Apply with Supabase CLI after reviewing the migration against the live project.

create table if not exists public.study_resources (
    id uuid primary key default gen_random_uuid(),
    owner_id uuid not null references auth.users(id) on delete cascade,
    title text not null check (char_length(trim(title)) between 4 and 140),
    description text not null default '' check (char_length(description) <= 2000),
    resource_kind text not null check (resource_kind in ('lecture', 'summary', 'question_bank', 'flashcards', 'exam', 'reference', 'other')),
    university text not null check (char_length(trim(university)) between 2 and 160),
    faculty text not null check (char_length(trim(faculty)) between 2 and 160),
    program text not null default '' check (char_length(program) <= 160),
    academic_year text not null check (char_length(trim(academic_year)) between 1 and 80),
    subject text not null check (char_length(trim(subject)) between 2 and 160),
    language_code text not null default 'ar' check (language_code ~ '^[a-z]{2}(-[A-Z]{2})?$'),
    storage_path text,
    source_url text,
    status text not null default 'pending' check (status in ('pending', 'approved', 'rejected', 'needs_changes')),
    moderator_id uuid references auth.users(id) on delete set null,
    moderation_note text not null default '' check (char_length(moderation_note) <= 1000),
    reviewed_at timestamptz,
    share_slug text unique,
    view_count bigint not null default 0 check (view_count >= 0),
    download_count bigint not null default 0 check (download_count >= 0),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint study_resources_has_location check (storage_path is not null or source_url is not null),
    constraint study_resources_source_url_scheme check (source_url is null or source_url ~ '^https://')
);

create index if not exists study_resources_approved_catalog_idx
    on public.study_resources (university, faculty, academic_year, subject, created_at desc)
    where status = 'approved';

create index if not exists study_resources_owner_status_idx
    on public.study_resources (owner_id, status, created_at desc);

create index if not exists study_resources_moderation_queue_idx
    on public.study_resources (created_at asc)
    where status in ('pending', 'needs_changes');

create or replace function public.set_study_resource_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
    new.updated_at = now();
    return new;
end;
$$;

drop trigger if exists study_resources_updated_at on public.study_resources;
create trigger study_resources_updated_at
before update on public.study_resources
for each row execute function public.set_study_resource_updated_at();

alter table public.study_resources enable row level security;

-- Public catalog is limited to reviewed/approved material.
drop policy if exists "Approved study resources are readable" on public.study_resources;
create policy "Approved study resources are readable"
on public.study_resources for select
to authenticated
using (status = 'approved');

-- Contributors can see their own submissions, including moderation outcomes.
drop policy if exists "Contributors can read their own resources" on public.study_resources;
create policy "Contributors can read their own resources"
on public.study_resources for select
to authenticated
using (owner_id = (select auth.uid()));

-- New contributions always enter moderation; clients cannot self-publish.
drop policy if exists "Authenticated users can submit resources" on public.study_resources;
create policy "Authenticated users can submit resources"
on public.study_resources for insert
to authenticated
with check (
    owner_id = (select auth.uid())
    and status = 'pending'
    and moderator_id is null
    and reviewed_at is null
    and share_slug is null
    and view_count = 0
    and download_count = 0
);

-- Owners may edit only their own unreviewed/rejected/needs-changes submissions.
-- Review state and moderation fields remain server/admin controlled.
drop policy if exists "Owners can edit unapproved submissions" on public.study_resources;
create policy "Owners can edit unapproved submissions"
on public.study_resources for update
to authenticated
using (
    owner_id = (select auth.uid())
    and status in ('pending', 'rejected', 'needs_changes')
)
with check (
    owner_id = (select auth.uid())
    and status in ('pending', 'rejected', 'needs_changes')
    and moderator_id is null
    and reviewed_at is null
    and share_slug is null
    and view_count = 0
    and download_count = 0
);

-- No client-side delete policy: moderation history and resource URLs are retained.
revoke all on public.study_resources from anon;
grant select on public.study_resources to authenticated;

-- Use column-level privileges so contributors cannot forge moderation state,
-- reviewer notes, ownership, counters, timestamps, or public share metadata.
revoke insert, update on public.study_resources from authenticated;
grant insert (
    owner_id, title, description, resource_kind, university, faculty, program,
    academic_year, subject, language_code, storage_path, source_url, status
) on public.study_resources to authenticated;
grant update (
    title, description, resource_kind, university, faculty, program,
    academic_year, subject, language_code, storage_path, source_url
) on public.study_resources to authenticated;
