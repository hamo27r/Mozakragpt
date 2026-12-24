package com.mozakra.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyTextNormalizationTest {
    @Test
    fun recognizesArabicStopWordsAcrossAlefAndDiacriticVariants() {
        assertTrue(isStudyStopWord("إِلَى"))
        assertTrue(isStudyStopWord("أن"))
        assertTrue(isStudyStopWord("الى"))
        assertFalse(isStudyStopWord("غشاء"))
        assertFalse(isStudyStopWord("mitochondria"))
    }

    @Test
    fun passageRetrievalIgnoresArabicConnectorsButKeepsScientificTerms() {
        val source = "[صفحة 7] الغشاء البلازمي ينظم انتقال الماء والمواد عبر الخلية ويحافظ على الاتزان الداخلي."
        val result = StudyContentEngine.retrieve(source, "في الغشاء البلازمي وإلى الماء", limit = 4)

        assertTrue(result.isNotEmpty())
        assertTrue(result.first().matchedTerms.contains("الغشاء"))
        assertTrue(result.first().matchedTerms.contains("البلازمي"))
        assertTrue(result.first().matchedTerms.contains("الماء"))
        assertFalse(result.first().matchedTerms.contains("في"))
        assertFalse(result.first().matchedTerms.contains("الى"))
    }

    @Test
    fun summaryStillFindsMeaningfulArabicTermsAfterFilteringConnectors() {
        val source = "[صفحة 2] الغشاء البلازمي ينظم انتقال المواد ويحافظ على الاتزان الداخلي داخل الخلية الحية."
        val summary = buildLocalPdfSummary(source)

        assertTrue(summary.contains("صفحة 2"))
        assertTrue(summary.contains("الغشاء البلازمي"))
    }
}
