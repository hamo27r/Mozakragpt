# Mozakra Android release signing

The app ID is `com.mozakra.app`. Keep this exact ID for every release so Android can install future APKs as updates and retain app data.

## Persistent signing key

Use the same long-lived release keystore and alias for every release. Do not generate a replacement key for an update, and never commit the keystore or passwords to Git.

Supply these environment variables to Gradle:

- `MOZAKRA_RELEASE_STORE_FILE`: path to the existing keystore file.
- `MOZAKRA_RELEASE_STORE_PASSWORD`: keystore password.
- `MOZAKRA_RELEASE_KEY_ALIAS`: existing release key alias.
- `MOZAKRA_RELEASE_KEY_PASSWORD`: key password.

When all four values are present, the `release` build type uses that signing config. Without them, release builds remain unsigned rather than silently using a debug key.

Example (use your secure local secret manager to populate values; do not paste passwords into a terminal command saved in shell history):

```sh
./gradlew :app:assembleRelease
```

Before publishing an update:
1. Verify the APK's signing certificate matches the currently installed release.
2. Increment `versionCode` (currently 2) and update `versionName`.
3. Build and install over the existing app without uninstalling.
4. Confirm local notes, flashcards, plans, and timer state remain intact.

The repository currently contains no release keystore. The owner must provide the existing persistent key securely before a signed update can be produced.

## GitHub Actions signed release

After securely adding these repository Actions secrets, run **Actions → Signed Android Release → Run workflow**:

- `MOZAKRA_RELEASE_KEYSTORE_BASE64`: base64-encoded bytes of the existing persistent keystore.
- `MOZAKRA_RELEASE_STORE_PASSWORD`: keystore password.
- `MOZAKRA_RELEASE_KEY_ALIAS`: existing key alias.
- `MOZAKRA_RELEASE_KEY_PASSWORD`: key password.

The workflow decodes the keystore only into the ephemeral GitHub runner's temporary directory, passes the credentials to Gradle as environment variables, runs release unit tests and lint, builds the signed APK, and uploads it as a 14-day artifact. It does not print or commit the keystore or passwords.

Do not run the release workflow until the owner has confirmed the keystore is the same certificate intended for future in-place updates. The workflow does not change `versionCode); increment it in the app before each release.
