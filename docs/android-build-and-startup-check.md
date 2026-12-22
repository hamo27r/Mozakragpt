# Android build and startup validation

## Build

The GitHub Actions workflow `.github/workflows/android.yml` builds the debug APK with Java 17 and Gradle 8.11.1 using `assembleDebug`, then uploads `app/build/outputs/apk/debug/app-debug.apk` as the `mozakra-debug-apk` artifact.

## Startup validation still required

A successful compile does not prove the app launches on a device. After installing the APK as an update over the existing app, verify:

- The app reaches its main screen without closing.
- Liquid-glass backdrop and animation render without a startup exception.
- Navigation and basic study screens open.
- Existing app data remains present after an in-place update.

If startup fails, capture the Android crash log and fix the actual exception before labeling the APK device-tested.
