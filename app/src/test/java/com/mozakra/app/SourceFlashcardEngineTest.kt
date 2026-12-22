package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceFlashcardEngineTest {
    @Test
    fun createsClozeCardsWithPageReferences() {
        val source = "[صفحة 3]\nOsmosis describes movement of water through a selectively permeable membrane."
        val cards = SourceFlashcardEngine.generate(source)

        assertEquals(1, cards.size)
        assertTrue(cards.first().front.contains("_____"))
        assertTrue(cards.first().back.contains("page 3"))
        assertEquals("3", cards.first().page)
    }

    @Test
    fun supportsArabicSourceText() {
        val source = "[صفحة 8]\nالضغط الاسموزي يعتمد على تركيز المحلول عبر الغشاء شبه المنفذ."
        val cards = SourceFlashcardEngine.generate(source)

        assertTrue(cards.isNotEmpty())
        assertTrue(cards.first().front.contains("_____"))
        assertTrue(cards.first().back.contains("page 8"))
    }

    @Test
    fun localizesArabicCardPromptAndSourceLabel() {
        val source = "[صفحة 5]\nالضغط الاسموزي يعتمد على تركيز المحلول عبر الغشاء شبه المنفذ."
        val cards = SourceFlashcardEngine.generate(source, arabic = true)

        assertTrue(cards.first().front.startsWith("أكمل العبارة:"))
        assertTrue(cards.first().back.contains("المصدر: صفحة 5"))
    }

    @Test
    fun ignoresBlankOrTooShortSourcesAndRespectsLimit() {
        assertTrue(SourceFlashcardEngine.generate("").isEmpty())
        assertTrue(SourceFlashcardEngine.generate("[صفحة 1]\nWater moves.").isEmpty())
        val source = (1..5).joinToString("\n") {
            "[صفحة $it]\nMitochondria produce cellular energy through aerobic respiration."
        }
        assertEquals(2, SourceFlashcardEngine.generate(source, limit = 2).size)
    }
}
