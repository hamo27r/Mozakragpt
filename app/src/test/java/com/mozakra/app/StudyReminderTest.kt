package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class StudyReminderTest {
    private val zone = ZoneId.of("UTC")

    @Test
    fun schedulesLaterTodayWhenReminderTimeHasNotPassed() {
        val now = LocalDateTime.of(2026, 12, 23, 8, 0).atZone(zone).toInstant().toEpochMilli()
        val expected = LocalDateTime.of(2026, 12, 23, 20, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expected, StudyReminderSchedule.nextTriggerMillis(now, 20, 30, zone))
    }

    @Test
    fun schedulesTomorrowWhenReminderTimeHasPassed() {
        val now = LocalDateTime.of(2026, 12, 23, 21, 0).atZone(zone).toInstant().toEpochMilli()
        val expected = LocalDateTime.of(2026, 12, 24, 8, 15).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expected, StudyReminderSchedule.nextTriggerMillis(now, 8, 15, zone))
    }

    @Test
    fun schedulesTomorrowWhenTimeMatchesExactly() {
        val now = LocalDateTime.of(2026, 12, 23, 8, 0).atZone(zone).toInstant().toEpochMilli()
        val expected = LocalDate.of(2026, 12, 24).atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expected, StudyReminderSchedule.nextTriggerMillis(now, 8, 0, zone))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidHour() {
        StudyReminderSchedule.nextTriggerMillis(0L, 24, 0, zone)
    }
}
