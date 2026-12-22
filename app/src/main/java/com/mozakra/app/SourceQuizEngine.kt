package com.mozakra.app

/**
 * Creates conservative cloze-style practice questions from imported lecture text.
 * Every prompt is a verbatim source sentence with one source term blanked out.
 * Distractors are drawn only from other terms in the same imported document.
 * This is offline practice generation, not a claim of expert-authored exam questions.
 */
internal data class SourceQuizQuestion(
    val page: String,
    val prompt: String,
    val options: List<String>,
    val correctAnswer: String,
    val sourceSentence: String
)

internal object SourceQuizEngine {
    private val pageMarker = Regex("\\[صفحة (\\d+)\\]")
    private val sentenceSplit = Regex("[\\n.!?؟؛]+")
    private val tokenPattern = Regex("[\\p{L}][\\p{L}\\p{M}]{3,}")
    private val stopWords = setOf(
        "about", "after", "again", "also", "among", "because", "before", "being",
        "between", "could", "does", "during", "each", "from", "have", "into",
        "more", "most", "other", "over", "same", "some", "such", "than", "that",
        "their", "there", "these", "they", "this", "those", "through", "under",
        "very", "were", "which", "while", "with", "within", "would",
        "التي", "الذي", "الذين", "اللاتي", "على", "الى", "إلى", "هذا", "هذه",
        "ذلك", "تلك", "كما", "حيث", "عند", "بعد", "قبل", "بين", "خلال", "منها",
        "عليها", "يمكن", "يكون", "تكون", "كانت", "هناك", "وهي", "وهو"
    )

    private data class Sentence(val page: String, val text: String, val answer: String)

    fun generate(sourceText: String, limit: Int = 10): List<SourceQuizQuestion> {
        if (sourceText.isBlank() || limit <= 0) return emptyList()

        val sentences = sourceText.split(Regex("(?=\\[صفحة \\d+\\])"))
            .flatMap { pageBlock ->
                val page = pageMarker.find(pageBlock)?.groupValues?.getOrNull(1) ?: "؟"
                val body = pageMarker.replace(pageBlock, "").replace("[OCR]", "")
                sentenceSplit.split(body)
                    .map(String::trim)
                    .filter { it.length >= 45 }
                    .mapNotNull { sentence ->
                        val terms = tokenPattern.findAll(sentence)
                            .map { it.value }
                            .filter { normalizeStudyText(it) !in stopWords }
                            .distinctBy(::normalizeStudyText)
                        val answer = terms.maxWithOrNull(
                            compareBy<String> { normalizeStudyText(it).length }
                                .thenBy { normalizeStudyText(it) }
                        ) ?: return@mapNotNull null
                        Sentence(page, sentence, answer)
                    }
            }
        if (sentences.size < 2) return emptyList()

        val frequencies = sentences.flatMap { sentence ->
            tokenPattern.findAll(sentence.text).map { normalizeStudyText(it.value) }.toList()
        }.groupingBy { it }.eachCount()

        val allTerms = frequencies.entries
            .filter { it.key.length >= 4 && it.key !in stopWords }
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }

        return sentences.mapNotNull { sentence ->
            val answerKey = normalizeStudyText(sentence.answer)
            val distractors = allTerms.asSequence()
                .filter { it != answerKey }
                .filterNot { candidate ->
                    Regex("(?iu)(?<![\\p{L}\\p{N}])${Regex.escape(candidate)}(?![\\p{L}\\p{N}])")
                        .containsMatchIn(sentence.text)
                }
                .distinct()
                .take(3)
                .toList()
            if (distractors.size < 3) return@mapNotNull null

            val blankPattern = Regex(
                "(?iu)(?<![\\p{L}\\p{N}])${Regex.escape(sentence.answer)}(?![\\p{L}\\p{N}])"
            )
            val prompt = blankPattern.replace(sentence.text, "_____")
            if (prompt == sentence.text) return@mapNotNull null

            val optionPairs = (distractors + answerKey).distinct().take(4)
            if (optionPairs.size != 4) return@mapNotNull null
            val ordered = optionPairs.sortedBy { (it.hashCode() xor sentence.text.hashCode()) }
            SourceQuizQuestion(
                page = sentence.page,
                prompt = prompt,
                options = ordered,
                correctAnswer = answerKey,
                sourceSentence = sentence.text
            )
        }.distinctBy { it.page to it.prompt }
            .take(limit)
    }
}
