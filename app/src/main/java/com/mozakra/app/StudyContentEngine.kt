package com.mozakra.app

import kotlin.math.ln
import kotlin.math.sqrt

/**
 * A source-grounded passage extracted from an imported document.
 * The page label is retained so every answer excerpt can be traced to its source.
 */
internal data class StudySourcePassage(
    val page: String,
    val text: String,
    val matchedTerms: Set<String>,
    val relevance: Double
)

/**
 * Lightweight offline retrieval for when no authenticated AI service is configured.
 * This ranks source excerpts; it does not invent an answer or claim to be an AI tutor.
 */
internal object StudyContentEngine {
    private val pageMarker = Regex("\\[صفحة (\\d+)\\]")
    private val tokenPattern = Regex("[^\\p{L}\\p{N}]+")

    private val stopWords = setOf(
        "the", "and", "for", "with", "from", "that", "this", "are", "was", "were",
        "have", "has", "into", "their", "there", "which", "when", "where", "what",
        "من", "في", "على", "الى", "عن", "هو", "هي", "هذا", "هذه", "ذلك",
        "التي", "الذي", "كما", "مع", "كان", "تكون", "يكون", "بين", "بعد", "قبل"
    )

    fun retrieve(text: String, query: String, limit: Int = 4): List<StudySourcePassage> {
        if (text.isBlank() || query.isBlank() || limit <= 0) return emptyList()

        val queryTerms = terms(query).filter { it.length > 1 && it !in stopWords }.toSet()
        if (queryTerms.isEmpty()) return emptyList()

        val pages = text.split(Regex("(?=\\[صفحة \\d+\\])"))
        val candidates = pages.flatMap { block ->
            val page = pageMarker.find(block)?.groupValues?.getOrNull(1) ?: "؟"
            val body = pageMarker.replace(block, "").replace("[OCR]", "")
            body.split(Regex("[\\n.!?؟؛]+"))
                .map(String::trim)
                .filter { it.length >= 25 }
                .map { passage ->
                    val passageTerms = terms(passage).filter { it.length > 1 && it !in stopWords }
                    val matched = queryTerms.intersect(passageTerms.toSet())
                    StudySourcePassage(page, passage, matched, 0.0)
                }
        }.filter { it.matchedTerms.isNotEmpty() }

        if (candidates.isEmpty()) return emptyList()

        val documentFrequency = queryTerms.associateWith { term ->
            candidates.count { term in it.matchedTerms }
        }
        return candidates
            .map { candidate ->
                val weighted = candidate.matchedTerms.sumOf { term ->
                    ln((candidates.size + 1.0) / ((documentFrequency[term] ?: 0) + 1.0)) + 1.0
                }
                val normalized = weighted / sqrt(candidate.matchedTerms.size.toDouble().coerceAtLeast(1.0))
                candidate.copy(relevance = normalized)
            }
            .distinctBy { it.page to normalizeStudyText(it.text) }
            .sortedWith(compareByDescending<StudySourcePassage> { it.relevance }.thenBy { it.page.toIntOrNull() ?: Int.MAX_VALUE })
            .take(limit)
    }

    private fun terms(value: String): List<String> =
        normalizeStudyText(value).split(tokenPattern).filter(String::isNotBlank)
}
