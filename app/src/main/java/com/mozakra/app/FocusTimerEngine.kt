package com.mozakra.app

/**
 * Pure countdown calculations shared by the focus timer UI and unit tests.
 * The caller supplies the current time so expiry boundaries are deterministic.
 */
internal object FocusTimerEngine {
    internal sealed interface PauseResult {
        data class Paused(val remainingSeconds: Int) : PauseResult
        object Completed : PauseResult
    }

    fun remainingSeconds(endAtMillis: Long, nowMillis: Long, maximumSeconds: Int): Int {
        require(maximumSeconds >= 0) { "maximumSeconds must not be negative" }
        if (endAtMillis <= nowMillis) return 0
        val remainingMillis = endAtMillis - nowMillis
        val roundedUpSeconds = ((remainingMillis - 1L) / 1_000L) + 1L
        return roundedUpSeconds.coerceIn(0L, maximumSeconds.toLong()).toInt()
    }

    fun pause(endAtMillis: Long, nowMillis: Long, maximumSeconds: Int): PauseResult {
        val remaining = remainingSeconds(endAtMillis, nowMillis, maximumSeconds)
        return if (remaining == 0) PauseResult.Completed else PauseResult.Paused(remaining)
    }
}
