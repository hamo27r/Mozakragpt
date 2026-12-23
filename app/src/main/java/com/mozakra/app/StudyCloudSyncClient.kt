package com.mozakra.app

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class CloudBackupInfo(
    val updatedAt: String
)

internal object StudyCloudSyncClient {
    private const val MAX_CLOUD_BACKUP_BYTES = 5 * 1024 * 1024

    suspend fun push(context: Context): CloudBackupInfo = withContext(Dispatchers.IO) {
        val stores = LocalBackupCodec.allowedStores.associateWith { name ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE).all
        }
        val backup = LocalBackupCodec.encode(
            stores,
            LocalLectureLibrary.exportForBackup(context)
        )
        val payload = JSONObject(backup)
        require(backup.toByteArray(Charsets.UTF_8).size <= MAX_CLOUD_BACKUP_BYTES) {
            "النسخة أكبر من حد المزامنة السحابية (5 ميجابايت). استخدم التصدير المحلي للنسخ الأكبر."
        }
        val response = request(context, JSONObject().put("action", "push").put("payload", payload))
        CloudBackupInfo(response.optString("updatedAt"))
    }

    suspend fun pull(context: Context): LocalBackupSnapshot? = withContext(Dispatchers.IO) {
        val response = request(context, JSONObject().put("action", "pull"))
        if (!response.optBoolean("found", false)) return@withContext null
        val payload = response.optJSONObject("payload")
            ?: throw IllegalStateException("Cloud backup data is invalid.")
        val encoded = payload.toString()
        require(encoded.toByteArray(Charsets.UTF_8).size <= MAX_CLOUD_BACKUP_BYTES) {
            "Cloud backup exceeds the supported size."
        }
        LocalBackupCodec.decode(encoded)
    }

    suspend fun delete(context: Context) = withContext(Dispatchers.IO) {
        request(context, JSONObject().put("action", "delete"))
    }

    fun restore(context: Context, snapshot: LocalBackupSnapshot) {
        val previousStores = snapshot.stores.keys.associateWith { name ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE).all
        }
        val previousLibrary = if (snapshot.lectureLibrary != null) {
            LocalLectureLibrary.exportForBackup(context)
        } else null

        try {
            snapshot.stores.forEach { (name, values) ->
                val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
                values.forEach { (key, value) ->
                    when (value) {
                        is String -> editor.putString(key, value)
                        is Boolean -> editor.putBoolean(key, value)
                        is Int -> editor.putInt(key, value)
                        is Long -> editor.putLong(key, value)
                        is Float -> editor.putFloat(key, value)
                        is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                        else -> throw IllegalArgumentException("Unsupported backup value.")
                    }
                }
                check(editor.commit()) { "Could not restore local preferences." }
            }
            snapshot.lectureLibrary?.let { LocalLectureLibrary.restoreFromBackup(context, it) }
            val reminderPrefs = context.getSharedPreferences(StudyReminderAlarm.PREFS, Context.MODE_PRIVATE)
            if (reminderPrefs.getBoolean("enabled", false)) StudyReminderAlarm.scheduleNext(context)
            else StudyReminderAlarm.cancel(context)
        } catch (error: Throwable) {
            previousStores.forEach { (name, values) ->
                val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
                values.forEach { (key, value) ->
                    when (value) {
                        is String -> editor.putString(key, value)
                        is Boolean -> editor.putBoolean(key, value)
                        is Int -> editor.putInt(key, value)
                        is Long -> editor.putLong(key, value)
                        is Float -> editor.putFloat(key, value)
                        is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                    }
                }
                editor.commit()
            }
            previousLibrary?.let { runCatching { LocalLectureLibrary.restoreFromBackup(context, it) } }
            throw error
        }
    }

    private suspend fun request(context: Context, payload: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            val accessToken = SupabaseAuthSession.accessToken(context)
            val connection = (URL(
                BuildConfig.SUPABASE_URL.trimEnd('/') + "/functions/v1/study-sync"
            ).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 45_000
                doOutput = true
                setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $accessToken")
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
                        401 -> "جلسة المزامنة غير صالحة. حاول مرة أخرى."
                        413 -> "النسخة أكبر من الحد المسموح للمزامنة السحابية."
                        else -> "تعذرت المزامنة السحابية (HTTP $status). حاول لاحقًا."
                    }
                    throw IllegalStateException(message ?: fallback)
                }
                response ?: throw IllegalStateException("Invalid cloud-sync response.")
            } finally {
                connection.disconnect()
            }
        }
}
