package com.mozakra.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class StudyResource(
    val id: String,
    val title: String,
    val description: String,
    val resourceKind: String,
    val university: String,
    val faculty: String,
    val program: String,
    val academicYear: String,
    val subject: String,
    val languageCode: String,
    val sourceUrl: String?,
    val status: String,
    val moderationNote: String,
    val createdAt: String
)

internal data class StudyResourceSubmission(
    val title: String,
    val description: String,
    val resourceKind: String,
    val university: String,
    val faculty: String,
    val program: String = "",
    val academicYear: String,
    val subject: String,
    val languageCode: String = "ar",
    val sourceUrl: String
)

/**
 * Authenticated metadata client for moderated community resources.
 * This first version accepts an externally hosted HTTPS link; private file upload
 * is deliberately not exposed until a dedicated Storage bucket and policies exist.
 */
internal object StudyResourceClient {
    private const val TABLE = "study_resources"
    private val allowedKinds = setOf("lecture", "summary", "question_bank", "flashcards", "exam", "reference", "other")

    fun validate(submission: StudyResourceSubmission) {
        require(submission.title.trim().length in 4..140) { "عنوان المادة يجب أن يكون بين 4 و140 حرفًا." }
        require(submission.description.length <= 2000) { "الوصف أطول من الحد المسموح." }
        require(submission.resourceKind in allowedKinds) { "نوع المادة غير صالح." }
        require(submission.university.trim().length in 2..160) { "اسم الجامعة غير صالح." }
        require(submission.faculty.trim().length in 2..160) { "اسم الكلية غير صالح." }
        require(submission.program.length <= 160) { "اسم البرنامج أطول من الحد المسموح." }
        require(submission.academicYear.trim().length in 1..80) { "الفرقة الدراسية غير صالحة." }
        require(submission.subject.trim().length in 2..160) { "اسم المادة غير صالح." }
        require(submission.languageCode.matches(Regex("[a-z]{2}(-[A-Z]{2})?"))) { "رمز اللغة غير صالح." }
        val cleanUrl = submission.sourceUrl.trim()
        require(cleanUrl.length <= 2048) { "رابط المادة أطول من الحد المسموح." }
        val uri = runCatching { java.net.URI(cleanUrl) }.getOrNull()
        require(
            uri != null &&
                uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank() &&
                uri.rawUserInfo.isNullOrBlank()
        ) {
            "استخدم رابط HTTPS صالحًا دون بيانات دخول مضمّنة."
        }
    }

    suspend fun submit(context: Context, submission: StudyResourceSubmission) = withContext(Dispatchers.IO) {
        validate(submission)
        val token = SupabaseAuthSession.accessToken(context)
        val user = request(context, "/auth/v1/user", token, "GET")
        val ownerId = user.optString("id").takeIf { it.isNotBlank() }
            ?: error("تعذر تحديد حساب الطالب الحالي.")
        val body = JSONObject()
            .put("owner_id", ownerId)
            .put("title", submission.title.trim())
            .put("description", submission.description.trim())
            .put("resource_kind", submission.resourceKind)
            .put("university", submission.university.trim())
            .put("faculty", submission.faculty.trim())
            .put("program", submission.program.trim())
            .put("academic_year", submission.academicYear.trim())
            .put("subject", submission.subject.trim())
            .put("language_code", submission.languageCode)
            .put("source_url", submission.sourceUrl.trim())
            .put("status", "pending")
        request(context, "/rest/v1/$TABLE", token, "POST", body, prefer = "return=minimal")
    }

    suspend fun mySubmissions(context: Context): List<StudyResource> = withContext(Dispatchers.IO) {
        val token = SupabaseAuthSession.accessToken(context)
        val user = request(context, "/auth/v1/user", token, "GET")
        val ownerId = user.optString("id")
        require(ownerId.isNotBlank()) { "تعذر تحديد حساب الطالب الحالي." }
        val rows = request(
            context,
            "/rest/v1/$TABLE?select=*&owner_id=eq.${enc(ownerId)}&order=created_at.desc",
            token,
            "GET"
        ).optJSONArray("data") ?: JSONArray()
        parseRows(rows)
    }

    suspend fun approvedCatalog(
        context: Context,
        university: String,
        faculty: String,
        program: String,
        academicYear: String,
        subject: String
    ): List<StudyResource> = withContext(Dispatchers.IO) {
        val token = SupabaseAuthSession.accessToken(context)
        val query = "/rest/v1/$TABLE?select=*&status=eq.approved" +
            "&university=eq.${enc(university)}&faculty=eq.${enc(faculty)}" +
            "&program=eq.${enc(program)}&academic_year=eq.${enc(academicYear)}" +
            "&subject=eq.${enc(subject)}" +
            "&order=created_at.desc&limit=100"
        val rows = request(context, query, token, "GET").optJSONArray("data") ?: JSONArray()
        parseRows(rows)
    }

    internal fun safeSourceUrl(value: String): String? {
        val candidate = value.trim()
        if (candidate.length > 2048) return null
        val uri = runCatching { java.net.URI(candidate) }.getOrNull() ?: return null
        return candidate.takeIf {
            uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank() &&
                uri.rawUserInfo.isNullOrBlank()
        }
    }

    private fun parseRows(rows: JSONArray): List<StudyResource> = buildList {
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val id = row.optString("id").takeIf { it.isNotBlank() } ?: continue
            add(
                StudyResource(
                    id = id,
                    title = row.optString("title"),
                    description = row.optString("description"),
                    resourceKind = row.optString("resource_kind"),
                    university = row.optString("university"),
                    faculty = row.optString("faculty"),
                    program = row.optString("program"),
                    academicYear = row.optString("academic_year"),
                    subject = row.optString("subject"),
                    languageCode = row.optString("language_code", "ar"),
                    sourceUrl = safeSourceUrl(row.optString("source_url")),
                    status = row.optString("status"),
                    moderationNote = row.optString("moderation_note"),
                    createdAt = row.optString("created_at")
                )
            )
        }
    }

    private fun request(
        context: Context,
        path: String,
        token: String,
        method: String,
        body: JSONObject? = null,
        prefer: String? = null
    ): JSONObject {
        val connection = (URL(BuildConfig.SUPABASE_URL.trimEnd('/') + path)
            .openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = body != null
            setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
            if (body != null) setRequestProperty("Content-Type", "application/json")
            if (prefer != null) setRequestProperty("Prefer", prefer)
        }
        try {
            body?.let { payload ->
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val message = runCatching { JSONObject(text).optString("message") }.getOrDefault("")
                throw IllegalStateException(message.ifBlank { "تعذر تنفيذ طلب المواد (HTTP $status)." })
            }
            if (text.isBlank()) return JSONObject()
            return if (text.trimStart().startsWith("[")) JSONObject().put("data", JSONArray(text))
            else JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }

    private fun enc(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
}
