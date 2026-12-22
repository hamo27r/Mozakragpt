package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Test

class StudyActivityTrackerTest {
    @Test
    fun recordsUniqueDaysAndBoundsHistory() {
        assertEquals(setOf(10L, 11L), StudyActivityTracker.recordDay(setOf(10L), 11L))
        assertEquals(setOf(10L, 11L), StudyActivityTracker.recordDay(setOf(10L, 11L), 11L))
        assertEquals(setOf(20L, 21L), StudyActivityTracker.recordDay(setOf(1L, 20L), 21L, retentionDays = 2L))
    }

    @Test
    fun mapsActualActivityToSevenDayChallenge() {
        assertEquals(
            setOf(0, 2, 6),
            StudyActivityTracker.completedChallengeDays(100L, setOf(100L, 102L, 106L, 110L))
        )
    }

    @Test
    fun ignoresActivityOutsideChallengeWindow() {
        assertEquals(
            emptySet<Int>(),
            StudyActivityTracker.completedChallengeDays(100L, setOf(99L, 107L, 120L))
        )
    }
}
