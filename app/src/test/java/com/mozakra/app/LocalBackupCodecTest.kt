package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class LocalBackupCodecTest {
    @Test
    fun roundTripsExtractedLectureLibrary() {
        val source = listOf(
            LectureBackupEntry("Anatomy lecture", "application/pdf", 1234L, "Page one\nBody systems")
        )
        val encoded = LocalBackupCodec.encode(
            mapOf("app_settings" to emptyMap<String, Any>()),
            lectureLibrary = source,
            createdAtMillis = 5678L
        )
        val decoded = LocalBackupCodec.decode(encoded)
        assertEquals(source, decoded.lectureLibrary)
        assertEquals(5678L, decoded.createdAtMillis)
    }

    @Test
    fun roundTripsDailyReminderPreferences() {
        val encoded = LocalBackupCodec.encode(
            mapOf("study_reminders" to mapOf(
                "enabled" to true,
                "hour" to 20,
                "minute" to 15
            ))
        )
        val restored = LocalBackupCodec.decode(encoded).stores.getValue("study_reminders")
        assertEquals(true, restored["enabled"])
        assertEquals(20, restored["hour"])
        assertEquals(15, restored["minute"])
    }

    @Test
    fun oldVersionOneBackupsDoNotEraseCurrentLectureLibrary() {
        val legacy = """{
          "format":"mozakra-local-backup",
          "formatVersion":1,
          "createdAtMillis":123,
          "stores":{"app_settings":{}}
        }"""
        assertNull(LocalBackupCodec.decode(legacy).lectureLibrary)
    }

    @Test
    fun rejectsTooManyLectureEntries() {
        val entries = (1..101).map {
            LectureBackupEntry("Lecture $it", "text/plain", it.toLong(), "Some content")
        }
        assertThrows(IllegalArgumentException::class.java) {
            LocalBackupCodec.encode(
                mapOf("app_settings" to emptyMap<String, Any>()),
                lectureLibrary = entries
            )
        }
    }

    @Test
    fun rejectsEmptyLectureText() {
        assertThrows(IllegalArgumentException::class.java) {
            LocalBackupCodec.encode(
                mapOf("app_settings" to emptyMap<String, Any>()),
                lectureLibrary = listOf(LectureBackupEntry("Empty", "text/plain", 1L, ""))
            )
        }
    }
}
