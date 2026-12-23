package com.mozakra.app

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class StudyProfile(
    val displayName: String,
    val isAnonymous: Boolean
)

internal object StudyProfileClient {
    suspend fun get(context: Context): StudyProfile = call(context, JSONObject().put("action", "get"))
        .let { response ->
            val profile = response.optJSONObject("profile")
            StudyProfile(
                displayName = profile?.optString("display_name", "Student")?.ifBlank { "Student" } ?: "Student",
                isAnonymous = response.optBoolean("isAnonymous", true)
            )
        }

    suspend fun update(context: Context, displayName: String): StudyProfile {
        val cleanName = displayName.trim()
        require(cleanName.length in 1..60) { "Display name must contain 1 to 60 characters." }
        val response = call(
            context,
            JSONObject().put("action", "update").put("displayName", cleanName)
        )
        val profile = response.optJSONObject("profile")
            ?: throw IllegalStateException("Invalid profile response.")
        return StudyProfile(
            displayName = profile.optString("display_name", cleanName),
            isAnonymous = response.optBoolean("isAnonymous", true)
        )
    }

    private suspend fun call(context: Context, payload: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            val token = SupabaseAuthSession.accessToken(context)
            val connection = (URL(
                BuildConfig.SUPABASE_URL.trimEnd('/') + "/functions/v1/user-profile"
            ).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }
            try {
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val response = runCatching { JSONObject(text) }.getOrNull()
                if (status !in 200..299) {
                    val message = response?.optString("error")?.takeIf { it.isNotBlank() }
                    throw IllegalStateException(message ?: "Profile request failed (HTTP $status).")
                }
                response ?: throw IllegalStateException("Invalid profile response.")
            } finally {
                connection.disconnect()
            }
        }
}
