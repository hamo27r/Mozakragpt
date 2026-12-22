package com.mozakra.app

private val comparisonPageMarker = Regex("\\[صفحة (\\d+)\\]")
private val comparisonSplit = Regex("[^\\p{L}\\p{N}]+")
private val comparisonSentenceSplit = Regex("[\\n.!?؟؛]+")

internal data class ComparisonEvidence(
    val page: String,
    val text: String
)

internal data class LectureComparison(
    val overlapPercent: Int,
    val sharedTopics: List<String>,
    val firstOnlyTopics: List<String>,
    val secondOnlyTopics: List<String>,
    val firstEvidence: List<ComparisonEvidence>,
    val secondEvidence: List<ComparisonEvidence>
)

/**
 * Offline lexical comparison. It reports repeated and document-specific terms,
 * with excerpts and page labels. It does not claim semantic/AI understanding.
 */
internal object LectureComparisonEngine {
    fun compare(firstText: String, secondText: String, limit: Int = 8): LectureComparison? {
        if (firstText.isBlank() || secondText.isBlank() || limit <= 0) return null

        val firstCounts = termCounts(firstText)
        val secondCounts = termCounts(secondText)
        if (firstCounts.isEmpty() || secondCounts.isEmpty()) return null

        val firstTerms = firstCounts.keys
        val secondTerms = secondCounts.keys
        val union = firstTerms union secondTerms
        val shared = firstTerms intersect secondTerms
        val overlap = ((shared.size.toDouble() / union.size.coerceAtLeast(1)) * 100.0)
            .toInt().coerceIn(0, 100)

        val firstOnly = firstTerms - secondTerms
        val secondOnly = secondTerms - firstTerms
        val sharedRanked = shared.sortedWith(
            compareByDescending<String> { (firstCounts[it] ?: 0) + (secondCounts[it] ?: 0) }
                .thenBy { it }
        ).take(limit)
        val firstRanked = firstOnly.sortedWith(
            compareByDescending<String> { firstCounts[it] ?: 0 }.thenBy { it }
        ).take(limit)
        val secondRanked = secondOnly.sortedWith(
            compareByDescending<String> { secondCounts[it] ?: 0 }.thenBy { it }
        ).take(limit)

        return LectureComparison(
            overlapPercent = overlap,
            sharedTopics = sharedRanked,
            firstOnlyTopics = firstRanked,
            secondOnlyTopics = secondRanked,
            firstEvidence = evidenceFor(firstText, firstOnly, limit = 3),
            secondEvidence = evidenceFor(secondText, secondOnly, limit = 3)
        )
    }

    private fun termCounts(text: String): Map<String, Int> =
        comparisonSplit.split(normalizeStudyText(text))
            .asSequence()
            .filter { it.length >= 3 && !isStudyStopWord(it) && it.any(Char::isLetter) }
            .groupingBy { it }
            .eachCount()

    private fun evidenceFor(
        text: String,
        distinctiveTerms: Set<String>,
        limit: Int
    ): List<ComparisonEvidence> {
        if (distinctiveTerms.isEmpty()) return emptyList()
        return text.split(Regex("(?=\\[صفحة \\d+\\])"))
            .flatMap { pageBlock ->
                val page = comparisonPageMarker.find(pageBlock)?.groupValues?.getOrNull(1) ?: "؟"
                comparisonPageMarker.replace(pageBlock, "")
                    .replace("[OCR]", "")
                    .split(comparisonSentenceSplit)
                    .map(String::trim)
                    .filter { it.length >= 30 }
                    .map { sentence ->
                        val tokens = comparisonSplit.split(normalizeStudyText(sentence)).toSet()
                        val matches = tokens.intersect(distinctiveTerms).size
                        ComparisonEvidence(page, sentence) to matches
                    }
            }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<ComparisonEvidence, Int>> { it.second }
                .thenBy { it.first.page.toIntOrNull() ?: Int.MAX_VALUE })
            .distinctBy { it.first.page to normalizeStudyText(it.first.text) }
            .take(limit)
            .map { it.first }
    }
}
