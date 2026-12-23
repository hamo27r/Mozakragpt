package com.mozakra.app

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

internal object StudyGroupClient {
    suspend fun create(context: Context, name: String, description: String = ""): CreatedStudyGroup {
        val cleanName = name.trim()
        val cleanDescription = description.trim()
        require(cleanName.length in 3..60) { "Group name must contain 3 to 60 characters." }
        require(cleanDescription.length <= 300) { "Group description is too long." }
        val result = call(
            context,
            JSONObject()
                .put("action", "create")
                .put("name", cleanName)
                .put("description", cleanDescription)
        )
        return CreatedStudyGroup(
            groupId = result.optString("groupId").takeIf { it.isNotBlank() }
                ?: error("Missing group ID."),
            name = result.optString("name", cleanName),
            inviteCode = result.optString("inviteCode").takeIf { it.isNotBlank() }
                ?: error("Missing invite code."),
            memberCount = result.optInt("memberCount", 1)
        )
    }

    suspend fun join(context: Context, inviteCode: String): Boolean {
        val normalized = inviteCode.filterNot(Char::isWhitespace).uppercase()
        require(normalized.matches(Regex("[A-F0-9]{12}"))) {
            "Enter the 12-character invite code."
        }
        return call(
            context,
            JSONObject().put("action", "join").put("inviteCode", normalized)
        ).optBoolean("joined", false)
    }

    suspend fun list(context: Context): List<StudyGroupSummary> {
        val rows = call(context, JSONObject().put("action", "list")).optJSONArray("groups")
            ?: return emptyList()
        return (0 until rows.length()).mapNotNull { index ->
            val item = rows.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("groupId").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            StudyGroupSummary(
                groupId = id,
                name = item.optString("name", "Study group"),
                description = item.optString("description", ""),
                owner = item.optBoolean("owner", false),
                memberCount = item.optInt("memberCount", 1)
            )
        }
    }

    suspend fun leave(context: Context, groupId: String) {
        requireValidGroupId(groupId)
        call(context, JSONObject().put("action", "leave").put("groupId", groupId))
    }

    suspend fun close(context: Context, groupId: String) {
        requireValidGroupId(groupId)
        call(context, JSONObject().put("action", "close").put("groupId", groupId))
    }

    private fun requireValidGroupId(groupId: String) {
        require(groupId.matches(
            Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}")
        )) { "Invalid study group." }
    }

    private suspend fun call(context: Context, payload: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            val token = SupabaseAuthSession.accessToken(context)
            val connection = (URL(
                BuildConfig.SUPABASE_URL.trimEnd('/') + "/functions/v1/study-groups"
            ).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }
            try {
                connection.outputStream.use {
                    it.write(payload.toString().toByteArray(Charsets.UTF_8))
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val response = runCatching { JSONObject(responseText) }.getOrNull()
                if (status !in 200..299) {
                    val message = response?.optString("error")?.takeIf { it.isNotBlank() }
                    val fallback = when (status) {
                        401 -> "جلسة الدخول انتهت. حاول مرة أخرى."
                        403 -> "ليس لديك صلاحية لتنفيذ هذا الإجراء."
                        404 -> "المجموعة غير موجودة أو كود الدعوة غير صحيح."
                        409 -> "تعذر تنفيذ العملية؛ راجع حالة المجموعة."
                        429 -> "وصلت للحد المسموح للمجموعات أو الطلبات."
                        else -> "تعذر الاتصال بخدمة مجموعات المذاكرة (HTTP $status)."
                    }
                    throw IllegalStateException(message ?: fallback)
                }
                response ?: error("Invalid study-group response.")
            } finally {
                connection.disconnect()
            }
        }
}
