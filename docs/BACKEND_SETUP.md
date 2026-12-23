# Mozakra secure backend setup

This repository contains a Firebase Cloud Functions (2nd gen) backend for source-grounded AI study assistance, invite-only study groups, private group leaderboards, a member-only text study board, and authenticated study-data sync. Android clients are wired to these services, but cloud functionality stays disabled until the app publisher supplies the real Firebase project configuration and deploys the backend.

## What the callable does

The `studyAssistant` callable supports:
- `tutor`: answer a question using only supplied lecture text.
- `summary`: create a structured study summary from supplied lecture text.
- `questions`: generate five source-grounded MCQs.\n- `exam_analysis`: analyze past-exam topic patterns, question formats, difficulty, and distractors with source page references.

Security controls:
- Firebase Authentication is required.
- Firebase App Check enforcement is enabled.
- The OpenAI key is a Firebase Secret Manager secret, never an Android resource or repository value.
- The model name is a Firebase parameter named `OPENAI_MODEL`.
- Each user is limited to 15 requests per UTC day and one request per 8 seconds.
- Input lengths and task types are validated (up to 50,000 source characters); provider output is capped, with a larger budget for comprehensive summaries.
- Lecture text and questions are not written to Firestore or application logs.
- OpenAI Responses API storage is disabled with `store: false`.

The source text is still sent to the configured AI provider to generate an answer. Do not send material unless you have permission to use it with that provider.

## Required project setup

1. Create or select a Firebase project owned by the app publisher.
2. Enable Authentication, Cloud Functions, Firestore, App Check, and billing as required by Firebase.
3. Register the Android application with package ID `com.mozakra.app`.
4. Enable **Email/Password** and **Anonymous** sign-in providers. Anonymous sessions support limited study-group/AI access; students can upgrade an anonymous session by linking an email/password account. Register Play Integrity as the production App Check provider. For local debug builds, register the App Check debug token printed by the app in Firebase Console.
5. Download the Android `google-services.json` for that exact package and place it at `app/google-services.json`. Do not commit private service-account credentials.
6. From the repository root, select the Firebase project with `firebase use --add`.
7. Install backend dependencies with `npm --prefix functions install`.
8. Set the provider key using Firebase Secret Manager: `firebase functions:secrets:set OPENAI_API_KEY`.
9. Set the model parameter when prompted for `OPENAI_MODEL`; use a model enabled for the project's provider account.
10. Build the backend with `npm --prefix functions test`, then deploy with `firebase deploy --only functions,firestore:rules`.
11. The Android build applies the Google Services Gradle plugin only when `app/google-services.json` exists. Add the config file for package `com.mozakra.app`, rebuild, and verify that Firebase initializes. The app then installs App Check (debug provider in debug builds; Play Integrity in release builds).
12. The Ask Your PDF screen calls `studyAssistant` for tutor answers, AI summaries, and five source-grounded MCQs. The Study Community screen calls invite-only group endpoints, private progress/leaderboard endpoints, and member-only text posts/owner announcements. The account screen supports email/password registration, sign-in, password reset, and explicit cloud upload/restore through `saveStudyData`, `loadStudyData`, and `deleteStudyData`. These require Firebase setup and deployed Functions; the UI reports setup/service errors rather than pretending cloud operations succeeded.

## Important current limitation

Cloud client calls are wired into Ask Your PDF, Study Community, account registration, and explicit study-data sync, but remain unavailable until Firebase project registration, `google-services.json`, Email/Password and Anonymous Authentication, App Check attestation, and deployed Functions are configured. Do not assume merging code alone makes cloud AI or groups operational. The default Firestore rules deny all client access; callable Functions use the Admin SDK and enforce authentication/App Check. Group study posts are limited to 2,000 characters, reject external links, are visible only to active members, and can be removed by their author or group owner; the app does not expose public student profiles or direct messages. Cloud sync is limited to allowlisted app preferences and a strict 180 KB payload; extracted lecture-library text and original source files remain on-device. Local JSON backup includes extracted lecture text but not original PDFs/images.

## Remaining release milestones

- Supply the publisher-owned Firebase project file, enable the documented providers, set the OpenAI secret/model, and deploy Cloud Functions.
- Verify App Check and end-to-end account, AI, group, post, leaderboard, and cloud restore/delete flows on real Android devices.
- Review final privacy disclosures and data-retention expectations before public release.
