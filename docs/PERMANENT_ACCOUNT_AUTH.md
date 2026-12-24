# Permanent account sign-in

Mozakra starts with a Supabase anonymous session so a student can begin studying immediately. The profile screen can link that same guest user to an email address and password.

## Link the current guest account

1. Open Profile.
2. Enter an email address and a password with at least 8 characters.
3. Choose Link guest account.
4. If email confirmation is enabled in Supabase, open the confirmation email and keep the app installed until confirmation is complete.

The app calls Supabase Auth `PUT /auth/v1/user` with the current guest access token. This updates the existing user rather than creating a second user, preserving the Supabase user ID used by profile data and cloud sync.

## Sign in on another device

1. Install Mozakra and open Profile.
2. Choose Sign in to an existing account.
3. Enter the linked email and password.

The app calls `POST /auth/v1/token?grant_type=password` and stores the returned access and refresh tokens in the Android Keystore-encrypted session store.

## Supabase dashboard requirements

- Keep anonymous sign-ins enabled for first launch.
- Enable the Email provider under Authentication → Providers.
- Configure the email confirmation policy and a production SMTP sender.
- Configure allowed redirect URLs for the confirmation link if the project uses a custom confirmation destination.

## Security notes

- Passwords are sent only over HTTPS to Supabase Auth and are never written to preferences, logs, or the database by Mozakra.
- Only the Supabase publishable key is embedded in the app.
- Access and refresh tokens remain encrypted using Android Keystore-backed AES-GCM.
- Linking email preserves the current guest user ID. Signing into a different account changes the active cloud identity but does not delete local lecture files or local study data.

## Current limitations

This adds email/password linking and password sign-in. Password reset UI, OAuth providers, explicit sign-out/account deletion flows, and a dedicated account recovery screen remain follow-up work.
