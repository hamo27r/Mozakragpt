# Mozakra secure backend setup

This repository now contains a Firebase Cloud Functions (2nd gen) backend scaffold for source-grounded AI study assistance. It is deliberately not enabled in the Android client yet because this repository does not contain a Firebase project configuration or an authenticated client setup.

## What the callable does

The `studyAssistant` callable supports:
- `tutor`: answer a question using only supplied lecture text.
- `summary`: create a structured study summary from supplied lecture text.
- `questions`: generate five source-grounded MCQs.

Security controls:
- Firebase Authentication is required.
- Firebase App Check enforcement is enabled.
- The OpenAI key is a Firebase Secret Manager secret, never an Android resource or repository value.
- The model name is a Firebase parameter named `OPENAI_MODEL`.
- Each user is limited to 15 requests per UTC day and one request per 8 seconds.
- Input lengths and task types are validated; provider output is capped.
- Lecture text and questions are not written to Firestore or application logs.
- OpenAI Responses API storage is disabled with `store: false`.

The source text is still sent to the configured AI provider to generate an answer. Do not send material unless you have permission to use it with that provider.

## Required project setup

1. Create or select a Firebase project owned by the app publisher.
2. Enable Authentication, Cloud Functions, Firestore, App Check, and billing as required by Firebase.
3. Register the Android application with package ID `com.mozakra.app`.
4. Configure an appropriate sign-in provider and Play Integrity App Check provider.
5. Download the Android `google-services.json` for that exact package and place it at `app/google-services.json`. Do not commit private service-account credentials.
6. From the repository root, select the Firebase project with `firebase use --add`.
7. Install backend dependencies with `npm --prefix functions install`.
8. Set the provider key using Firebase Secret Manager: `firebase functions:secrets:set OPENAI_API_KEY`.
9. Set the model parameter when prompted for `OPENAI_MODEL`; use a model enabled for the project's provider account.
10. Build the backend with `npm --prefix functions test`, then deploy with `firebase deploy --only functions,firestore:rules`.

## Important current limitation

The Android app does not call this function yet. Do not deploy and assume the in-app tutor is live: Firebase project registration, Android Firebase SDK initialization, Authentication, App Check attestation, and the client repository/UI integration are still required. The default Firestore rules deny all client access; this is intentional until group membership and user-data rules are designed and tested.

## Next backend milestones

- Integrate Firebase Auth and App Check in the Android application after the project config is supplied.
- Connect Ask Your PDF, summary, and question generation to `studyAssistant`, retaining the offline fallback.
- Add Firestore membership-based rules and transactions for study groups, invites, progress sharing, and leaderboards.
- Add deletion/export controls and a clear privacy notice before enabling cloud storage.
