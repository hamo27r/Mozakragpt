package com.mozakra.app

/**
 * Offline spaced-repetition scheduling inspired by the SM-2 interval model.
 * Ratings: 0=Again, 1=Hard, 2=Good, 3=Easy.
 */
internal data class ReviewSchedule(
    val dueAt: Long,
    val intervalDays: Int,
    val repetitions: Int,
    val easeFactor: Double
)

internal object SpacedRepetition {
    fun schedule(
        rating: Int,
        nowMillis: Long,
        previousIntervalDays: Int,
        previousRepetitions: Int,
        previousEaseFactor: Double
    ): ReviewSchedule {
        require(rating in 0..3) { "Rating must be between 0 and 3" }
        val ease = previousEaseFactor.coerceIn(1.3, 2.8)
        val nextEase = when (rating) {
            0 -> (ease - 0.20).coerceAtLeast(1.3)
            1 -> (ease - 0.10).coerceAtLeast(1.3)
            2 -> ease
            else -> (ease + 0.15).coerceAtMost(2.8)
        }
        val repetitions: Int
        val interval: Int
        when (rating) {
            0 -> {
                repetitions = 0
                interval = 0
            }
            1 -> {
                repetitions = (previousRepetitions + 1).coerceAtMost(1_000)
                interval = if (previousIntervalDays <= 0) 1
                    else (previousIntervalDays * 1.2).toInt().coerceAtLeast(1)
            }
            2 -> {
                repetitions = (previousRepetitions + 1).coerceAtMost(1_000)
                interval = when (previousRepetitions) {
                    0 -> 1
                    1 -> 3
                    else -> (previousIntervalDays * nextEase).toInt().coerceAtLeast(previousIntervalDays + 1)
                }
            }
            else -> {
                repetitions = (previousRepetitions + 1).coerceAtMost(1_000)
                interval = when (previousRepetitions) {
                    0 -> 2
                    1 -> 4
                    else -> (previousIntervalDays * nextEase * 1.3).toInt()
                        .coerceAtLeast(previousIntervalDays + 1)
                }
            }
        }
        val safeInterval = interval.coerceIn(0, 36_500)
        val due = if (safeInterval == 0) nowMillis + 10 * 60 * 1000L
            else nowMillis + safeInterval * 24L * 60L * 60L * 1000L
        return ReviewSchedule(due, safeInterval, repetitions, nextEase)
    }
}
