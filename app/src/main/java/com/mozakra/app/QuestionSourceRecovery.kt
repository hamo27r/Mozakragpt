package com.mozakra.app

internal data class RecoveredSource(
    val page: String,
    val excerpt: String,
    val matchedTerms: Int,
    val confidence: Int
)

/**
 * Finds a likely supporting passage in the student's imported lecture.
 * It deliberately returns null when the lexical evidence is weak rather than
 * inventing a page number or pretending semantic certainty.
 */
internal object QuestionSourceRecovery {
    private val pageMarker = Regex("\\[صفحة (\\d+)\\]")
    private val tokenPattern = Regex("[\\p{L}][\\p{L}\\p{M}]{2,}")
    private val stopWords = setOf(
        "the", "and", "for", "that", "with", "which", "what", "when", "where", "from",
        "this", "these", "those", "into", "does", "your", "have", "are", "was", "were",
        "ما", "ماذا", "كيف", "أي", "التي", "الذي", "من", "في", "على", "عن", "إلى",
        "هو", "هي", "هذا", "هذه", "ذلك", "تكون", "يكون", "ماهي", "الأساسية"
    )

    private data class PageText(val page: String, val text: String, val terms: Set<String>)

    fun find(questionText: String, explanation: String, sourceText: String): RecoveredSource? {
        if (questionText.isBlank() || sourceText.isBlank()) return null
        val queryTerms = terms("$questionText $explanation")
        if (queryTerms.size < 2) return null

        val pages = sourceText.split(Regex("(?=\\[صفحة \\d+\\])"))
            .mapNotNull { block ->
                val page = pageMarker.find(block)?.groupValues?.getOrNull(1) ?: return@mapNotNull null
                val body = pageMarker.replace(block, "").replace("[OCR]", "").trim()
                if (body.length < 40) return@mapNotNull null
                PageText(page, body, terms(body))
            }

        val best = pages.mapNotNull { page ->
            val overlap = queryTerms.intersect(page.terms)
            if (overlap.size < 2) null else page to overlap
        }.maxWithOrNull(
            compareBy<Pair<PageText, Set<String>>> { it.second.size }
                .thenBy { it.second.size.toDouble() / queryTerms.size }
        ) ?: return null

        val ratio = best.second.size.toDouble() / queryTerms.size.coerceAtLeast(1)
        if (best.second.size < 3 || ratio < 0.18) return null
        val confidence = (ratio * 100).toInt().coerceIn(0, 100)
        val excerpt = best.first.text
            .split(Regex("[\\n.!?؟؛]+"))
            .map(String::trim)
            .filter { it.length >= 30 && terms(it).intersect(best.second).size >= 2 }
            .maxByOrNull { terms(it).intersect(best.second).size }
            ?.take(420) ?: best.first.text.take(420)

        return RecoveredSource(best.first.page, excerpt, best.second.size, confidence)
    }

    private fun terms(text: String): Set<String> = tokenPattern.findAll(text)
        .map { normalizeStudyText(it.value) }
        .filter { it.length >= 3 && it !in stopWords && !isStudyStopWord(it) }
        .toSet()
}
