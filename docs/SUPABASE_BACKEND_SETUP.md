# Supabase AI backend

This project uses Supabase for the backend. The `study-assistant` Edge Function is deployed to the Mozakragpt Supabase project.

## Current deployment

- Function: `study-assistant`
- JWT verification: enabled
- OpenAI secret: read only by the Edge Function from `OPENAI_API_KEY`
- Model: `OPENAI_MODEL` if configured; otherwise `gpt-4.1-mini`
- Request payload: `task`, `language`, `sourceText`, and optional `question`
- Supported tasks: `tutor`, `summary`, `questions`, `exam_analysis`
- Input limit: 40–50,000 source characters; tutor question up to 4,000 characters
- Per-user limit: 15 accepted requests per UTC day, with an 8-second cooldown
- Provider storage: Responses API requests use `store: false`
- Lecture text is not written to the database or application logs

The function requires a valid Supabase Auth access token. It validates the token with Supabase Auth before calling OpenAI. The service-role key is used only inside the server function for the atomic quota RPC and is never sent to Android.

## Supabase project setup

1. Keep `OPENAI_API_KEY` in Supabase Edge Function Secrets. Never put it in Android resources, BuildConfig, source control, or chat.
2. Optionally set `OPENAI_MODEL` as a Supabase Edge Function secret. If omitted, the function uses `gpt-4.1-mini`.
3. Enable the Supabase Auth provider required by the Android client. Anonymous sign-in is intended for first-run/guest study sessions; configure CAPTCHA and abuse controls before public release.
4. Configure email confirmation, password reset redirects, and privacy disclosures before enabling permanent student accounts.
5. Do not expose the service-role key or grant direct client access to `ai_usage_limits`.

## Invoke contract

The Android client must send a Supabase Auth JWT in the Authorization header and call:

`POST /functions/v1/study-assistant`

Example body:

```json
{
  "task": "summary",
  "language": "ar",
  "sourceText": "..."
}
```

Successful response:

```json
{
  "answer": "...",
  "model": "gpt-4.1-mini",
  "task": "summary"
}
```

The Android study-assistant client now obtains a Supabase anonymous Auth session, encrypts the session tokens with an Android Keystore AES-GCM key, refreshes expired sessions, and calls this Edge Function. The Android project contains only the Supabase publishable key; the OpenAI and service-role credentials remain server-side. This source change still requires a successful Android CI build and a real-device end-to-end test before the APK can be described as connected.

## Database rate limiter

Migration `20261223150000_add_atomic_ai_request_limiter.sql` creates `public.consume_ai_request`. It performs an atomic per-user update and is executable only by `service_role`. The deployed function calls it before each provider request.

## Validation and release gates

- Type-check the Edge Function with Deno.
- Verify unauthenticated calls are rejected.
- Verify invalid tasks and oversized inputs are rejected.
- Verify the per-user daily limit and cooldown.
- Enable Anonymous Sign-Ins in Supabase Auth for guest sessions (required by the current Android client).
- Run Android unit tests, lint, and debug/release builds in GitHub Actions.
- Test the end-to-end flow on a real device before claiming AI is available to students.


## Supabase study groups

The `study-groups` Edge Function is deployed with JWT verification enabled. Android uses the same encrypted Supabase Auth session as the AI client. Supported actions are create, join by invite code, list, leave, and owner-only close. Invite codes are generated on the server; only SHA-256 hashes are stored. Database operations are performed through transactional SECURITY DEFINER RPCs available only to `service_role`, and group membership limits/capacity are checked server-side. The Android client migration and SQL migration are in the separate study-groups pull request and require Android CI plus a real-device test before release.
