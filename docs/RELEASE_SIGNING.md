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
