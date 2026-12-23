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

internal data class GroupLeaderboardEntry(
    val rank: Int,
    val displayName: String,
    val points: Int,
    val streak: Int
)

internal data class GroupStudyPost(
    val postId: String,
    val title: String,
    val body: String,
    val kind: String,
    val authorLabel: String,
    val own: Boolean,
    val createdAt: Long
)

internal data class CreatedStudyGroup(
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

    suspend fun createPost(
        context: Context,
        groupId: String,
        title: String,
        body: String,
        kind: String = "note"
    ): String {
        require(title.trim().length in 3..100) { "Post title must contain 3 to 100 characters." }
        require(body.trim().length in 1..2_000) { "Post text must contain 1 to 2,000 characters." }
        require(!Regex("https?://", RegexOption.IGNORE_CASE).containsMatchIn(body)) {
            "External links are not allowed in group posts."
        }
        ensureSignedIn(context)
        val result = awaitTask(functions(context).getHttpsCallable("createGroupPost").call(
            mapOf("groupId" to groupId, "title" to title.trim(), "body" to body.trim(), "kind" to kind)
        ))
        val data = result.data as? Map<*, *> ?: error("Invalid post response.")
        return data["postId"] as? String ?: error("Missing post ID.")
    }

    suspend fun posts(context: Context, groupId: String): List<GroupStudyPost> {
        ensureSignedIn(context)
        val result = awaitTask(functions(context).getHttpsCallable("listGroupPosts").call(
            mapOf("groupId" to groupId)
        ))
        val data = result.data as? Map<*, *> ?: error("Invalid group posts response.")
        val rows = data["posts"] as? List<*> ?: emptyList<Any>()
        return rows.mapNotNull { row ->
            val item = row as? Map<*, *> ?: return@mapNotNull null
            GroupStudyPost(
                postId = item["postId"] as? String ?: return@mapNotNull null,
                title = item["title"] as? String ?: "",
                body = item["body"] as? String ?: "",
                kind = item["kind"] as? String ?: "note",
                authorLabel = item["authorLabel"] as? String ?: "Member",
                own = item["own"] as? Boolean ?: false,
                createdAt = (item["createdAt"] as? Number)?.toLong() ?: 0L
            )
        }
    }

    suspend fun deletePost(context: Context, groupId: String, postId: String) {
        ensureSignedIn(context)
        awaitTask(functions(context).getHttpsCallable("deleteGroupPost").call(
            mapOf("groupId" to groupId, "postId" to postId)
        ))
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
