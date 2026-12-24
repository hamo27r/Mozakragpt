package com.mozakra.app

internal data class TopicPerformance(
    val attempts: Int = 0,
    val correct: Int = 0
) {
    val accuracyPercent: Int
        get() = if (attempts <= 0) 0 else (correct.coerceIn(0, attempts) * 100 / attempts)
}

internal object StudyAnalytics {
    fun recordAttempt(
        current: Map<String, TopicPerformance>,
        topic: String,
        wasCorrect: Boolean
    ): Map<String, TopicPerformance> {
        val key = topic.trim().ifBlank { "General" }.take(80)
        val previous = current[key] ?: TopicPerformance()
        return current + (key to previous.copy(
            attempts = (previous.attempts + 1).coerceAtMost(1_000_000),
            correct = (previous.correct + if (wasCorrect) 1 else 0).coerceAtMost(1_000_000)
        ))
    }

    fun weakestTopics(
        performance: Map<String, TopicPerformance>,
        limit: Int = 3
    ): List<Pair<String, TopicPerformance>> =
        if (limit <= 0) emptyList() else performance.entries
            .filter { it.value.attempts > 0 }
            .sortedWith(compareBy<Map.Entry<String, TopicPerformance>> { it.value.accuracyPercent }
                .thenByDescending { it.value.attempts }
                .thenBy { it.key })
            .take(limit)
            .map { it.key to it.value }
}
