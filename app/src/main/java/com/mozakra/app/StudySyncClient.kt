package com.mozakra.app

import android.content.Context
import org.json.JSONObject

internal object StudySyncClient {
    private const val MAX_CLOUD_BACKUP_BYTES = 5 * 1024 * 1024

    suspend fun push(context: Context, backupJson: String): String {
        val bytes = backupJson.toByteArray(Charsets.UTF_8)
        require(bytes.size in 2..MAX_CLOUD_BACKUP_BYTES) {
            "حجم النسخة السحابية أكبر من 5 ميجابايت. صدّر نسخة محلية كاملة إذا أردت حفظ مكتبة المحاضرات الكبيرة."
        }
        val payload = JSONObject(backupJson)
        val response = SupabaseFunctionClient.post(
            context,
            "study-sync",
            JSONObject().put("action", "push").put("payload", payload)
        )
        return response.optString("updatedAt")
    }

    suspend fun pull(context: Context): String? {
        val response = SupabaseFunctionClient.post(
            context,
            "study-sync",
            JSONObject().put("action", "pull")
        )
        if (!response.optBoolean("found", false)) return null
        val payload = response.optJSONObject("payload")
            ?: throw IllegalStateException("النسخة السحابية غير صالحة.")
        return payload.toString()
    }

    suspend fun delete(context: Context) {
        SupabaseFunctionClient.post(
            context,
            "study-sync",
            JSONObject().put("action", "delete")
        )
    }
}
