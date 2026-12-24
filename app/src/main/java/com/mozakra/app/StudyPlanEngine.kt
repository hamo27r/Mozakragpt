package com.mozakra.app

/**
 * Deterministic study-plan builder. It spreads topics across available days,
 * gives higher-priority and weaker topics earlier slots, and respects the
 * user's daily time budget. It is a planning aid, not an AI-generated plan.
 */
internal data class StudyTopic(
    val title: String,
    val estimatedMinutes: Int,
    val priority: Int = 1,
    val weakness: Int = 1
)

internal data class PlannedStudyTask(
    val title: String,
    val dayIndex: Int,
    val durationMinutes: Int,
    val priority: Int
)

internal object StudyPlanEngine {
    fun build(
        topics: List<StudyTopic>,
        availableDays: Int,
        minutesPerDay: Int
    ): List<PlannedStudyTask> {
        require(availableDays in 1..90) { "Available days must be between 1 and 90" }
        require(minutesPerDay in 10..720) { "Daily study time must be between 10 and 720 minutes" }
        require(topics.all { it.title.isNotBlank() && it.estimatedMinutes > 0 }) {
            "Every topic needs a title and a positive duration"
        }
        if (topics.isEmpty()) return emptyList()
        require(topics.sumOf { it.estimatedMinutes.toLong() } <= availableDays.toLong() * minutesPerDay) {
            "The requested study time exceeds the available plan capacity"
        }

        val capacity = minutesPerDay
        val buckets = Array(availableDays) { mutableListOf<PlannedStudyTask>() }
        val used = IntArray(availableDays)
        val ordered = topics.sortedWith(
            compareByDescending<StudyTopic> { it.priority.coerceIn(1, 5) * 2 + it.weakness.coerceIn(1, 5) }
                .thenByDescending { it.estimatedMinutes }
                .thenBy { it.title.lowercase() }
        )

        ordered.forEach { topic ->
            var remaining = topic.estimatedMinutes
            var part = 1
            while (remaining > 0) {
                val day = (0 until availableDays)
                    .filter { used[it] < capacity }
                    .minWithOrNull(compareBy<Int> { used[it] }.thenBy { it }) ?: break
                val chunk = minOf(remaining, capacity - used[day])
                val suffix = if (topic.estimatedMinutes > chunk) " (part $part)" else ""
                buckets[day].add(
                    PlannedStudyTask(topic.title + suffix, day, chunk, topic.priority.coerceIn(1, 5))
                )
                used[day] += chunk
                remaining -= chunk
                part++
            }
        }
        return buckets.flatMap { it }
    }
}
