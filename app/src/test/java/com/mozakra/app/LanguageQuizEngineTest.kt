package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageQuizEngineTest {
    @Test fun buildsOneQuestionPerValidLessonExample() {
        LanguageLearningCatalog.lessons.forEach { lesson ->
            val questions = LanguageQuizEngine.buildQuestions(lesson)
            assertEquals(lesson.examples.size, questions.size)
        }
    }

    @Test fun everyQuestionHasAValidAnswerAndDistinctChoices() {
        LanguageLearningCatalog.lessons.forEach { lesson ->
            LanguageQuizEngine.buildQuestions(lesson).forEach { question ->
                assertTrue(question.choices.size >= 2)
                assertEquals(question.choices.size, question.choices.distinct().size)
                assertTrue(question.correctAnswer in question.choices)
            }
        }
    }

    @Test fun answerCheckingRejectsNullAndWrongAnswers() {
        val lesson = LanguageLearningCatalog.lessons(LearningLanguage.ENGLISH, LanguageLevel.A1).first()
        val question = LanguageQuizEngine.buildQuestions(lesson).first()
        assertTrue(LanguageQuizEngine.isCorrect(question, question.correctAnswer))
        assertFalse(LanguageQuizEngine.isCorrect(question, null))
        assertFalse(LanguageQuizEngine.isCorrect(question, question.choices.first { it != question.correctAnswer }))
    }

    @Test fun questionIdsAreUniqueAcrossArabicTracks() {
        val lessons = LanguageLearningCatalog.lessons(
            LearningLanguage.ARABIC, LanguageLevel.A1, ArabicLearningTrack.NATIVE
        ) + LanguageLearningCatalog.lessons(
            LearningLanguage.ARABIC, LanguageLevel.A1, ArabicLearningTrack.NON_NATIVE
        )
        val ids = lessons.flatMap(LanguageQuizEngine::buildQuestions).map { it.id }
        assertEquals(ids.size, ids.distinct().size)
    }
}
