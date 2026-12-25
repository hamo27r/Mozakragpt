package com.mozakra.app

/**
 * Adapts task ordering to observed topic performance while retaining the
 * student's explicit priority/weakness settings as a minimum signal.
 */
internal object AdaptiveStudyPlanEngine {
    fun build(
        topics: List<StudyTopic>,
        performance: Map<String, TopicPerformance>,
        availableDays: Int,
        minutesPerDay: Int
    ): List<PlannedStudyTask> {
        val adapted = topics.map { topic ->
            val normalizedTitle = normalizeStudyText(topic.title)
            val evidence = performance.entries
                .filter { (name, stats) ->
                    stats.attempts > 0 &&
                        (normalizedTitle.contains(normalizeStudyText(name)) ||
                            normalizeStudyText(name).contains(normalizedTitle))
                }
                .maxByOrNull { it.value.attempts }
                ?.value
            val evidenceWeakness = when {
                evidence == null || evidence.attempts < 3 -> 1
                evidence.accuracyPercent < 50 -> 5
                evidence.accuracyPercent < 70 -> 4
                evidence.accuracyPercent < 85 -> 3
                else -> 1
            }
            topic.copy(weakness = maxOf(topic.weakness.coerceIn(1, 5), evidenceWeakness))
        }
        return StudyPlanEngine.build(adapted, availableDays, minutesPerDay)
    }
}
