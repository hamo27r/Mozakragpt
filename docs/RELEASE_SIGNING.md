# Mozakra Android release signing

The app ID is `com.mozakra.app`. Keep this exact ID for every release.

## Current clean-install release

The owner has approved uninstalling the currently installed older app for this release. The old signing key is not required. Create a **new persistent release keystore** for this release, and preserve it securely: every release after this one must use this same new key so Android can install updates in place and retain app data.

Do not commit the keystore or passwords to Git, and never paste them into chat.

Supply these environment variables to Gradle:

- `MOZAKRA_RELEASE_STORE_FILE`: path to the new persistent keystore file.
- `MOZAKRA_RELEASE_STORE_PASSWORD`: keystore password.
- `MOZAKRA_RELEASE_KEY_ALIAS`: release key alias.
- `MOZAKRA_RELEASE_KEY_PASSWORD`: key password.

The GitHub Actions release workflow reads these repository **Settings → Secrets and variables → Actions** secrets:

- `MOZAKRA_RELEASE_KEYSTORE_BASE64`: base64-encoded contents of the new `.jks` keystore.
- `MOZAKRA_RELEASE_STORE_PASSWORD`
- `MOZAKRA_RELEASE_KEY_ALIAS`
- `MOZAKRA_RELEASE_KEY_PASSWORD`

Without all four values, release builds remain unsigned rather than silently using a debug key. Never add these values to source files or chat.

## Future updates

For every release after the clean-install release:
1. Keep `applicationId = "com.mozakra.app"` unchanged.
2. Reuse the exact same keystore and alias created for the clean-install release.
3. Increment `versionCode` and update `versionName`.
4. Install over the existing app without uninstalling.
5. Confirm local notes, flashcards, plans, and timer state remain intact.

The release key must be stored in a secure password manager and backed up safely. Losing it would prevent normal in-place updates.
