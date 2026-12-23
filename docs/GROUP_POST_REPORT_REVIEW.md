# Study group report review

Reports submitted from the Android group feed are stored in `public.group_post_reports`.

## Review queue

In the Supabase Dashboard for the Mozakragpt project, open Table Editor → `group_post_reports` and filter `status = pending`. Each row includes the group, post, reporter, reason, optional details, and timestamp.

Allowed statuses:
- `pending`: not yet reviewed
- `reviewed`: examined, no action decided yet
- `actioned`: moderator took action
- `dismissed`: report did not warrant action

## Safety and access

- The table has RLS enabled and no direct access for `anon` or `authenticated` clients.
- Only the server service role and trusted project administrators can review reports.
- A report does not automatically delete or hide a post.
- The Edge Function verifies the reporter's JWT and checks active group membership.
- Each user can report a given post once; users cannot report their own posts.

## Current limitation

The reporting flow and private queue are implemented. An in-app moderator console, moderator-role management, and automatic escalation workflows are not implemented yet. Until those exist, the project owner should review the queue in Supabase Dashboard.
