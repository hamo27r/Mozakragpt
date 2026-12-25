package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeGapRadarTest {
    @Test fun smallSampleIsMarkedLowConfidenceAndNeedsReview() {
        val insight = KnowledgeGapRadar.analyze(mapOf("Anatomy" to TopicPerformance(1, 1))).single()
        assertEquals(TopicStudyState.NEEDS_REVIEW, insight.state)
        assertTrue(insight.evidenceLabel.contains("confidence is limited"))
    }

    @Test fun repeatedLowAccuracyIsPrioritizedAsMisconception() {
        val insight = KnowledgeGapRadar.analyze(mapOf("Physiology" to TopicPerformance(6, 2))).single()
        assertEquals(TopicStudyState.REPEATED_MISCONCEPTION, insight.state)
        assertEquals(33, insight.accuracyPercent)
    }

    @Test fun masteryRequiresRecentEnoughEvidenceAndEnoughAttempts() {
        assertEquals(TopicStudyState.RECENTLY_MASTERED,
            KnowledgeGapRadar.analyze(mapOf("Biochemistry" to TopicPerformance(5, 5))).single().state)
        assertEquals(TopicStudyState.NEEDS_REVIEW,
            KnowledgeGapRadar.analyze(mapOf("Biochemistry" to TopicPerformance(2, 2))).single().state)
    }

    @Test fun emptyTopicsAreIgnored() {
        assertTrue(KnowledgeGapRadar.analyze(mapOf(" " to TopicPerformance(2, 0))).isEmpty())
    }
}
