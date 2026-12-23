package com.mozakra.app

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import com.google.android.gms.tasks.Task

internal data class StudyGroupSummary(
    val groupId: String,
    val name: String,
    val description: String,
    val owner: Boolean,
    val memberCount: Int
)

internal data class GroupLeaderboardEntry(\n    val rank: Int,\n    val displayName: String,\n    val points: Int,\n    val streak: Int\n)\n\ninternal data class CreatedStudyGroup(
    val groupId: String,
    val name: String,
    val inviteCode: String,
    val memberCount: Int
)

internal object StudyGroupClient {
    private fun functions(context: Context): FirebaseFunctions {
        check(FirebaseApp.getApps(context).isNotEmpty()) {
            "Study groups are not configured yet. Add the Firebase project configuration first."
        }
        return FirebaseFunctions.getInstance("us-central1")
    }

    private suspend fun ensureSignedIn(context: Context) {
        check(FirebaseApp.getApps(context).isNotEmpty()) {
            "Study groups are not configured yet. Add the Firebase project configuration first."
        }
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser == null) awaitTask(auth.signInAnonymously())
        check(auth.currentUser != null) { "Could not establish a secure study session." }
    }

    suspend fun create(context: Context, name: String, description: String = ""): CreatedStudyGroup {
        require(name.trim().length in 3..60) { "Group name must contain 3 to 60 characters." }
        require(description.length <= 300) { "Group description is too long." }
        ensureSignedIn(context)
        val result = awaitTask(functions(context).getHttpsCallable("createStudyGroup").call(
            mapOf("name" to name.trim(), "description" to description.trim())
        ))
        val data = result.data as? Map<*, *> ?: error("Invalid group response.")
        return CreatedStudyGroup(
            groupId = data["groupId"] as? String ?: error("Missing group ID."),
            name = data["name"] as? String ?: name.trim(),
            inviteCode = data["inviteCode"] as? String ?: error("Missing invite code."),
            memberCount = (data["memberCount"] as? Number)?.toInt() ?: 1
        )
    }

    suspend fun join(context: Context, inviteCode: String): Boolean {
        val normalized = inviteCode.filterNot(Char::isWhitespace).uppercase()
        require(normalized.matches(Regex("[A-F0-9]{12}"))) { "Enter the 12-character invite code." }
        ensureSignedIn(context)
        val result = awaitTask(functions(context).getHttpsCallable("joinStudyGroup").call(
            mapOf("inviteCode" to normalized)
        ))
        val data = result.data as? Map<*, *> ?: error("Invalid join response.")
        return data["joined"] as? Boolean ?: false
    }

    suspend fun list(context: Context): List<StudyGroupSummary> {
        ensureSignedIn(context)
        val result = awaitTask(functions(context).getHttpsCallable("listMyStudyGroups").call(emptyMap<String, Any>()))
        val data = result.data as? Map<*, *> ?: error("Invalid groups response.")
        val rows = data["groups"] as? List<*> ?: emptyList<Any>()
        return rows.mapNotNull { row ->
            val item = row as? Map<*, *> ?: return@mapNotNull null
            val id = item["groupId"] as? String ?: return@mapNotNull null
            StudyGroupSummary(
                groupId = id,
                name = item["name"] as? String ?: "Study group",
                description = item["description"] as? String ?: "",
                owner = item["owner"] as? Boolean ?: false,
                memberCount = (item["memberCount"] as? Number)?.toInt() ?: 1
            )
        }
    }

    suspend fun leave(context: Context, groupId: String) {
        ensureSignedIn(context)
        awaitTask(functions(context).getHttpsCallable("leaveStudyGroup").call(mapOf("groupId" to groupId)))
    }

    suspend fun close(context: Context, groupId: String) {
        ensureSignedIn(context)
        awaitTask(functions(context).getHttpsCallable("closeStudyGroup").call(mapOf("groupId" to groupId)))
    }

    suspend fun recordDailyProgress(context: Context, groupId: String): Pair<Int, Int> {
        ensureSignedIn(context)
        val result = awaitTask(functions(context).getHttpsCallable("recordGroupActivity").call(
            mapOf("groupId" to groupId, "activityType" to "lecture")
        ))
        val data = result.data as? Map<*, *> ?: error("Invalid progress response.")
        val points = (data["points"] as? Number)?.toInt() ?: 0
        val streak = (data["streak"] as? Number)?.toInt() ?: 0
        return points to streak
    }

    suspend fun leaderboard(context: Context, groupId: String): List<GroupLeaderboardEntry> {
        ensureSignedIn(context)
        val result = awaitTask(functions(context).getHttpsCallable("getGroupLeaderboard").call(
            mapOf("groupId" to groupId)
        ))
        val data = result.data as? Map<*, *> ?: error("Invalid leaderboard response.")
        val rows = data["entries"] as? List<*> ?: emptyList<Any>()
        return rows.mapNotNull { row ->
            val item = row as? Map<*, *> ?: return@mapNotNull null
            GroupLeaderboardEntry(
                rank = (item["rank"] as? Number)?.toInt() ?: return@mapNotNull null,
                displayName = item["displayName"] as? String ?: "Student",
                points = (item["points"] as? Number)?.toInt() ?: 0,
                streak = (item["streak"] as? Number)?.toInt() ?: 0
            )
        }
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
