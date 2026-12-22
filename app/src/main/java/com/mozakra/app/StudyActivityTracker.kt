package com.mozakra.app

internal object StudyActivityTracker {
    fun recordDay(existingDays: Set<Long>, day: Long, retentionDays: Long = 366L): Set<Long> {
        require(retentionDays > 0L)
        return (existingDays + day).filterTo(mutableSetOf()) { it in (day - retentionDays + 1)..day }
    }

    fun completedChallengeDays(startDay: Long, activityDays: Set<Long>): Set<Int> =
        (0..6).filterTo(mutableSetOf()) { offset -> startDay + offset in activityDays }
}
