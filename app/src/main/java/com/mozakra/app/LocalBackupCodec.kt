package com.mozakra.app

import org.json.JSONArray
import org.json.JSONObject

internal data class LocalBackupSnapshot(
    val createdAtMillis: Long,
    val stores: Map<String, Map<String, Any>>,
    val lectureLibrary: List<LectureBackupEntry>? = null
) {
    val entryCount: Int get() = stores.values.sumOf { it.size }
}

/**
 * Versioned backup for the app's explicitly approved local preference stores.
 * API credentials and Android system preferences are deliberately excluded.
 */
internal object LocalBackupCodec {
    const val MAX_BACKUP_BYTES = 25 * 1024 * 1024
    private const val FORMAT_VERSION = 2
    private const val MAX_STORES = 16
    private const val MAX_ENTRIES = 5_000
    private const val MAX_KEY_LENGTH = 256
    private const val MAX_STRING_LENGTH = 500_000

    val allowedStores: Set<String> = setOf(
        "app_settings",
        "flashcard_review",
        "study_planner",
        "quiz_stats",
        "quiz_missed",
        "quiz_topic_stats",
        "focus_timer",
        "my_flashcards",
        "study_community",
        "study_notes",
        "academic_profile",
        "study_reminders"
    )

    fun encode(
        stores: Map<String, Map<String, *> >,
        lectureLibrary: List<LectureBackupEntry> = emptyList(),
        createdAtMillis: Long = System.currentTimeMillis()
    ): String {
        require(stores.keys.all { it in allowedStores }) { "Backup contains an unsupported data store." }
        require(stores.size <= MAX_STORES) { "Too many data stores." }
        var entries = 0
        val encodedStores = JSONObject()
        stores.toSortedMap().forEach { (storeName, values) ->
            val encodedValues = JSONObject()
            values.toSortedMap().forEach { (key, value) ->
                require(key.isNotBlank() && key.length <= MAX_KEY_LENGTH) { "Invalid preference key." }
                entries++
                require(entries <= MAX_ENTRIES) { "Backup contains too many entries." }
                val typed = JSONObject()
                when (value) {
                    is String -> {
                        require(value.length <= MAX_STRING_LENGTH) { "A stored text value is too large." }
                        typed.put("type", "string").put("value", value)
                    }
                    is Boolean -> typed.put("type", "boolean").put("value", value)
                    is Int -> typed.put("type", "int").put("value", value)
                    is Long -> typed.put("type", "long").put("value", value)
                    is Float -> {
                        require(value.isFinite()) { "Invalid numeric preference." }
                        typed.put("type", "float").put("value", value.toDouble())
                    }
                    is Set<*> -> {
                        val items = value.map {
                            it as? String ?: throw IllegalArgumentException("Invalid string-set preference.")
                        }
                        require(items.size <= 1_000 && items.all { it.length <= MAX_STRING_LENGTH }) {
                            "A stored list is too large."
                        }
                        typed.put("type", "string_set").put("value", JSONArray(items))
                    }
                    else -> throw IllegalArgumentException("Unsupported preference value type.")
                }
                encodedValues.put(key, typed)
            }
            encodedStores.put(storeName, encodedValues)
        }
        require(lectureLibrary.size <= 100) { "Backup contains too many saved lectures." }
        var libraryBytes = 0L
        val encodedLibrary = JSONArray().apply {
            lectureLibrary.forEach { lecture ->
                require(lecture.title.isNotBlank() && lecture.title.length <= 200) { "Invalid saved lecture title." }
                require(lecture.mimeType.length <= 100 && lecture.createdAtMillis >= 0L) { "Invalid saved lecture metadata." }
                val bytes = lecture.text.toByteArray(Charsets.UTF_8)
                require(bytes.isNotEmpty() && bytes.size <= 2 * 1024 * 1024) { "A saved lecture is empty or too large." }
                libraryBytes += bytes.size
                require(libraryBytes <= 20L * 1024L * 1024L) { "Saved lectures exceed the 20 MB backup limit." }
                put(JSONObject()
                    .put("title", lecture.title)
                    .put("mimeType", lecture.mimeType)
                    .put("createdAtMillis", lecture.createdAtMillis)
                    .put("text", lecture.text))
            }
        }
        val root = JSONObject()
            .put("format", "mozakra-local-backup")
            .put("formatVersion", FORMAT_VERSION)
            .put("createdAtMillis", createdAtMillis)
            .put("stores", encodedStores)
            .put("lectureLibrary", encodedLibrary)
        val result = root.toString(2)
        require(result.toByteArray(Charsets.UTF_8).size <= MAX_BACKUP_BYTES) {
            "Backup is larger than the 25 MB local backup limit."
        }
        return result
    }

    fun decode(json: String): LocalBackupSnapshot {
        require(json.toByteArray(Charsets.UTF_8).size in 2..MAX_BACKUP_BYTES) {
            "Backup file is empty or larger than 25 MB."
        }
        val root = JSONObject(json)
        require(root.optString("format") == "mozakra-local-backup") {
            "This is not a Mozakra backup file."
        }
        val version = root.optInt("formatVersion", -1)
        require(version in 1..FORMAT_VERSION) {
            "This backup version is not supported."
        }
        val encodedStores = root.optJSONObject("stores")
            ?: throw IllegalArgumentException("Backup data is missing.")
        require(encodedStores.length() <= MAX_STORES) { "Backup contains too many data stores." }
        val restored = linkedMapOf<String, Map<String, Any>>()
        var totalEntries = 0
        val names = encodedStores.keys()
        while (names.hasNext()) {
            val storeName = names.next()
            require(storeName in allowedStores) { "Backup contains an unsupported data store." }
            val encodedValues = encodedStores.optJSONObject(storeName)
                ?: throw IllegalArgumentException("Invalid data store.")
            val values = linkedMapOf<String, Any>()
            val keys = encodedValues.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                require(key.isNotBlank() && key.length <= MAX_KEY_LENGTH) { "Invalid preference key." }
                totalEntries++
                require(totalEntries <= MAX_ENTRIES) { "Backup contains too many entries." }
                val typed = encodedValues.optJSONObject(key)
                    ?: throw IllegalArgumentException("Invalid preference entry.")
                val value = typed.opt("value")
                values[key] = when (typed.optString("type")) {
                    "string" -> (value as? String)?.also {
                        require(it.length <= MAX_STRING_LENGTH) { "A stored text value is too large." }
                    } ?: throw IllegalArgumentException("Invalid text preference.")
                    "boolean" -> value as? Boolean
                        ?: throw IllegalArgumentException("Invalid boolean preference.")
                    "int" -> (value as? Number)?.toInt()
                        ?: throw IllegalArgumentException("Invalid integer preference.")
                    "long" -> (value as? Number)?.toLong()
                        ?: throw IllegalArgumentException("Invalid long preference.")
                    "float" -> (value as? Number)?.toFloat()?.also {
                        require(it.isFinite()) { "Invalid numeric preference." }
                    } ?: throw IllegalArgumentException("Invalid float preference.")
                    "string_set" -> {
                        val array = value as? JSONArray
                            ?: throw IllegalArgumentException("Invalid list preference.")
                        require(array.length() <= 1_000) { "A stored list is too large." }
                        buildSet {
                            for (index in 0 until array.length()) {
                                val item = array.opt(index) as? String
                                    ?: throw IllegalArgumentException("Invalid list item.")
                                require(item.length <= MAX_STRING_LENGTH) { "A stored list item is too large." }
                                add(item)
                            }
                        }
                    }
                    else -> throw IllegalArgumentException("Unknown preference value type.")
                }
            }
            restored[storeName] = values
        }
        require(restored.isNotEmpty()) { "The backup contains no restorable data." }
        val libraryEntries: List<LectureBackupEntry>? = if (version == 1) null else {
            val array = root.optJSONArray("lectureLibrary")
                ?: throw IllegalArgumentException("Saved lecture library is missing from this backup.")
            require(array.length() <= 100) { "Backup contains too many saved lectures." }
            var libraryBytes = 0L
            (0 until array.length()).map { index ->
                val item = array.optJSONObject(index)
                    ?: throw IllegalArgumentException("Invalid saved lecture entry.")
                val title = item.optString("title")
                val mimeType = item.optString("mimeType")
                val text = item.optString("text")
                val createdAt = item.optLong("createdAtMillis", -1L)
                require(title.isNotBlank() && title.length <= 200 && mimeType.length <= 100 && createdAt >= 0L) {
                    "Invalid saved lecture metadata."
                }
                val bytes = text.toByteArray(Charsets.UTF_8)
                require(bytes.isNotEmpty() && bytes.size <= 2 * 1024 * 1024) { "A saved lecture is empty or too large." }
                libraryBytes += bytes.size
                require(libraryBytes <= 20L * 1024L * 1024L) { "Saved lectures exceed the 20 MB backup limit." }
                LectureBackupEntry(title, mimeType, createdAt, text)
            }
        }
        return LocalBackupSnapshot(
            createdAtMillis = root.optLong("createdAtMillis", 0L).coerceAtLeast(0L),
            stores = restored,
            lectureLibrary = libraryEntries
        )
    }
}
