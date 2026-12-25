package com.mozakra.app

/**
 * Evidence-based topic state for the Knowledge Gap Radar.
 * Mastery is based on attempt counts and accuracy only; this model has no recency signal.
 */
internal enum class TopicStudyState {
    NOT_STUDIED,
    NEEDS_REVIEW,
    REPEATED_MISCONCEPTION,
    MASTERED_BY_ATTEMPTS
}

internal data class TopicRadarInsight(
    val topic: String,
    val state: TopicStudyState,
    val accuracyPercent: Int,
    val attempts: Int,
    val evidenceLabel: String,
    val suggestedAction: String
)

internal object KnowledgeGapRadar {
    fun analyze(performance: Map<String, TopicPerformance>): List<TopicRadarInsight> =
        performance.entries
            .filter { it.key.isNotBlank() && it.value.attempts > 0 }
            .map { (topic, stats) ->
                val attempts = stats.attempts.coerceAtLeast(0)
                val correct = stats.correct.coerceIn(0, attempts)
                val accuracy = if (attempts == 0) 0 else correct * 100 / attempts
                val state = when {
                    attempts < 3 -> TopicStudyState.NEEDS_REVIEW
                    accuracy < 50 -> TopicStudyState.REPEATED_MISCONCEPTION
                    accuracy >= 85 && attempts >= 5 -> TopicStudyState.MASTERED_BY_ATTEMPTS
                    else -> TopicStudyState.NEEDS_REVIEW
                }
                val evidence = when {
                    attempts < 3 -> "Based on $attempts attempt(s); confidence is limited."
                    else -> "Based on $attempts attempts and $accuracy% accuracy."
                }
                val action = when (state) {
                    TopicStudyState.NOT_STUDIED -> "Start with a short diagnostic quiz."
                    TopicStudyState.NEEDS_REVIEW -> "Review the concept, then answer a few fresh questions."
                    TopicStudyState.REPEATED_MISCONCEPTION -> "Relearn the core idea and practice with explanations."
                    TopicStudyState.MASTERED_BY_ATTEMPTS -> "Schedule a spaced review to keep it fresh."
                }
                TopicRadarInsight(topic, state, accuracy, attempts, evidence, action)
            }
            .sortedWith(compareBy<TopicRadarInsight> {
                when (it.state) {
                    TopicStudyState.REPEATED_MISCONCEPTION -> 0
                    TopicStudyState.NEEDS_REVIEW -> 1
                    TopicStudyState.MASTERED_BY_ATTEMPTS -> 2
                    TopicStudyState.NOT_STUDIED -> 3
                }
            }.thenBy { it.accuracyPercent }.thenBy { it.topic })
}
