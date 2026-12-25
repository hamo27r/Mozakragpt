package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionSourceRecoveryTest {
    private val source = """
        [صفحة 2]
        Mitochondria are the main site of ATP production through cellular respiration.
        They contain an inner membrane with folds called cristae.
        [صفحة 5]
        Ribosomes translate messenger RNA to build polypeptide chains.
        Protein synthesis occurs on free ribosomes and rough endoplasmic reticulum.
    """.trimIndent()

    @Test fun findsRelevantLecturePageAndPassage() {
        val result = QuestionSourceRecovery.find(
            "What is the main site of ATP production?",
            "Mitochondria produce ATP through cellular respiration.", source
        )
        assertEquals("2", result?.page)
        assertTrue(result!!.excerpt.contains("ATP"))
        assertTrue(result.confidence >= 18)
    }

    @Test fun refusesWeakOrUnrelatedMatches() {
        assertNull(QuestionSourceRecovery.find(
            "How does the kidney regulate blood pressure?",
            "The nephron filters blood.", source
        ))
    }

    @Test fun ignoresTextWithoutReliablePageMarkers() {
        assertNull(QuestionSourceRecovery.find(
            "What is ATP production through cellular respiration?",
            "Mitochondria are involved.", "Mitochondria are the main site of ATP production."
        ))
    }
}
