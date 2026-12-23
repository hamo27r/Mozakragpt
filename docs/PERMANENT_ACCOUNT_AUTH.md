# Permanent account sign-in

Mozakra starts with a Supabase anonymous session so a student can begin studying immediately. The profile screen can now link that same guest user to an email address and password.

## Link the current guest account

1. Open Profile.
2. Enter an email address and a password with at least 8 characters.
3. Choose **Link guest account**.
4. If email confirmation is enabled in Supabase, open the confirmation email on the same or another device. Keep the app installed until confirmation is complete.

The app calls Supabase Auth `PUT /auth/v1/user` using the current guest access token. This upgrades the existing user rather than creating a second user, preserving the Supabase user ID used by private profile data and cloud sync.

## Sign in on another device

1. Install Mozakra and open Profile.
2. Choose **Sign in to an existing account**.
3. Enter the linked email and password.

The app calls `POST /auth/v1/token?grant_type=password` and stores the returned access/refresh tokens in the Android Keystore-encrypted session store.

## Supabase dashboard requirements

- Anonymous sign-ins must remain enabled for first launch.
- Email provider must be enabled under Authentication → Providers.
- Configure the email confirmation policy and production SMTP sender in Supabase.
- Configure the allowed redirect URL(s) for the confirmation link if your project uses a custom confirmation destination.

## Security notes

- Passwords are sent only over HTTPS to Supabase Auth and are never written to preferences, logs, or the database by Mozakra.
- Only the Supabase publishable key is embedded in the APK.
- Access and refresh tokens remain encrypted using Android Keystore-backed AES-GCM.
- Signing into a different account replaces the current local auth session. Local files remain on the device; review which account is active before uploading local study data to cloud sync.

## Password recovery

From the existing-account sign-in dialog, choose **Forgot password? Send reset
link** after entering the account email. The app calls Supabase Auth
`POST /auth/v1/recover`. Supabase sends the recovery email when the address
matches an account and the project's email provider/SMTP settings allow it.
The app displays a generic confirmation message to avoid revealing whether an
email address is registered. Follow the recovery link using the destination
configured in Supabase.

## Sign out

In Profile, choose **Sign out on this device** and confirm. The app calls
Supabase Auth `POST /auth/v1/logout` to revoke the current session, then
clears the Keystore-encrypted local session even if the network request fails.
If remote revocation cannot be confirmed, the app reports that distinction.
Local lecture files and study data are not erased by signing out.

## Current limitations

OAuth providers, account deletion, and a custom in-app password-change screen
are separate follow-up work.
