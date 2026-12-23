package com.mozakra.app

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal data class AccountStatus(
    val email: String?,
    val isAnonymous: Boolean
)

internal object AccountClient {
    private fun auth(context: Context): FirebaseAuth {
        check(FirebaseApp.getApps(context).isNotEmpty()) {
            "Firebase is not configured yet. Add the publisher's Firebase project file first."
        }
        return FirebaseAuth.getInstance()
    }

    fun isConfigured(context: Context): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    fun status(context: Context): AccountStatus? =
        if (!isConfigured(context)) null
        else FirebaseAuth.getInstance().currentUser?.let { AccountStatus(it.email, it.isAnonymous) }

    suspend fun createAccount(context: Context, email: String, password: String) {
        require(email.trim().length <= 254 && android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            "Enter a valid email address."
        }
        require(password.length >= 8 && password.length <= 128) {
            "Password must contain between 8 and 128 characters."
        }
        val firebaseAuth = auth(context)
        val current = firebaseAuth.currentUser
        if (current?.isAnonymous == true) {
            awaitTask(current.linkWithCredential(EmailAuthProvider.getCredential(email.trim(), password)))
        } else {
            awaitTask(firebaseAuth.createUserWithEmailAndPassword(email.trim(), password))
        }
    }

    suspend fun signIn(context: Context, email: String, password: String) {
        require(android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            "Enter a valid email address."
        }
        require(password.isNotEmpty()) { "Enter your password." }
        awaitTask(auth(context).signInWithEmailAndPassword(email.trim(), password))
    }

    fun signOut(context: Context) {
        auth(context).signOut()
    }

    suspend fun sendPasswordReset(context: Context, email: String) {
        require(android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            "Enter a valid email address."
        }
        awaitTask(auth(context).sendPasswordResetEmail(email.trim()))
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
