package com.mozakra.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyResourceClientTest {
    private fun valid(url: String = "https://example.org/notes.pdf") = StudyResourceSubmission(
        title = "Lecture notes",
        description = "First-year notes",
        resourceKind = "lecture",
        university = "Alexandria University",
        faculty = "Faculty of Medicine",
        academicYear = "First year",
        subject = "Anatomy",
        sourceUrl = url
    )

    @Test fun safeSourceUrlRejectsMalformedOrCredentialBearingDatabaseValues() {
        assertFalse(StudyResourceClient.safeSourceUrl("https://") != null)
        assertFalse(StudyResourceClient.safeSourceUrl("https://user:pass@example.org/file") != null)
        assertFalse(StudyResourceClient.safeSourceUrl("https://example.org/" + "x".repeat(2048)) != null)
        assertFalse(StudyResourceClient.safeSourceUrl("http://example.org/file") != null)
        assertFalse(StudyResourceClient.safeSourceUrl("https://:bad/path") != null)
        assertFalse(StudyResourceClient.safeSourceUrl("https://?missing-host") != null)
    }

    @Test fun safeSourceUrlAcceptsUppercaseHttpsAndValidHost() {
        assertTrue(StudyResourceClient.safeSourceUrl("HTTPS://example.org/file") != null)
    }

    @Test fun acceptsValidHttpsSubmission() {
        StudyResourceClient.validate(valid())
    }

    @Test fun rejectsNonHttpsAndMalformedLinks() {
        listOf("http://example.org/file", "javascript:alert(1)", "not a url").forEach { url ->
            assertFalse(runCatching { StudyResourceClient.validate(valid(url)) }.isSuccess)
        }
    }

    @Test fun rejectsUrlsWithEmbeddedCredentialsOrExcessiveLength() {
        listOf(
            "https://student:password@example.org/file",
            "HTTPS://student:password@example.org/file"
        ).forEach { url ->
            assertFalse(runCatching { StudyResourceClient.validate(valid(url)) }.isSuccess)
        }
        assertFalse(runCatching {
            StudyResourceClient.validate(valid("https://example.org/" + "a".repeat(2048)))
        }.isSuccess)
    }

    @Test fun acceptsHttpsUrlWithUppercaseScheme() {
        StudyResourceClient.validate(valid("HTTPS://example.org/notes.pdf"))
    }

    @Test fun rejectsInvalidKindAndShortTitle() {
        assertFalse(runCatching { StudyResourceClient.validate(valid().copy(resourceKind = "script")) }.isSuccess)
        assertFalse(runCatching { StudyResourceClient.validate(valid().copy(title = "abc")) }.isSuccess)
    }

    @Test fun rejectsOversizedDescriptionAndInvalidLanguageCode() {
        assertFalse(runCatching { StudyResourceClient.validate(valid().copy(description = "x".repeat(2001))) }.isSuccess)
        assertFalse(runCatching { StudyResourceClient.validate(valid().copy(languageCode = "EN-us")) }.isSuccess)
    }
}
