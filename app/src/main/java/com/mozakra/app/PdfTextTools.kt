package com.mozakra.app

private val arabicDiacritics = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
private val alefVariants = Regex("[أإآ]")
private val studyStopWords = setOf(
    "the", "and", "for", "with", "from", "that", "this", "are", "was", "were",
    "have", "has", "into", "their", "there", "which", "when", "where", "what",
    "about", "after", "also", "among", "because", "before", "being", "between",
    "could", "does", "during", "each", "more", "most", "other", "over", "same",
    "some", "such", "than", "they", "those", "through", "under", "very", "while",
    "within", "would", "من", "في", "على", "الى", "عن", "هو", "هي", "هذا", "هذه",
    "ذلك", "تلك", "التي", "الذي", "الذين", "اللاتي", "كما", "مع", "كان", "كانت",
    "تكون", "يكون", "بين", "بعد", "قبل", "خلال", "حيث", "عند", "منها",
    "عليها", "يمكن", "هناك", "وهي", "وهو", "ان", "إن", "أن", "او", "أو", "ثم",
    "قد", "كل", "لم", "لن", "لا", "ما"
).map(::normalizeStudyText).toSet()

/** Normalizes Arabic and Latin text consistently for local document search. */
internal fun normalizeStudyText(value: String): String =
    value.lowercase()
        .replace(arabicDiacritics, "")
        .replace(alefVariants, "ا")
        .replace("ى", "ي")

/** True when a normalized token is a common connector rather than a study concept. */
internal fun isStudyStopWord(token: String): Boolean =
    normalizeStudyText(token) in studyStopWords

/**
 * Wraps imported plain text in the same page-reference format used by PDF extraction.
 * The cap keeps very large text files from overwhelming local processing and the UI.
 */
internal fun preparePlainTextSource(rawText: String, maxChars: Int = 100_000): String {
    require(maxChars > 0) { "Maximum text length must be positive" }
    val body = rawText.take(maxChars).trim()
    return if (body.isBlank()) "" else "[صفحة 1]\n$body"
}

/**
 * Builds a short extractive overview from imported document text.
 * Page markers are retained so students can return to the source.
 */
internal fun buildLocalPdfSummary(text: String): String {
    val sentences = text.split(Regex("(?=\\[صفحة \\d+\\])|[\\n.!?؟؛]+"))
        .map { it.replace("[OCR]", "").trim() }
        .filter { it.length >= 35 }
        .mapIndexed { index, sentence ->
            val page = Regex("\\[صفحة (\\d+)\\]").find(sentence)?.groupValues?.get(1) ?: "؟"
            val body = sentence.replace(Regex("^\\[صفحة \\d+\\]"), "").trim()
            val words = normalizeStudyText(body)
                .split(Regex("[^\\p{L}\\p{N}]+"))
                .filter { it.length > 2 && !isStudyStopWord(it) }
            Triple(index, page, Pair(body, words))
        }
        .filter { it.third.second.size >= 4 }
    if (sentences.isEmpty()) return "لم نعثر على جمل كافية لتكوين ملخص أولي."
    val frequencies = sentences.flatMap { it.third.second }.groupingBy { it }.eachCount()
    val ranked = sentences.map { item ->
        val words = item.third.second
        val score = words.sumOf { 1.0 / words.size.coerceAtLeast(1) * (frequencies[it] ?: 1) }
        item to score
    }.sortedByDescending { it.second }.take(6).sortedBy { it.first.first }
    return ranked.mapIndexed { index, pair ->
        "${index + 1}. صفحة ${pair.first.second}: ${pair.first.third.first}"
    }.joinToString("\n\n")
}

/**
 * Returns ranked, source-grounded excerpts with page references.
 * This is offline retrieval, not an AI-generated answer.
 */
internal fun searchPdfPassages(text: String, question: String): String {
    if (normalizeStudyText(question).split(Regex("[^\\p{L}\\p{N}]+"))
            .none { it.length > 1 }) {
        return "اكتب سؤالًا أوضح يحتوي على كلمات من المحاضرة."
    }

    val ranked = StudyContentEngine.retrieve(text, question, limit = 4)
    return if (ranked.isEmpty()) {
        "لم يتم العثور على مقطع مطابق في النص المستخرج. جرّب كلمات مختلفة."
    } else {
        ranked.joinToString("\n\n") { "صفحة ${it.page}: ${it.text.take(700)}" }
    }
}


/**
 * Splits long study text into TTS-safe chunks without dropping words.
 * Paragraph and sentence boundaries are preferred; a hard split is used only
 * when a single token exceeds the requested engine limit.
 */
internal fun splitTextForSpeech(text: String, maxChars: Int = 3_000): List<String> {
    require(maxChars > 0) { "Maximum speech chunk length must be positive." }
    val normalized = text.trim()
    if (normalized.isEmpty()) return emptyList()
    val chunks = mutableListOf<String>()
    var current = StringBuilder()

    fun flush() {
        if (current.isNotEmpty()) {
            chunks += current.toString().trim()
            current = StringBuilder()
        }
    }

    normalized.split(Regex("\\n+")).forEach { paragraph ->
        paragraph.split(Regex("(?<=[.!?؟؛])\\s+")).forEach { sentence ->
            val part = sentence.trim()
            if (part.isEmpty()) return@forEach
            if (part.length > maxChars) {
                flush()
                part.chunked(maxChars).forEach { chunks += it }
            } else if (current.isEmpty()) {
                current.append(part)
            } else if (current.length + 1 + part.length <= maxChars) {
                current.append(' ').append(part)
            } else {
                flush()
                current.append(part)
            }
            // Emit each sentence as its own TTS chunk; never merge sentence boundaries.
            flush()
        }
        // Paragraph boundaries are preserved because each paragraph is flushed independently.
        flush()
    }
    flush()
    return chunks
}
