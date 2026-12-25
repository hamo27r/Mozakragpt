package com.mozakra.app

/**
 * Builds deterministic, source-grounded multiple-choice checks from a lesson's
 * own bilingual examples. Distractors never come from another course.
 */
data class LanguageQuizQuestion(
    val id: String,
    val prompt: String,
    val choices: List<String>,
    val correctAnswer: String,
    val explanation: String
)

object LanguageQuizEngine {
    fun buildQuestions(lesson: LanguageLesson): List<LanguageQuizQuestion> {
        val examples = lesson.examples
            .map { (phrase, meaning) -> phrase.trim() to meaning.trim() }
            .filter { it.first.isNotEmpty() && it.second.isNotEmpty() }
            .distinctBy { it.first }

        if (examples.size < 2) return emptyList()

        return examples.mapIndexed { index, (phrase, meaning) ->
            val rawChoices = listOf(meaning) + examples.map { it.second }
                .filter { it != meaning }.distinct().take(3)
            val shift = (index + 1) % rawChoices.size
            val choices = rawChoices.drop(shift) + rawChoices.take(shift)
            LanguageQuizQuestion(
                id = "${lesson.id}_quiz_$index",
                prompt = phrase,
                choices = choices,
                correctAnswer = meaning,
                explanation = "$phrase = $meaning"
            )
        }.filter { question ->
            question.choices.size >= 2 && question.correctAnswer in question.choices
        }
    }

    fun isCorrect(question: LanguageQuizQuestion, selectedAnswer: String?): Boolean =
        selectedAnswer != null && selectedAnswer == question.correctAnswer
}
