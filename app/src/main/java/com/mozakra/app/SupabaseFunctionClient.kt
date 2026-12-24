package com.mozakra.app

import android.content.Context
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Shared authenticated REST transport for Supabase Edge Functions. */
internal object SupabaseFunctionClient {
    // Cloud sync can return a backup close to its 5 MiB payload limit plus JSON envelope.
    private const val MAX_RESPONSE_BYTES = 6 * 1024 * 1024

    suspend fun post(
        context: Context,
        functionName: String,
        payload: JSONObject
    ): JSONObject = withContext(Dispatchers.IO) {
        require(functionName.matches(Regex("[a-z][a-z0-9-]{1,48}"))) {
            "Invalid backend function."
        }
        val token = SupabaseAuthSession.accessToken(context)
        val connection = (URL(
            BuildConfig.SUPABASE_URL.trimEnd('/') + "/functions/v1/" + functionName
        ).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 35_000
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
            val declaredLength = connection.getHeaderFieldLong("Content-Length", -1L)
            check(declaredLength <= MAX_RESPONSE_BYTES) {
                "استجابة الخادم أكبر من الحد الآمن المسموح."
            }
            val text = stream?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    check(total <= MAX_RESPONSE_BYTES) {
                        "استجابة الخادم أكبر من الحد الآمن المسموح."
                    }
                    output.write(buffer, 0, count)
                }
                output.toString(Charsets.UTF_8.name())
            }.orEmpty()
            val response = runCatching { JSONObject(text) }.getOrNull()
            if (status !in 200..299) {
                val message = response?.optString("error")?.takeIf { it.isNotBlank() }
                val fallback = when (status) {
                    401 -> "جلسة الدخول غير صالحة. حاول مرة أخرى."
                    403 -> "ليس لديك صلاحية لتنفيذ هذا الإجراء."
                    404 -> "العنصر المطلوب غير موجود."
                    409 -> "تعذر تنفيذ العملية بسبب تعارض في الحالة الحالية."
                    413 -> "البيانات المرسلة أكبر من الحد المسموح."
                    429 -> "طلبات كثيرة حاليًا. حاول مرة أخرى لاحقًا."
                    503 -> "الخدمة غير متاحة مؤقتًا. حاول مرة أخرى."
                    else -> "تعذر الاتصال بالخدمة (HTTP $status)."
                }
                throw IllegalStateException(message ?: fallback)
            }
            response ?: throw IllegalStateException("استجابة الخادم غير صالحة.")
        } finally {
            connection.disconnect()
        }
    }
}
