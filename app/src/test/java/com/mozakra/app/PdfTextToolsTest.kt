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
    fun plainTextImportAddsPageReferenceAndTrimsWhitespace() {
        assertEquals(
            "[صفحة 1]\nOsmosis moves water across a selectively permeable membrane.",
            preparePlainTextSource("  Osmosis moves water across a selectively permeable membrane.  ")
        )
    }

    @Test
    fun plainTextImportRespectsCharacterLimit() {
        assertEquals("[صفحة 1]\nABCDE", preparePlainTextSource("ABCDEFGHIJ", maxChars = 5))
    }

    @Test
    fun plainTextImportHandlesBlankTextAndRejectsInvalidLimit() {
        assertEquals("", preparePlainTextSource("  \n "))
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            preparePlainTextSource("content", maxChars = 0)
        }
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

class SpacedRepetitionTest {
    @Test
    fun againSchedulesShortRetryAndResetsRepetitions() {
        val result = SpacedRepetition.schedule(0, 1_000L, 8, 4, 2.4)
        assertEquals(0, result.intervalDays)
        assertEquals(0, result.repetitions)
        assertEquals(601_000L, result.dueAt)
        assertEquals(2.2, result.easeFactor, 0.0001)
    }

    @Test
    fun goodUsesProgressiveIntervals() {
        val first = SpacedRepetition.schedule(2, 0L, 0, 0, 2.5)
        val second = SpacedRepetition.schedule(2, 0L, first.intervalDays, first.repetitions, first.easeFactor)
        val third = SpacedRepetition.schedule(2, 0L, second.intervalDays, second.repetitions, second.easeFactor)
        assertEquals(1, first.intervalDays)
        assertEquals(3, second.intervalDays)
        assertTrue(third.intervalDays > second.intervalDays)
        assertEquals(3, third.repetitions)
    }

    @Test
    fun easyIncreasesEaseAndSchedulesLongerThanGood() {
        val good = SpacedRepetition.schedule(2, 0L, 3, 2, 2.5)
        val easy = SpacedRepetition.schedule(3, 0L, 3, 2, 2.5)
        assertTrue(easy.easeFactor > good.easeFactor)
        assertTrue(easy.intervalDays > good.intervalDays)
    }

    @Test
    fun invalidRatingIsRejected() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            SpacedRepetition.schedule(4, 0L, 0, 0, 2.5)
        }
    }
}


class SpeechChunkingTest {
    @Test
    fun splitsLongLectureIntoBoundedChunksWithoutLosingText() {
        val source = (1..40).joinToString(" ") { "Sentence number $it explains an important concept." }
        val chunks = splitTextForSpeech(source, maxChars = 80)
        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.all { it.length <= 80 })
        assertEquals(
            source.replace(Regex("\\s+"), " "),
            chunks.joinToString(" ").replace(Regex("\\s+"), " ")
        )
    }

    @Test
    fun keepsArabicSentenceBoundariesAndParagraphs() {
        val chunks = splitTextForSpeech("الأسموزية انتقال الماء. الضغط الأسموزي مهم.\\nالترشيح عملية مختلفة.", 100)
        assertEquals(3, chunks.size)
        assertTrue(chunks[0].startsWith("الأسموزية"))
    }

    @Test
    fun hardSplitsAnUnusuallyLongToken() {
        val chunks = splitTextForSpeech("x".repeat(101), maxChars = 25)
        assertEquals(listOf(25, 25, 25, 25, 1), chunks.map { it.length })
    }

    @Test
    fun returnsNoChunksForBlankTextAndRejectsInvalidLimit() {
        assertTrue(splitTextForSpeech("  ").isEmpty())
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            splitTextForSpeech("text", 0)
        }
    }
}
