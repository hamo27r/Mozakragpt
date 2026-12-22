package com.mozakra.app

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

internal object StudyReminderSchedule {
    fun nextTriggerMillis(
        nowMillis: Long,
        hour: Int,
        minute: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        require(hour in 0..23) { "Hour must be between 0 and 23." }
        require(minute in 0..59) { "Minute must be between 0 and 59." }
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        var next = LocalDate.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
            .atTime(LocalTime.of(hour, minute))
            .atZone(zone)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return next.toInstant().toEpochMilli()
    }
}
