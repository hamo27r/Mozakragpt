# Mozakragpt — Native Android

Mozakragpt is a native Android study companion built with Kotlin and Jetpack Compose. The interface uses a dark, animated Liquid Glass-inspired design.

## Implemented application capabilities

- Arabic and English interface with Home, Library, Progress, Settings, and account screens.
- Study assistant workflows for tutoring, summaries, question generation, exam-style analysis, audio-lesson scripts, and study plans.
- Study-document ingestion for supported PDF, text, Word, PowerPoint, and image sources, including OCR for scanned pages.
- Saved lecture library, Ask Your PDF, lecture comparison, notes, and source-based quiz/flashcard generation.
- Flashcard review with spaced-repetition scheduling, quiz performance tracking, topic statistics, and study activity analytics.
- Focus timer, study planner, and local study reminders.
- Study groups, group posts, group progress/leaderboard support, and private post reporting.
- Supabase anonymous sessions, email/password account linking and sign-in, password-reset email requests, confirmed device sign-out, profile management, and referral codes.
- Manual cloud backup/restore through Supabase and local JSON backup export/import.
- Local preferences, study data, and selected lecture-library content persist between launches.

## Backend and security

- Supabase Edge Functions provide authenticated AI study, profile, study-group, cloud-sync, and referral operations.
- Server-only data is protected with Row Level Security and server-side authorization checks.
- The Android app contains only the Supabase publishable key. OpenAI and service-role secrets remain server-side.
- AI requests use server-side rate limiting. Study source text is not intentionally written to application logs.
- Password and session handling uses Supabase Auth and an Android Keystore-backed encrypted session store.

See the `docs/` directory for backend setup, account linking, cloud sync, release signing, and review details.

## Build

Requires JDK 17, Android SDK 35, and Gradle 8.11.1.

```bash
gradle --no-daemon assembleDebug
```

GitHub Actions runs Android unit tests, lint, and a debug APK build. A successful CI run uploads the APK as the `mozakra-debug-apk` artifact.

## Current limitations / next milestones

- Cloud backup is manual (not continuous background sync) and limited to 5 MiB per snapshot.
- Local backup stores extracted lecture text, not original source PDF/Word/PowerPoint files.
- Password reset sends a Supabase recovery email; the app still relies on the configured Supabase recovery destination to complete the reset.
- OAuth providers, account deletion, in-app support, moderation dashboard, and advanced community features remain follow-up work.
- A production release APK requires a persistent release signing key supplied securely through the build environment; never commit the keystore or passwords.
