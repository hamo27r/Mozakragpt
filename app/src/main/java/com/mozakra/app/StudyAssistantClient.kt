package com.mozakra.app

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import com.google.android.gms.tasks.Task

internal enum class StudyAssistantTask(val wireValue: String) {
    TUTOR("tutor"),
    SUMMARY("summary"),
    QUESTIONS("questions"),
    EXAM_ANALYSIS("exam_analysis")
}

internal data class StudyAssistantResponse(val answer: String)

internal object StudyAssistantClient {
    /**
     * Calls the authenticated, App Check protected studyAssistant callable.
     * The UI reports a setup or service error when cloud AI is unavailable;
     * separate offline study tools remain available.
     */
    suspend fun run(
        context: Context,
        task: StudyAssistantTask,
        sourceText: String,
        language: String,
        question: String? = null
    ): StudyAssistantResponse {
        require(language == "ar" || language == "en") { "Choose Arabic or English." }
        require(sourceText.trim().length in 40..30_000) {
            "The lecture source must contain between 40 and 30,000 characters."
        }
        if (task == StudyAssistantTask.TUTOR) {
            require(!question.isNullOrBlank() && question.length <= 4_000) {
                "Enter a question of up to 4,000 characters."
            }
        }
        check(FirebaseApp.getApps(context).isNotEmpty()) {
            "Cloud AI is not configured yet. Add the Firebase project configuration first."
        }

        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser == null) {
            awaitTask(auth.signInAnonymously())
        }
        check(auth.currentUser != null) { "Could not establish a study session. Try again." }

        val payload = hashMapOf<String, Any>(
            "task" to task.wireValue,
            "language" to language,
            "sourceText" to sourceText.trim()
        )
        if (!question.isNullOrBlank()) payload["question"] = question.trim()

        val result = awaitTask(
            FirebaseFunctions.getInstance("us-central1")
                .getHttpsCallable("studyAssistant")
                .call(payload)
        )
        val data = result.data as? Map<*, *>
        val answer = data?.get("answer") as? String
        check(!answer.isNullOrBlank()) { "The study assistant returned an empty answer." }
        return StudyAssistantResponse(answer.trim())
    }

    private suspend fun <T> awaitTask(task: Task<T>): T =
        suspendCancellableCoroutine { continuation ->
            task.addOnSuccessListener { value ->
                if (continuation.isActive) continuation.resume(value)
            }.addOnFailureListener { error ->
                if (continuation.isActive) continuation.resumeWithException(error)
            }
            continuation.invokeOnCancellation {
                // Firebase Tasks cannot always be cancelled once sent. The
                // result is ignored when the calling screen is no longer active.
            }
        }
}
