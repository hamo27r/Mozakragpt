package com.mozakra.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class StudyGroupSummary(
    val groupId: String,
    val name: String,
    val description: String,
    val owner: Boolean,
    val memberCount: Int
)

internal data class CreatedStudyGroup(
    val groupId: String,
    val name: String,
    val inviteCode: String,
    val memberCount: Int
)

internal data class StudyGroupPost(
    val postId: String,
    val body: String,
    val postType: String,
    val authorName: String,
    val createdAt: String
)

internal data class StudyGroupLeaderboardEntry(
    val userId: String,
    val displayName: String,
    val points: Int,
    val streak: Int,
    val lastActivityDay: String?
)

internal object StudyGroupClient {
    private suspend fun call(
        context: Context,
        action: String,
        values: JSONObject = JSONObject()
    ): JSONObject {
        val payload = JSONObject().put("action", action)
        val keys = values.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            payload.put(key, values.get(key))
        }
        return SupabaseFunctionClient.post(context, "study-groups", payload)
    }

    suspend fun create(
        context: Context,
        name: String,
        description: String = ""
    ): CreatedStudyGroup {
        require(name.trim().length in 3..60) { "Group name must contain 3 to 60 characters." }
        require(description.length <= 300) { "Group description is too long." }
        val data = call(
            context,
            "create",
            JSONObject().put("name", name.trim()).put("description", description.trim())
        )
        return CreatedStudyGroup(
            groupId = data.optString("groupId").takeIf { it.isNotBlank() }
                ?: error("Missing group ID."),
            name = data.optString("name", name.trim()),
            inviteCode = data.optString("inviteCode").takeIf { it.isNotBlank() }
                ?: error("Missing invite code."),
            memberCount = data.optInt("memberCount", 1)
        )
    }

    suspend fun join(context: Context, inviteCode: String): Boolean {
        val normalized = inviteCode.filterNot(Char::isWhitespace).uppercase()
        require(normalized.matches(Regex("[A-F0-9]{12}"))) {
            "Enter the 12-character invite code."
        }
        val data = call(context, "join", JSONObject().put("inviteCode", normalized))
        return data.optBoolean("joined", false)
    }

    suspend fun list(context: Context): List<StudyGroupSummary> {
        val rows = call(context, "list").optJSONArray("groups") ?: JSONArray()
        return buildList {
            for (index in 0 until rows.length()) {
                val item = rows.optJSONObject(index) ?: continue
                val id = item.optString("groupId").takeIf { it.isNotBlank() } ?: continue
                add(
                    StudyGroupSummary(
                        groupId = id,
                        name = item.optString("name", "Study group"),
                        description = item.optString("description"),
                        owner = item.optBoolean("owner", false),
                        memberCount = item.optInt("memberCount", 1)
                    )
                )
            }
        }
    }

    suspend fun leave(context: Context, groupId: String) {
        call(context, "leave", JSONObject().put("groupId", groupId))
    }

    suspend fun close(context: Context, groupId: String) {
        call(context, "close", JSONObject().put("groupId", groupId))
    }

    suspend fun posts(context: Context, groupId: String): List<StudyGroupPost> {
        val rows = call(context, "posts_list", JSONObject().put("groupId", groupId))
            .optJSONArray("posts") ?: JSONArray()
        return buildList {
            for (index in 0 until rows.length()) {
                val item = rows.optJSONObject(index) ?: continue
                val id = item.optString("postId").takeIf { it.isNotBlank() } ?: continue
                add(
                    StudyGroupPost(
                        postId = id,
                        body = item.optString("body"),
                        postType = item.optString("postType", "note"),
                        authorName = item.optString("authorName", "Student"),
                        createdAt = item.optString("createdAt")
                    )
                )
            }
        }
    }

    suspend fun createPost(
        context: Context,
        groupId: String,
        body: String,
        announcement: Boolean = false
    ) {
        require(body.trim().length in 1..4000) { "Post must contain 1 to 4,000 characters." }
        call(
            context,
            "posts_create",
            JSONObject()
                .put("groupId", groupId)
                .put("body", body.trim())
                .put("postType", if (announcement) "announcement" else "note")
        )
    }

    suspend fun reportPost(
        context: Context,
        postId: String,
        reason: String,
        details: String = ""
    ) {
        require(reason in setOf("spam", "harassment", "unsafe", "misinformation", "other")) {
            "Choose a valid report reason."
        }
        require(details.length <= 500) { "Report details must be 500 characters or fewer." }
        call(
            context,
            "posts_report",
            JSONObject().put("postId", postId).put("reason", reason).put("details", details)
        )
    }

    suspend fun recordActivity(context: Context, groupId: String, activityType: String) {
        require(activityType in setOf("quiz", "flashcard", "focus", "note", "planner", "lecture")) {
            "Unsupported study activity."
        }
        call(
            context,
            "activity_record",
            JSONObject().put("groupId", groupId).put("activityType", activityType)
        )
    }

    suspend fun leaderboard(
        context: Context,
        groupId: String
    ): List<StudyGroupLeaderboardEntry> {
        val rows = call(context, "leaderboard", JSONObject().put("groupId", groupId))
            .optJSONArray("leaderboard") ?: JSONArray()
        return buildList {
            for (index in 0 until rows.length()) {
                val item = rows.optJSONObject(index) ?: continue
                val id = item.optString("userId").takeIf { it.isNotBlank() } ?: continue
                add(
                    StudyGroupLeaderboardEntry(
                        userId = id,
                        displayName = item.optString("displayName", "Student"),
                        points = item.optInt("points"),
                        streak = item.optInt("streak"),
                        lastActivityDay = item.optString("lastActivityDay").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }
}
