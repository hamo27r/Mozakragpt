package com.mozakra.app

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class ReferralInvite(
    val code: String,
    val referrals: Int,
    val active: Boolean
)

internal object StudyReferralClient {
    suspend fun get(context: Context): ReferralInvite? = call(context, JSONObject().put("action", "get"))
        .optJSONObject("invite")?.toInvite()

    suspend fun create(context: Context): ReferralInvite =
        call(context, JSONObject().put("action", "create"))
            .optJSONObject("invite")?.toInvite()
            ?: throw IllegalStateException("Invalid invite response.")

    suspend fun redeem(context: Context, code: String) {
        val clean = code.trim().uppercase()
        require(clean.matches(Regex("^[A-F0-9]{12}$"))) {
            "Invite code must contain 12 letters or numbers (A–F, 0–9)."
        }
        call(context, JSONObject().put("action", "redeem").put("code", clean))
    }

    private fun JSONObject.toInvite() = ReferralInvite(
        code = optString("code"),
        referrals = optInt("referrals", 0).coerceAtLeast(0),
        active = optBoolean("active", false)
    )

    private suspend fun call(context: Context, payload: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            val token = SupabaseAuthSession.accessToken(context)
            val connection = (URL(
                BuildConfig.SUPABASE_URL.trimEnd('/') + "/functions/v1/ambassador"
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
                val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val response = runCatching { JSONObject(responseText) }.getOrNull()
                if (status !in 200..299) {
                    val message = response?.optString("error")?.takeIf { it.isNotBlank() }
                    throw IllegalStateException(message ?: "Referral request failed (HTTP $status).")
                }
                response ?: throw IllegalStateException("Invalid referral response.")
            } finally {
                connection.disconnect()
            }
        }
}
