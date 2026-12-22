package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusTimerEngineTest {
    @Test
    fun pauseBeforeExpiryPreservesRoundedUpRemainingSeconds() {
        val result = FocusTimerEngine.pause(
            endAtMillis = 12_500L,
            nowMillis = 10_001L,
            maximumSeconds = 1_500
        )

        assertEquals(FocusTimerEngine.PauseResult.Paused(3), result)
    }

    @Test
    fun pauseAtExactExpiryCompletesInsteadOfSavingZeroSeconds() {
        val result = FocusTimerEngine.pause(
            endAtMillis = 10_000L,
            nowMillis = 10_000L,
            maximumSeconds = 1_500
        )

        assertTrue(result is FocusTimerEngine.PauseResult.Completed)
    }

    @Test
    fun pauseAfterExpiryAlsoCompletes() {
        val result = FocusTimerEngine.pause(
            endAtMillis = 9_999L,
            nowMillis = 10_000L,
            maximumSeconds = 1_500
        )

        assertTrue(result is FocusTimerEngine.PauseResult.Completed)
    }

    @Test
    fun remainingTimeIsClampedToConfiguredSessionLength() {
        assertEquals(1_500, FocusTimerEngine.remainingSeconds(20_000L, 0L, 1_500))
    }

    @Test
    fun zeroOrExpiredEndTimeReturnsZero() {
        assertEquals(0, FocusTimerEngine.remainingSeconds(10_000L, 10_000L, 1_500))
        assertEquals(0, FocusTimerEngine.remainingSeconds(0L, 10_000L, 1_500))
    }
}
