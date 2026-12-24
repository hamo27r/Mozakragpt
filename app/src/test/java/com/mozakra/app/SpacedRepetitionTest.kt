package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SpacedRepetitionSchedulerTest {
    @Test
    fun againResetsRepetitionsAndSchedulesShortRetry() {
        val now = 1_000_000L
        val result = SpacedRepetition.schedule(
            rating = 0,
            nowMillis = now,
            previousIntervalDays = 12,
            previousRepetitions = 5,
            previousEaseFactor = 2.5
        )

        assertEquals(0, result.intervalDays)
        assertEquals(0, result.repetitions)
        assertEquals(2.3, result.easeFactor, 0.0001)
        assertEquals(now + 10 * 60 * 1000L, result.dueAt)
    }

    @Test
    fun goodRatingUsesOneAndThreeDayLearningSteps() {
        val first = SpacedRepetition.schedule(2, 0L, 0, 0, 2.5)
        val second = SpacedRepetition.schedule(2, 0L, first.intervalDays, first.repetitions, first.easeFactor)

        assertEquals(1, first.intervalDays)
        assertEquals(1, first.repetitions)
        assertEquals(3, second.intervalDays)
        assertEquals(2, second.repetitions)
    }

    @Test
    fun easyRatingUsesShorterInitialIntervalsAndRaisesEase() {
        val first = SpacedRepetition.schedule(3, 0L, 0, 0, 2.5)
        val second = SpacedRepetition.schedule(3, 0L, first.intervalDays, first.repetitions, first.easeFactor)

        assertEquals(2, first.intervalDays)
        assertEquals(4, second.intervalDays)
        assertEquals(2.8, second.easeFactor, 0.0001)
    }

    @Test
    fun hardRatingKeepsCardInRotationAndReducesEase() {
        val result = SpacedRepetition.schedule(1, 0L, 0, 0, 2.5)

        assertEquals(1, result.intervalDays)
        assertEquals(1, result.repetitions)
        assertEquals(2.4, result.easeFactor, 0.0001)
    }

    @Test
    fun intervalAndEaseAreBounded() {
        val result = SpacedRepetition.schedule(3, 0L, 100_000, 10, 9.0)

        assertEquals(36_500, result.intervalDays)
        assertEquals(2.8, result.easeFactor, 0.0001)
    }

    @Test
    fun rejectsRatingsOutsideSupportedRange() {
        assertThrows(IllegalArgumentException::class.java) {
            SpacedRepetition.schedule(-1, 0L, 0, 0, 2.5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SpacedRepetition.schedule(4, 0L, 0, 0, 2.5)
        }
    }
}
