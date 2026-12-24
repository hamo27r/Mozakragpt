package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceQuizEngineTest {
    @Test
    fun generatesClozeQuestionsFromSourceAndKeepsPageReference() {
        val source = """
            [صفحة 2] Osmosis is the movement of water across a selectively permeable membrane.
            [صفحة 4] Mitochondria produce ATP during cellular respiration in most eukaryotic cells.
            [صفحة 6] Ribosomes are responsible for protein synthesis in living cells.
            [صفحة 8] The nephron is the functional unit of the kidney in humans.
        """.trimIndent()

        val questions = SourceQuizEngine.generate(source, limit = 10)

        assertTrue(questions.isNotEmpty())
        assertTrue(questions.all { it.options.size == 4 })
        assertTrue(questions.all { it.correctAnswer in it.options })
        assertTrue(questions.all { it.prompt.contains("_____") })
        assertTrue(questions.all { it.page in setOf("2", "4", "6", "8") })
        assertTrue(questions.all { it.sourceSentence.contains(it.correctAnswer, ignoreCase = true) })
    }

    @Test
    fun neverCreatesQuestionsWithoutEnoughSourceTerms() {
        val source = "[صفحة 1] Osmosis moves water."
        assertTrue(SourceQuizEngine.generate(source).isEmpty())
    }

    @Test
    fun handlesEmptyTextAndNonPositiveLimit() {
        assertTrue(SourceQuizEngine.generate("", 5).isEmpty())
        assertTrue(SourceQuizEngine.generate("A sufficiently long sentence about osmosis and water movement. Another sufficiently long sentence about cells and membranes.", 0).isEmpty())
    }

    @Test
    fun questionOptionsAreUniqueAndSourceGrounded() {
        val source = """
            [صفحة 1] Osmosis is the movement of water across a selectively permeable membrane.
            [صفحة 2] Mitochondria produce ATP during cellular respiration in most eukaryotic cells.
            [صفحة 3] Ribosomes are responsible for protein synthesis in living cells.
            [صفحة 4] The nephron is the functional unit of the kidney in humans.
        """.trimIndent()

        SourceQuizEngine.generate(source).forEach { question ->
            assertEquals(4, question.options.distinct().size)
            assertTrue(question.options.all { option ->
                Regex("(?iu)(?<![\\p{L}\\p{N}])${Regex.escape(option)}(?![\\p{L}\\p{N}])")
                    .containsMatchIn(source)
            })
            assertFalse(question.sourceSentence.contains("_____"))
        }
    }
}
