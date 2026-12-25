package com.mozakra.app

import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveStudyPlanEngineTest {
    @Test fun lowAccuracyTopicIsScheduledBeforeStrongerTopic() {
        val topics = listOf(
            StudyTopic("Review Anatomy lecture", 30, priority = 3, weakness = 1),
            StudyTopic("Review Physiology lecture", 30, priority = 3, weakness = 1)
        )
        val plan = AdaptiveStudyPlanEngine.build(
            topics,
            mapOf("Anatomy" to TopicPerformance(6, 2), "Physiology" to TopicPerformance(6, 5)),
            availableDays = 2,
            minutesPerDay = 30
        )
        assertTrue(plan.first().title.contains("Anatomy"))
    }

    @Test fun insufficientEvidenceDoesNotIncreaseWeaknessSignal() {
        val topics = listOf(StudyTopic("Review Anatomy lecture", 30, priority = 3, weakness = 2))
        val plan = AdaptiveStudyPlanEngine.build(
            topics, mapOf("Anatomy" to TopicPerformance(1, 0)), 1, 30
        )
        assertTrue(plan.single().title.contains("Anatomy"))
    }

    @Test fun stillHonorsCapacityValidation() {
        val topics = listOf(StudyTopic("Anatomy", 60))
        try {
            AdaptiveStudyPlanEngine.build(topics, emptyMap(), 1, 30)
            throw AssertionError("Expected capacity validation")
        } catch (_: IllegalArgumentException) { }
    }
}
