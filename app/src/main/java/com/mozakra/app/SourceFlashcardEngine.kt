package com.mozakra.app

internal data class GeneratedSourceFlashcard(
    val front: String,
    val back: String,
    val page: String
)

/**
 * Builds simple cloze cards from imported lecture sentences.
 * Every answer retains its page reference; this is deterministic offline generation.
 */
internal object SourceFlashcardEngine {
    private val pageMarker = Regex("\\[صفحة (\\d+)\\]")
    private val sentenceSplit = Regex("[\\n.!?؟؛]+")
    private val tokenSplit = Regex("[^\\p{L}\\p{N}]+")

    fun generate(text: String, limit: Int = 20, arabic: Boolean = false): List<GeneratedSourceFlashcard> {
        if (text.isBlank() || limit <= 0) return emptyList()
        val candidates = text.split(Regex("(?=\\[صفحة \\d+\\])"))
            .flatMap { pageBlock ->
                val page = pageMarker.find(pageBlock)?.groupValues?.getOrNull(1) ?: "؟"
                pageMarker.replace(pageBlock, "").replace("[OCR]", "")
                    .split(sentenceSplit)
                    .map(String::trim)
                    .filter { it.length >= 35 }
                    .mapNotNull { sentence ->
                        val words = tokenSplit.split(sentence)
                            .filter { word ->
                                val normalized = normalizeStudyText(word)
                                normalized.length >= 4 &&
                                    !isStudyStopWord(normalized) &&
                                    normalized.any(Char::isLetter)
                            }
                        val answer = words.maxByOrNull { normalizeStudyText(it).length }
                            ?: return@mapNotNull null
                        val index = sentence.indexOf(answer, ignoreCase = true)
                        if (index < 0) return@mapNotNull null
                        val front = sentence.replaceRange(index, index + answer.length, "_____")
                        GeneratedSourceFlashcard(
                            front = "${if (arabic) "أكمل العبارة: " else "Complete the statement: "}$front",
                            back = if (arabic) "$answer — المصدر: صفحة $page" else "$answer — Source: page $page",
                            page = page
                        )
                    }
            }
        return candidates.distinctBy { normalizeStudyText(it.front) to it.page }.take(limit)
    }
}
