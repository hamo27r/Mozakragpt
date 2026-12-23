package com.mozakra.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

internal data class LectureBackupEntry(
    val title: String,
    val mimeType: String,
    val createdAtMillis: Long,
    val text: String
)

internal data class SavedLecture(
    val id: String,
    val title: String,
    val mimeType: String,
    val createdAtMillis: Long,
    val wordCount: Int
)

/**
 * Keeps extracted lecture text in app-private storage so imported files can be
 * reopened after navigation or process death without relying on temporary URIs.
 */
internal object LocalLectureLibrary {
    private const val PREFS = "lecture_library"
    private const val INDEX_KEY = "lectures"
    private const val MAX_LECTURES = 100
    private const val MAX_LECTURE_BYTES = 2 * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 20L * 1024L * 1024L

    private fun directory(context: Context): File =
        File(context.filesDir, "lecture_library").apply {
            if (!exists() && !mkdirs()) throw IllegalStateException("Could not create the lecture library.")
        }

    fun list(context: Context): List<SavedLecture> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(INDEX_KEY, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optString("id")
                if (!id.matches(Regex("[a-f0-9-]{36}"))) return@mapNotNull null
                val file = File(directory(context), "$id.txt")
                if (!file.isFile) return@mapNotNull null
                SavedLecture(
                    id = id,
                    title = item.optString("title").take(200),
                    mimeType = item.optString("mimeType").take(100),
                    createdAtMillis = item.optLong("createdAtMillis", 0L).coerceAtLeast(0L),
                    wordCount = item.optInt("wordCount", 0).coerceAtLeast(0)
                )
            }.sortedByDescending { it.createdAtMillis }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, title: String, text: String, mimeType: String): SavedLecture {
        require(title.isNotBlank()) { "Lecture title is required." }
        require(text.isNotBlank()) { "No readable lecture text to save." }
        val bytes = text.toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_LECTURE_BYTES) { "This lecture is larger than the 2 MB library limit." }
        val current = list(context)
        require(current.size < MAX_LECTURES) { "The library can hold up to 100 lectures." }
        val folder = directory(context)
        val currentBytes = current.sumOf { File(folder, "${it.id}.txt").length() }
        require(currentBytes + bytes.size <= MAX_TOTAL_BYTES) { "The library has reached its 20 MB storage limit." }

        val id = UUID.randomUUID().toString()
        val destination = File(folder, "$id.txt")
        val temporary = File(folder, "$id.tmp")
        try {
            temporary.writeBytes(bytes)
            if (!temporary.renameTo(destination)) {
                throw IllegalStateException("Could not save the lecture text.")
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }

        val saved = SavedLecture(
            id = id,
            title = title.trim().take(200),
            mimeType = mimeType.take(100),
            createdAtMillis = System.currentTimeMillis(),
            wordCount = Regex("[\\p{L}\\p{N}]+").findAll(text).count()
        )
        val updated = current + saved
        val index = JSONArray().apply {
            updated.forEach { lecture ->
                put(JSONObject()
                    .put("id", lecture.id)
                    .put("title", lecture.title)
                    .put("mimeType", lecture.mimeType)
                    .put("createdAtMillis", lecture.createdAtMillis)
                    .put("wordCount", lecture.wordCount))
            }
        }
        if (!context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(INDEX_KEY, index.toString()).commit()) {
            destination.delete()
            throw IllegalStateException("Could not update the lecture library index.")
        }
        return saved
    }

    fun exportForBackup(context: Context): List<LectureBackupEntry> =
        list(context).map { lecture ->
            LectureBackupEntry(
                title = lecture.title,
                mimeType = lecture.mimeType,
                createdAtMillis = lecture.createdAtMillis,
                text = read(context, lecture)
            )
        }

    /**
     * Restores extracted text only. New IDs are generated and content is staged
     * before the index is committed, so malformed backups cannot overwrite files.
     */
    fun restoreFromBackup(context: Context, entries: List<LectureBackupEntry>) {
        require(entries.size <= MAX_LECTURES) { "Backup contains too many saved lectures." }
        val normalized = entries.map { entry ->
            require(entry.title.isNotBlank() && entry.title.length <= 200) { "Invalid lecture title in backup." }
            require(entry.mimeType.length <= 100) { "Invalid lecture type in backup." }
            require(entry.createdAtMillis >= 0L) { "Invalid lecture date in backup." }
            val bytes = entry.text.toByteArray(Charsets.UTF_8)
            require(bytes.isNotEmpty() && bytes.size <= MAX_LECTURE_BYTES) { "A saved lecture is empty or too large." }
            entry
        }
        val totalBytes = normalized.sumOf { it.text.toByteArray(Charsets.UTF_8).size.toLong() }
        require(totalBytes <= MAX_TOTAL_BYTES) { "Saved lectures exceed the 20 MB library limit." }

        val folder = directory(context)
        val createdFiles = mutableListOf<File>()
        val restored = mutableListOf<SavedLecture>()
        try {
            normalized.forEach { entry ->
                val id = UUID.randomUUID().toString()
                val destination = File(folder, "$id.txt")
                val temporary = File(folder, "$id.tmp")
                temporary.writeText(entry.text, Charsets.UTF_8)
                if (!temporary.renameTo(destination)) {
                    temporary.delete()
                    throw IllegalStateException("Could not restore a saved lecture.")
                }
                createdFiles += destination
                restored += SavedLecture(
                    id = id,
                    title = entry.title.trim(),
                    mimeType = entry.mimeType,
                    createdAtMillis = entry.createdAtMillis,
                    wordCount = Regex("[\\\\p{L}\\\\p{N}]+").findAll(entry.text).count()
                )
            }
            val index = JSONArray().apply {
                restored.forEach { lecture ->
                    put(JSONObject()
                        .put("id", lecture.id)
                        .put("title", lecture.title)
                        .put("mimeType", lecture.mimeType)
                        .put("createdAtMillis", lecture.createdAtMillis)
                        .put("wordCount", lecture.wordCount))
                }
            }
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (!prefs.edit().putString(INDEX_KEY, index.toString()).commit()) {
                throw IllegalStateException("Could not update the restored lecture library index.")
            }
            val keep = restored.map { it.id }.toSet()
            folder.listFiles()?.filter { it.isFile && it.name.endsWith(".txt") &&
                it.name.removeSuffix(".txt") !in keep }?.forEach { it.delete() }
        } catch (error: Throwable) {
            createdFiles.forEach { it.delete() }
            throw error
        }
    }

    fun read(context: Context, lecture: SavedLecture): String {
        require(lecture.id.matches(Regex("[a-f0-9-]{36}"))) { "Invalid lecture reference." }
        val file = File(directory(context), "${lecture.id}.txt")
        require(file.isFile && file.length() <= MAX_LECTURE_BYTES) { "Lecture file is missing or invalid." }
        return file.readText(Charsets.UTF_8)
    }

    fun delete(context: Context, lectureId: String): Boolean {
        require(lectureId.matches(Regex("[a-f0-9-]{36}"))) { "Invalid lecture reference." }
        val current = list(context)
        val target = current.firstOrNull { it.id == lectureId } ?: return false
        val updated = current.filterNot { it.id == lectureId }
        val index = JSONArray().apply {
            updated.forEach { lecture ->
                put(JSONObject()
                    .put("id", lecture.id)
                    .put("title", lecture.title)
                    .put("mimeType", lecture.mimeType)
                    .put("createdAtMillis", lecture.createdAtMillis)
                    .put("wordCount", lecture.wordCount))
            }
        }
        val committed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(INDEX_KEY, index.toString()).commit()
        if (!committed) return false
        File(directory(context), "${target.id}.txt").delete()
        return true
    }
}
