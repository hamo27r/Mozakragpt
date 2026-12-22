package com.mozakra.app

private val arabicDiacritics = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
private val alefVariants = Regex("[أإآ]")

/** Normalizes Arabic and Latin text consistently for local document search. */
internal fun normalizeStudyText(value: String): String =
    value.lowercase()
        .replace(arabicDiacritics, "")
        .replace(alefVariants, "ا")
        .replace("ى", "ي")

/**
 * Builds a short extractive overview from imported document text.
 * Page markers are retained so students can return to the source.
 */
internal fun buildLocalPdfSummary(text: String): String {
    val stopWords = setOf(
        "the", "and", "for", "with", "from", "that", "this", "are", "was", "were",
        "have", "has", "into", "their", "there", "which", "when", "where", "what",
        "من", "في", "على", "الى", "إلى", "عن", "هو", "هي", "هذا", "هذه", "ذلك",
        "التي", "الذي", "كما", "مع", "كان", "تكون", "يكون", "بين", "بعد", "قبل"
    )
    val sentences = text.split(Regex("(?=\\[صفحة \\d+\\])|[\\n.!?؟؛]+"))
        .map { it.replace("[OCR]", "").trim() }
        .filter { it.length >= 35 }
        .mapIndexed { index, sentence ->
            val page = Regex("\\[صفحة (\\d+)\\]").find(sentence)?.groupValues?.get(1) ?: "؟"
            val body = sentence.replace(Regex("^\\[صفحة \\d+\\]"), "").trim()
            val words = normalizeStudyText(body)
                .split(Regex("[^\\p{L}\\p{N}]+"))
                .filter { it.length > 2 && it !in stopWords }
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
 * Finds the best matching source passages using normalized word matches.
 * This is deliberately local keyword retrieval, not an AI-generated answer.
 */
internal fun searchPdfPassages(text: String, question: String): String {
    val keywords = normalizeStudyText(question)
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.length > 1 }
        .distinct()
    if (keywords.isEmpty()) return "اكتب سؤالًا أوضح يحتوي على كلمات من المحاضرة."

    val pages = text.split(Regex("(?=\\[صفحة \\d+\\])"))
    val ranked = pages.flatMap { pageBlock ->
        val pageNumber = Regex("\\[صفحة (\\d+)\\]").find(pageBlock)?.groupValues?.get(1) ?: "؟"
        val body = pageBlock.replace(Regex("^\\[صفحة \\d+\\]"), "")
        body.split(Regex("[\\n.!?؟؛]+"))
            .map { it.trim() }
            .filter { it.length >= 25 }
            .map { passage ->
                val normalized = normalizeStudyText(passage)
                Triple(passage, pageNumber, keywords.count { normalized.contains(it) })
            }
    }.filter { it.third > 0 }
        .sortedByDescending { it.third }
        .take(4)

    return if (ranked.isEmpty()) {
        "لم يتم العثور على مقطع مطابق في النص المستخرج. جرّب كلمات مختلفة."
    } else {
        ranked.joinToString("\n\n") { "صفحة ${it.second}: ${it.first.take(700)}" }
    }
}
