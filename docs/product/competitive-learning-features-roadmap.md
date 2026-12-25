# Mozakragpt Differentiation Roadmap

This document defines differentiating learning features beyond common AI summaries, flashcards, quizzes, and study plans. Build incrementally on the existing college-focused app; do not start K-12 or international expansion in this phase.

## Principles
- Make learning outcomes measurable, not just content generation.
- Ground academic answers in student-provided or approved sources when possible; show source/page and disclose when an answer is general knowledge.
- Prefer small, testable releases and reuse current app/backend systems.
- Protect student uploads and performance data; share only with explicit user choice.
- Never present AI predictions as guaranteed exam questions or grades.

## Candidate differentiators

### 1. Knowledge Gap Radar (highest priority)
Track performance by course, topic, subtopic, and misconception across quizzes and practice sessions. Distinguish:
- not studied yet
- attempted but uncertain
- repeated misconception
- mastered with recent evidence
Use confidence-aware estimates and show the evidence behind each recommendation. Avoid labeling a student permanently or inferring ability from one test.

### 2. Question-to-Source Recovery
For a missed question, identify the concept and link to the relevant uploaded/approved lecture page or section when reliable mapping exists. Offer a concise explanation and a fresh transfer question. If the source mapping is uncertain, disclose it rather than fabricate page references.

### 3. Adaptive Recovery Plan
Recalculate a realistic study plan based on exam date, available study time, missed sessions, topic mastery, and review needs. Let the student edit constraints and keep reminders opt-in.

### 4. Source-Grounded Tutor
Answer from selected course sources first, cite file/page/section when available, flag conflicts between materials, and separate source-backed statements from general knowledge. Provide a report/correction flow for questionable answers.

### 5. Oral Exam / Viva Practice
Conversational practice with follow-up questions, rubric-based feedback, and user-visible transcript. Keep feedback formative and explain scoring criteria; do not claim to reproduce a specific professor's exam.

### 6. Offline Study Pack
Allow users to explicitly download approved or their own materials, flashcards, quizzes, and study progress for offline access. Sync safely when online; disclose which AI features need a connection.

### 7. Verified Community Question Bank
Student-contributed questions tagged by institution, program, year, subject, lecture/topic, difficulty, and source. Queue submissions for review; support corrections, duplicates, report handling, contributor credit, and quality signals. Never publish unreviewed material as official.

## Suggested implementation order
1. Knowledge Gap Radar data model and insight rules using existing quiz/attempt history.
2. Question-to-source recovery, using source metadata and cautious confidence handling.
3. Source-grounded tutor citations and answer feedback.
4. Adaptive plan integration with existing study plans.
5. Verified community question bank and contribution moderation.
6. Offline packs.
7. Oral exam practice after voice/transcription reliability and privacy UX are verified.

## Success metrics
- Weekly active learners and 7/30-day retention
- Study sessions completed and topic mastery improvement
- Percentage of AI answers with verifiable source references
- Resource approval rate, correction/report rate, duplicate rate
- Offline pack usage and sync failure rate
- User-reported helpfulness, with opt-out and privacy controls

## Explicitly deferred
- Primary/preparatory/secondary school curriculum expansion
- International institution/curriculum rollout
- Full Web and iOS clients (prepare shared architecture, but do not divert the current Android college completion)
