package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LectureComparisonEngineTest {
    @Test
    fun reportsSharedAndDocumentSpecificTerms() {
        val first = "[صفحة 1]\nOsmosis moves water across membrane. Filtration depends on pressure and membrane."
        val second = "[صفحة 2]\nOsmosis moves water across membrane. Diffusion depends on concentration gradient."
        val result = LectureComparisonEngine.compare(first, second)

        assertNotNull(result)
        assertTrue("osmosis" in result!!.sharedTopics)
        assertTrue("filtration" in result.firstOnlyTopics)
        assertTrue("diffusion" in result.secondOnlyTopics)
        assertEquals(2, result.firstEvidence.first().page.toInt())
    }

    @Test
    fun retainsArabicTermsAndPageEvidence() {
        val first = "[صفحة 4]\nالضغط الاسموزي يعتمد على تركيز المحلول عبر الغشاء شبه المنفذ."
        val second = "[صفحة 7]\nالانتشار يعتمد على فرق التركيز وحركة الجزيئات عبر الغشاء."
        val result = LectureComparisonEngine.compare(first, second)

        assertNotNull(result)
        assertTrue(result!!.firstOnlyTopics.isNotEmpty())
        assertTrue(result.secondEvidence.all { it.page == "7" })
    }

    @Test
    fun returnsNullForBlankOrUninformativeSources() {
        assertNull(LectureComparisonEngine.compare("", "some useful content"))
        assertNull(LectureComparisonEngine.compare("the and for", "the and for"))
        assertNull(LectureComparisonEngine.compare("some useful content", "some useful content", limit = 0))
    }

    @Test
    fun overlapIsBoundedAndIdenticalSourcesHaveFullOverlap() {
        val source = "[صفحة 1]\nMitochondria produce energy through cellular respiration."
        val result = LectureComparisonEngine.compare(source, source)

        assertEquals(100, result!!.overlapPercent)
        assertTrue(result.overlapPercent in 0..100)
        assertTrue(result.firstOnlyTopics.isEmpty())
        assertTrue(result.secondOnlyTopics.isEmpty())
    }
}
