package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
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
