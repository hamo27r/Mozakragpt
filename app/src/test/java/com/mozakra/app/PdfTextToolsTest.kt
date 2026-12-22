package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfTextToolsTest {
    @Test
    fun normalizesArabicAlefYaAndDiacritics() {
        assertEquals("الي يسير", normalizeStudyText("إِلَى يَسِير"))
    }

    @Test
    fun searchMatchesArabicDiacriticsAndReturnsPageNumber() {
        val source = "[صفحة 3] تتكون الخلية من غشاء بلازمي ينظم مرور المواد والماء داخل الخلية."
        val result = searchPdfPassages(source, "غِشاء بلازمي")
        assertTrue(result.contains("صفحة 3"))
        assertTrue(result.contains("غشاء بلازمي"))
    }

    @Test
    fun searchIsCaseInsensitiveForEnglish() {
        val source = "[صفحة 2] Osmosis is the movement of water across a selectively permeable membrane."
        val result = searchPdfPassages(source, "OSMOSIS MEMBRANE")
        assertTrue(result.contains("صفحة 2"))
        assertTrue(result.contains("Osmosis"))
    }

    @Test
    fun searchHandlesEmptyAndUnmatchedQueries() {
        assertEquals(
            "اكتب سؤالًا أوضح يحتوي على كلمات من المحاضرة.",
            searchPdfPassages("Any useful source text is here.", "؟ !!!")
        )
        assertEquals(
            "لم يتم العثور على مقطع مطابق في النص المستخرج. جرّب كلمات مختلفة.",
            searchPdfPassages("[صفحة 1] The cell membrane controls movement of molecules.", "mitochondria")
        )
    }

    @Test
    fun searchReturnsAtMostFourMatchingPassages() {
        val source = (1..6).joinToString("\n") { page ->
            "[صفحة $page] Osmosis moves water across membranes and maintains cell balance."
        }
        val result = searchPdfPassages(source, "osmosis")
        assertEquals(4, Regex("صفحة \\d+:").findAll(result).count())
    }

    @Test
    fun summaryKeepsSourcePageReferencesAndOmitsOcrMarker() {
        val source = "[صفحة 4][OCR] The cell membrane regulates transport of substances and helps maintain homeostasis."
        val summary = buildLocalPdfSummary(source)
        assertTrue(summary.contains("صفحة 4"))
        assertTrue(summary.contains("cell membrane"))
        assertFalse(summary.contains("[OCR]"))
    }

    @Test
    fun summaryReturnsHelpfulMessageForInsufficientText() {
        assertEquals(
            "لم نعثر على جمل كافية لتكوين ملخص أولي.",
            buildLocalPdfSummary("[صفحة 1] short text")
        )
    }
    @Test
    fun sourceRetrievalPreservesPageAndMatchedTerms() {
        val source = """
            [صفحة 2] Osmosis is the movement of water across a selectively permeable membrane.
            [صفحة 5] Mitochondria produce ATP during cellular respiration.
        """.trimIndent()
        val result = StudyContentEngine.retrieve(source, "osmosis water membrane")
        assertEquals(1, result.size)
        assertEquals("2", result.first().page)
        assertTrue(result.first().matchedTerms.contains("osmosis"))
        assertTrue(result.first().text.contains("selectively permeable"))
    }

    @Test
    fun sourceRetrievalDoesNotInventPassagesForUnmatchedQuestions() {
        val source = "[صفحة 1] The cell membrane controls movement of molecules."
        assertTrue(StudyContentEngine.retrieve(source, "embryonic gastrulation").isEmpty())
    }

    @Test
    fun sourceRetrievalHandlesBlankInputAndInvalidLimit() {
        assertTrue(StudyContentEngine.retrieve("", "osmosis").isEmpty())
        assertTrue(StudyContentEngine.retrieve("Some text about osmosis and water movement.", "osmosis", 0).isEmpty())
    }

}
