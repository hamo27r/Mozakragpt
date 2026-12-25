package com.mozakra.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageLearningEngineTest {
    @Test fun catalogContainsTheFourRequestedLanguages() {
        assertEquals(
            setOf("en", "fr", "de", "ar"),
            LanguageLearningCatalog.languages.map { it.code }.toSet()
        )
    }

    @Test fun everyLanguageHasBeginnerLessons() {
        LanguageLearningCatalog.languages.forEach { language ->
            val lessons = LanguageLearningCatalog.lessons(language, LanguageLevel.A1)
            assertTrue("${language.code} should have beginner lessons", lessons.isNotEmpty())
            assertTrue(lessons.all { it.level == LanguageLevel.A1 && it.examples.isNotEmpty() })
        }
    }

    @Test fun progressCountsOnlyLessonsInTheSelectedCourse() {
        val english = LanguageLearningCatalog.lessons(LearningLanguage.ENGLISH, LanguageLevel.A1)
        val french = LanguageLearningCatalog.lessons(LearningLanguage.FRENCH, LanguageLevel.A1)
        assertEquals(33, LanguageLearningCatalog.progress(english, setOf(english.first().id)))
        assertEquals(0, LanguageLearningCatalog.progress(french, setOf(english.first().id)))
        assertEquals(100, LanguageLearningCatalog.progress(english, english.map { it.id }.toSet()))
    }

    @Test fun arabicHasSeparateNativeAndNonNativeTracks() {
        val native = LanguageLearningCatalog.lessons(
            LearningLanguage.ARABIC, LanguageLevel.A1, ArabicLearningTrack.NATIVE
        )
        val nonNative = LanguageLearningCatalog.lessons(
            LearningLanguage.ARABIC, LanguageLevel.A1, ArabicLearningTrack.NON_NATIVE
        )
        assertTrue(native.isNotEmpty())
        assertTrue(nonNative.isNotEmpty())
        assertTrue(native.none { it.id in nonNative.map(LanguageLesson::id) })
    }

    @Test fun unavailableLevelsHaveNoLessonsYet() {
        assertTrue(LanguageLearningCatalog.lessons(LearningLanguage.GERMAN, LanguageLevel.B1).isEmpty())
    }
}
