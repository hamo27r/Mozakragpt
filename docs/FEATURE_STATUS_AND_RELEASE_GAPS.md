# Mozakragpt feature status and release gaps

This document describes the repository implementation as of the current integration branch. It separates local/offline capabilities from features that depend on publisher configuration or still need real-device verification.

## Available locally in the Android client

- Native Kotlin / Jetpack Compose app with Arabic and English labels and a Liquid Glass-inspired visual layer.
- PDF and text lecture import, text extraction, page markers, OCR fallback for scanned pages (Arabic model may require a first-run download), and a local extracted-text lecture library.
- Offline source-based quiz generation, flashcards and spaced-repetition review, study planning, lecture comparison, notes, focus timer, study progress and backup/restore utilities.
- Full-lecture text-to-speech/audio playback controls.
- Local study assistant screen and tools navigation.

Offline-generated questions, summaries, lexical lecture comparisons, and planning are not equivalent to cloud AI or semantic analysis. UI copy should keep this distinction clear.

## Client code present; publisher setup required

- Firebase email/password registration, sign-in, password reset and sign-out.
- Authenticated study assistant callable for source-grounded tutoring, comprehensive summaries, MCQs, and past-exam topic/difficulty/style analysis.
- Private invite-code study groups, group posts/announcements, points/streak activity and group leaderboard.
- Explicit cloud upload, restore and deletion of allowlisted app study preferences.
- Optional ambassador referral code and aggregate referral count.

These functions are **not live merely because the Android code is merged**. They require the publisher's Firebase project, matching `google-services.json`, enabled auth providers, App Check configuration, deployed Functions/Firestore rules, and a configured AI provider secret/model. See [BACKEND_SETUP.md](BACKEND_SETUP.md).

## Data boundaries

- Cloud sync is a limited allowlisted preferences snapshot with a strict payload cap; it is not a complete device clone.
- Extracted lecture text and original PDFs/images remain on device; local JSON backup can include extracted text, but not original source files. The backup format has a 25 MB overall file cap and a 20 MB extracted-library text cap.
- The AI request sends imported source text to the configured provider. User-facing privacy disclosures must state this clearly.
- Group/community features are private and invite-only; do not advertise a public social network, direct messaging, or a public student directory unless those are implemented and tested.

## Release gates still required

1. Android CI must finish successfully for the exact candidate commit; backend unit tests alone are not an Android build pass.
2. Supply Firebase project configuration and secrets securely; deploy functions and rules; verify App Check and auth.
3. Run real-device end-to-end tests for import/OCR, AI tutor/summary/questions/exam analysis, accounts, groups, posting, leaderboard, cloud restore/delete, backup restore, audio, reminders, and accessibility/RTL.
4. Verify crash-free launch, permission handling, network/offline/error states, large lecture behavior, and data migration.
5. Review privacy disclosures, source/license notices, and release signing.
6. Do not publish a release APK or claim production-ready cloud features before these gates are met.

## Future release signing

Keep application ID `com.mozakra.app` stable, increment `versionCode`, and use the same private release keystore for future in-place updates. Store signing materials only in secure CI secrets, never in the repository or chat.
