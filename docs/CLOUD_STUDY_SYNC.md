# Private cloud study backup

The Android app can upload or restore a single snapshot of its approved local study
stores and extracted lecture text through the authenticated `study-sync` Edge
Function.

## Security model

- The function requires a valid Supabase Auth JWT (`verify_jwt: true`) and
  independently validates the user with `auth.getUser(token)`.
- It uses the service-role key only inside the Edge Function to access
  `public.user_study_data`; no service-role credential is shipped to Android.
- Each operation is scoped to the authenticated user's ID. Clients cannot
  supply or select another user's ID.
- The table remains server-only under RLS. The function does not log backup
  contents.
- Uploads are limited to 5 MiB and accept only the versioned Mozakra backup
  format. The local backup file format remains separately limited by
  `LocalBackupCodec`.
- `delete` removes only the cloud snapshot. It does not delete local data or
  the user's Supabase Auth account.

## Actions

POST `/functions/v1/study-sync` with the publishable key and the user's bearer
access token.

- `{"action":"push","payload":{...}}` replaces the authenticated user's cloud
  snapshot.
- `{"action":"pull"}` returns the snapshot or `found: false`.
- `{"action":"delete"}` deletes the cloud snapshot only.

## Account continuity and cross-device recovery

- First launch creates an anonymous Supabase session. Until it is linked, that
  guest identity is effectively tied to the installation because its refresh
  token is stored in the Android Keystore.
- The Profile screen can link the current guest identity to an email and
  password through Supabase Auth `PUT /auth/v1/user`. This preserves the same
  user ID, so the existing private profile and cloud snapshot remain attached
  to the account.
- On another device, sign in with the same email and password. The Android
  client stores the returned refresh token in its Keystore-backed encrypted
  session store; subsequent cloud-sync requests are scoped to that same user.
- Password-reset email requests use Supabase Auth `POST /auth/v1/recover`.
- OAuth providers, explicit sign-out/account deletion, and automatic background
  sync remain separate follow-up work. Cloud backup is currently manual and
  limited to 5 MiB per snapshot.
