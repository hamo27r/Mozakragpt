# Mozakra — Native Android learning assistant

Mozakra is being rebuilt as an Android-native learning assistant using Kotlin and Jetpack Compose. The original `Mozakra` repository is intentionally left untouched; all work in this repository is isolated on feature branches until reviewed.

## Current implementation

- Native Android app module: Kotlin + Jetpack Compose.
- Bilingual home screen foundation: Arabic / English copy switch.
- Initial Liquid Glass-inspired surfaces with dynamic emerald and icy-blue lighting.
- Floating bottom navigation and a draggable floating assistant entry point.
- GitHub Actions workflow to compile a debug APK and publish it as a workflow artifact.

## Design direction

The visual target is a close Liquid Glass experience inspired by the Exhale reference: translucent layered surfaces, luminous curved edges, dynamic highlights, spring motion and a floating dock. This first screen is a visual foundation, not a claim that advanced backdrop refraction or the complete Exhale shader system has already been implemented. Those effects require dedicated rendering work and device testing.

## Build

The workflow `.github/workflows/build-apk.yml` can be started manually from the Actions tab or runs on pushes to the native foundation branch. It installs Android SDK platform 35 and builds:

```bash
gradle :app:assembleDebug
```

The unsigned debug APK is uploaded as the `mozakra-debug-apk` artifact. This artifact is for testing and is not a signed release for public distribution.

## Planned modules

Source ingestion (PDF, images, text, audio and lecture links), grounded summaries and Ask Your PDF, AI tutor, exam-pattern analysis and practice generation, flashcards, spaced repetition, audio lessons, adaptive planning, progress analytics, offline library, account sync and study groups will be implemented in subsequent stages. Features requiring cloud AI or authentication services will be clearly identified until their backends are configured.
