# Mozakragpt Supabase backend

The Mozakragpt Supabase project is the shared backend for the Android study app. All deployed Edge Functions require JWT verification. Android contains only the public publishable key; OpenAI and service-role credentials remain server-side.

## Deployed Edge Functions

| Function | Purpose | Main actions |
|---|---|---|
| `study-assistant` | Source-grounded AI study tools | `tutor`, `summary`, `questions`, `exam_analysis` |
| `study-groups` | Private study groups and community | create, join, list, leave, close, posts_list, posts_create, posts_report, activity_record, leaderboard |
| `study-sync` | Per-user cloud backup | push, pull, delete; 5 MB payload limit |
| `user-profile` | Profile display name | get, update |
| `ambassador` | Referral invites | get, create, redeem |

All five functions are deployed with `verify_jwt = true`. Each function validates the bearer token with Supabase Auth before using the service-role client. The service-role key is never sent to Android.

## AI study assistant

- OpenAI secret: `OPENAI_API_KEY`, read only by `study-assistant`
- Optional model secret: `OPENAI_MODEL`; default is `gpt-4.1-mini`
- Request: `task`, `language`, `sourceText`, optional `question`
- Supported tasks: tutor, comprehensive summary, source-based questions, and past-exam analysis
- Source length: 40–50,000 characters; tutor question up to 4,000 characters
- Per-user quota: 15 accepted requests per UTC day, with an 8-second cooldown
- Responses API uses `store: false`; lecture text is not written to the database or application logs
- Upstream request timeout and invalid-response handling are enabled

The Android client obtains a Supabase anonymous Auth session, encrypts session tokens with an Android Keystore AES-GCM key, refreshes expired sessions, and calls the Edge Function. Anonymous sessions are currently supported; permanent account linking is not implemented yet.

## Database and migrations

The repository contains the same 13 migration versions recorded by the deployed Supabase database:

1. `20261223125910_initial_mozakragpt_schema.sql`
2. `20261223125926_harden_server_only_tables_and_indexes.sql`
3. `20261223131248_add_atomic_ai_request_limiter.sql`
4. `20261223132203_add_secure_study_group_operations.sql`
5. `20261223134428_add_group_feed_and_leaderboard.sql`
6. `20261223134515_fix_group_post_feed_order.sql`
7. `20261223140031_add_secure_ambassador_referrals.sql`
8. `20261223140244_add_group_post_reports.sql`
9. `20261223140329_prevent_self_reporting.sql`
10. `20261223140610_validate_report_reason.sql`
11. `20261223140832_increase_invite_code_entropy.sql`
12. `20261224073056_fix_ai_request_limiter_retry_after_and_search_path.sql`
13. `20261224073102_correct_ai_limiter_search_path_builtin_syntax.sql`

The migration filenames and versions were compared with the live migration history. The public tables have row-level security enabled. AI usage limits, referral data, and cloud backup data are server-only; client access is mediated by authenticated Edge Functions.

## Required secrets and setup

1. Keep `OPENAI_API_KEY` in Supabase Edge Function Secrets. Never put it in Android resources, BuildConfig, source control, or chat.
2. Optionally set `OPENAI_MODEL` as a Supabase Edge Function secret.
3. Enable Anonymous Sign-Ins in Supabase Auth for guest sessions.
4. Configure CAPTCHA and abuse controls before public release.
5. Configure email confirmation, password reset redirects, account linking, and privacy disclosures before enabling permanent student accounts.
6. Never expose the service-role key or grant direct client access to server-only tables.

## Validation and release gates

- Deno CI type-checks every Edge Function.
- Supabase security, performance, and health checks have been run against the project.
- Android CI runs unit tests, lint, and an internal debug build for validation only; it does not publish an APK artifact.
- A real-device end-to-end test is still required for authentication, AI, group actions, cloud backup, and the Liquid Glass rendering.
- **No APK release is planned until the complete university app and its agreed core features are finished and tested.**
