# Mozakragpt — Native Android

Native Android study companion built with Kotlin and Jetpack Compose, with local study tools and optional Firebase-backed AI/community services.

## Learning features

- Import PDF and text lecture sources, extract text/page markers, and use OCR fallback for scanned pages.
- Local lecture library, notes, source-based quiz tools, flashcards and spaced repetition.
- Study planning, focus timer, study progress, lecture comparison and audio playback.
- Firebase client paths for source-grounded AI tutoring, comprehensive summaries, exam-question generation and past-exam analysis.
- Account flows, private invite-only study groups, shared group notes, activity points/streaks, leaderboard and explicit cloud backup sync.

## Build

Requires JDK 17 and Android SDK 35.

```bash
gradle assembleDebug
```

## Setup and readiness

Cloud AI, accounts, groups and cloud sync require the publisher's Firebase project configuration, enabled authentication providers, App Check, deployed Functions/rules and configured AI secret/model. They are not automatically live from a source build.

See:
- [Backend setup](docs/BACKEND_SETUP.md)
- [Feature status and release gaps](docs/FEATURE_STATUS_AND_RELEASE_GAPS.md)

The app's local study features remain available without cloud setup. Check the release-gaps document and CI status before claiming production readiness or publishing an APK.
