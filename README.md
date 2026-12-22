# Mozakra — Android study app

Mozakra is an Android study app for turning PDFs, page photos, YouTube links, and pasted text into exam-style multiple-choice questions. It keeps English medical terminology in Arabic explanations and saves wrong answers for review.

## Current source baseline

- Source archive: `mozakra-project-v2.40-source.zip`
- App package: `com.hamo.study`
- Version: `2.40` (version code `46`)
- Minimum Android: API 24
- Target Android: API 34
- Language: Java, Android framework APIs
- Build system: the project uses `build.sh`; it does not currently use Gradle.
- Main Liquid Glass implementation: `GlassShader.java`, `EdgeGlass.java`, `Material.java`, `Appearance.java`, `DockGlass.java`, and `SheetGlass.java`.

## Repository status

This repository is the separate working repository for the new Mozakra build. The original `Mozakra` repository is not modified.

The source archive still needs to be uploaded to the repository root as:

`mozakra-project-v2.40-source.zip`

After that upload, the GitHub Actions workflow in `.github/workflows/build-apk.yml` will build the project and publish the resulting unsigned APK as a downloadable workflow artifact.

## Build locally

Requirements:

- JDK 17
- Android SDK platform `android-34`
- Android Build Tools `34.0.0`

From the extracted `mozakra-project` directory:

```bash
export ANDROID_SDK="$HOME/Android/Sdk"
VERSION_CODE=46 VERSION_NAME=2.40 ./build.sh
```

The script writes `build/aligned.apk` when no signing keystore is configured.

## Signing and installation

The original signing keystore is intentionally not included in the source archive. An unsigned APK cannot be installed as-is. A build signed with a different key also cannot update an existing installation signed with the old key; Android treats it as a different signing identity. Keep any signing keystore private and backed up.

## Liquid Glass verification status

The v2.40 source includes the shader path on Android 13+ and a software-rendered glass fallback on older devices. The source changelog says the v2.40 fidelity pass had not yet been compiled or run on a physical Android device. A successful GitHub Actions build will verify compilation and APK packaging, but device-level visual testing is still required.

See `docs/v240-changelog.md` and `docs/liquid-glass-spec.md` in the source archive for implementation notes and design requirements.
