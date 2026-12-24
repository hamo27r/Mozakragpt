package com.mozakra.app

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class StudyAssistantTask(val wireValue: String) {
    TUTOR("tutor"),
    SUMMARY("summary"),
    QUESTIONS("questions"),
    EXAM_ANALYSIS("exam_analysis"),
    AUDIO_LESSON("audio_lesson"),
    STUDY_PLAN("study_plan")
}

internal data class StudyAssistantResponse(val answer: String)

internal object StudyAssistantClient {\n    private const val MAX_RESPONSE_BYTES = 1_048_576\n
    /** Calls the authenticated Supabase Edge Function; OpenAI credentials stay server-side. */
    suspend fun run(
        context: Context,
        task: StudyAssistantTask,
        sourceText: String,
        language: String,
        question: String? = null
    ): StudyAssistantResponse = withContext(Dispatchers.IO) {
        require(language == "ar" || language == "en") { "Choose Arabic or English." }
        val source = sourceText.trim()
        require(source.length in 40..50_000) {
            "The lecture source must contain between 40 and 50,000 characters."
        }
        if (task == StudyAssistantTask.TUTOR) {
            require(!question.isNullOrBlank() && question.length <= 4_000) {
                "Enter a question of up to 4,000 characters."
            }
        }

        val accessToken = SupabaseAuthSession.accessToken(context)
        val payload = JSONObject()
            .put("task", task.wireValue)
            .put("language", language)
            .put("sourceText", source)
        if (!question.isNullOrBlank()) payload.put("question", question.trim())

        val connection = (URL(
            BuildConfig.SUPABASE_URL.trimEnd('/') + "/functions/v1/study-assistant"
        ).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 90_000
            doOutput = true
            setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    check(total <= MAX_RESPONSE_BYTES) {
                        "استجابة المساعد كبيرة جدًا. حاول طلبًا أقصر."
                    }
                    output.write(buffer, 0, count)
                }
                output.toString(Charsets.UTF_8.name())
            }.orEmpty()
            val response = runCatching { JSONObject(responseText) }.getOrNull()
            if (status !in 200..299) {
                val message = response?.optString("error")?.takeIf { it.isNotBlank() }
                val fallback = when (status) {
                    401 -> "جلسة الدخول انتهت. حاول مرة أخرى لتجديدها."
                    429 -> "وصلت للحد المؤقت لاستخدام المساعد الذكي. حاول لاحقًا."
                    503 -> "خدمة المساعد الذكي غير جاهزة حاليًا. راجع إعدادات Supabase Secrets."
                    else -> "تعذر إكمال طلب المساعد الذكي (HTTP $status). حاول مرة أخرى."
                }
                throw IllegalStateException(message ?: fallback)
            }
            val answer = response?.optString("answer").orEmpty().trim()
            check(answer.isNotBlank()) { "The study assistant returned an empty answer." }
            StudyAssistantResponse(answer)
        } finally {
            connection.disconnect()
        }
    }
}
