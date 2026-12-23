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

## Current account limitation

The Android client currently creates an encrypted anonymous Supabase session
and stores its refresh token using Android Keystore. This makes the cloud
snapshot private to that session on that installation. Permanent email/social
account linking and cross-device recovery are not part of this increment and
must be implemented before advertising cross-device sync.
