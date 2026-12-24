package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyAnalyticsTest {
    @Test
    fun recordsAttemptsAndAccuracyPerTopic() {
        val first = StudyAnalytics.recordAttempt(emptyMap(), "Physiology", false)
        val second = StudyAnalytics.recordAttempt(first, "Physiology", true)

        assertEquals(2, second.getValue("Physiology").attempts)
        assertEquals(1, second.getValue("Physiology").correct)
        assertEquals(50, second.getValue("Physiology").accuracyPercent)
    }

    @Test
    fun ranksWeakTopicsByAccuracyThenAttemptCount() {
        val data = mapOf(
            "Anatomy" to TopicPerformance(10, 8),
            "Biochemistry" to TopicPerformance(5, 2),
            "Physiology" to TopicPerformance(4, 1)
        )
        assertEquals(
            listOf("Physiology", "Biochemistry"),
            StudyAnalytics.weakestTopics(data, 2).map { it.first }
        )
    }

    @Test
    fun handlesBlankTopicAndInvalidLimits() {
        val result = StudyAnalytics.recordAttempt(emptyMap(), " ", false)
        assertTrue("General" in result)
        assertTrue(StudyAnalytics.weakestTopics(result, 0).isEmpty())
    }
}
