package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class StudyPlanEngineTest {
    @Test
    fun createsTasksWithinDailyTimeBudget() {
        val plan = StudyPlanEngine.build(
            topics = listOf(
                StudyTopic("Anatomy", 90, priority = 3, weakness = 4),
                StudyTopic("Physiology", 60, priority = 2, weakness = 2)
            ),
            availableDays = 3,
            minutesPerDay = 60
        )
        assertEquals(150, plan.sumOf { it.durationMinutes })
        assertTrue(plan.groupBy { it.dayIndex }.values.all { day -> day.sumOf { it.durationMinutes } <= 60 })
    }

    @Test
    fun splitsLongTopicAcrossDaysWithoutLosingMinutes() {
        val plan = StudyPlanEngine.build(
            listOf(StudyTopic("Biochemistry", 130)),
            availableDays = 3,
            minutesPerDay = 50
        )
        assertEquals(130, plan.sumOf { it.durationMinutes })
        assertEquals(3, plan.map { it.dayIndex }.distinct().size)
    }

    @Test
    fun schedulesHigherPriorityAndWeakTopicsFirst() {
        val plan = StudyPlanEngine.build(
            listOf(
                StudyTopic("Strong topic", 30, priority = 1, weakness = 1),
                StudyTopic("Weak topic", 30, priority = 5, weakness = 5)
            ),
            availableDays = 2,
            minutesPerDay = 30
        )
        assertEquals("Weak topic", plan.first().title)
    }

    @Test
    fun emptyTopicsProduceEmptyPlan() {
        assertTrue(StudyPlanEngine.build(emptyList(), 7, 90).isEmpty())
    }

    @Test
    fun rejectsInvalidTimeAndTopicData() {
        assertThrows(IllegalArgumentException::class.java) {
            StudyPlanEngine.build(listOf(StudyTopic("Anatomy", 30)), 0, 60)
        }
        assertThrows(IllegalArgumentException::class.java) {
            StudyPlanEngine.build(listOf(StudyTopic("Anatomy", 30)), 7, 5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            StudyPlanEngine.build(listOf(StudyTopic("", 30)), 7, 60)
        }
    }
}
