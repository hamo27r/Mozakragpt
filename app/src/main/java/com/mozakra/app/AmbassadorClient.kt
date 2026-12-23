package com.mozakra.app

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal data class AmbassadorInvite(
    val code: String?,
    val referrals: Int
)

internal object AmbassadorClient {
    private fun functions(context: Context): FirebaseFunctions {
        check(FirebaseApp.getApps(context).isNotEmpty()) { "Firebase is not configured yet." }
        val user = FirebaseAuth.getInstance().currentUser
        check(user != null && !user.isAnonymous) {
            "Create an account or sign in before using ambassador invitations."
        }
        return FirebaseFunctions.getInstance("us-central1")
    }

    suspend fun createOrGet(context: Context): AmbassadorInvite {
        val result = awaitTask(functions(context).getHttpsCallable("createAmbassadorInvite").call(emptyMap<String, Any>()))
        val data = result.data as? Map<*, *> ?: error("Invalid ambassador invite response.")
        return AmbassadorInvite(
            code = data["code"] as? String,
            referrals = (data["referrals"] as? Number)?.toInt() ?: 0
        )
    }

    suspend fun stats(context: Context): AmbassadorInvite {
        val result = awaitTask(functions(context).getHttpsCallable("getAmbassadorInviteStats").call(emptyMap<String, Any>()))
        val data = result.data as? Map<*, *> ?: error("Invalid ambassador stats response.")
        return AmbassadorInvite(
            code = data["code"] as? String,
            referrals = (data["referrals"] as? Number)?.toInt() ?: 0
        )
    }

    suspend fun redeem(context: Context, code: String) {
        val normalized = code.filterNot(Char::isWhitespace).uppercase()
        require(normalized.matches(Regex("[A-F0-9]{10}"))) { "Invitation code must contain 10 letters or numbers." }
        awaitTask(functions(context).getHttpsCallable("redeemAmbassadorInvite").call(mapOf("code" to normalized)))
    }

    private suspend fun <T> awaitTask(task: Task<T>): T =
        suspendCancellableCoroutine { continuation ->
            task.addOnSuccessListener { value ->
                if (continuation.isActive) continuation.resume(value)
            }.addOnFailureListener { error ->
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        }
}
