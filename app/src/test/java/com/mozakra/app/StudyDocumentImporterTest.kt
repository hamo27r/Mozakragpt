package com.mozakra.app

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyDocumentImporterTest {
    private fun archive(entries: List<Pair<String, String>>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            entries.forEach { (name, xml) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(xml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    @Test
    fun extractsDocxParagraphsInOrder() {
        val bytes = archive(listOf(
            "word/document.xml" to """<?xml version="1.0"?><w:document xmlns:w="urn:w"><w:body><w:p><w:r><w:t>Cell membrane</w:t></w:r></w:p><w:p><w:r><w:t>Transport mechanisms</w:t></w:r></w:p></w:body></w:document>"""
        ))
        assertEquals(
            "Cell membrane\nTransport mechanisms",
            StudyDocumentImporter.extractOfficeArchive(bytes, isPowerPoint = false)
        )
    }

    @Test
    fun extractsPowerPointSlidesInNumericOrder() {
        val bytes = archive(listOf(
            "ppt/slides/slide2.xml" to """<p:sld xmlns:p="urn:p" xmlns:a="urn:a"><a:p><a:r><a:t>Second slide</a:t></a:r></a:p></p:sld>""",
            "ppt/slides/slide10.xml" to """<p:sld xmlns:p="urn:p" xmlns:a="urn:a"><a:p><a:r><a:t>Tenth slide</a:t></a:r></a:p></p:sld>""",
            "ppt/slides/slide1.xml" to """<p:sld xmlns:p="urn:p" xmlns:a="urn:a"><a:p><a:r><a:t>First slide</a:t></a:r></a:p></p:sld>"""
        ))
        val extracted = StudyDocumentImporter.extractOfficeArchive(bytes, isPowerPoint = true)
        assertTrue(extracted.indexOf("First slide") < extracted.indexOf("Second slide"))
        assertTrue(extracted.indexOf("Second slide") < extracted.indexOf("Tenth slide"))
    }

    @Test
    fun rejectsXmlExternalEntityDeclarations() {
        val malicious = """<?xml version="1.0"?><!DOCTYPE x [<!ENTITY ext SYSTEM "file:///etc/passwd">]><w:document xmlns:w="urn:w"><w:body><w:p><w:r><w:t>&ext;</w:t></w:r></w:p></w:body></w:document>"""
        val failed = runCatching { StudyDocumentImporter.xmlParagraphText(malicious.toByteArray()) }
        assertTrue(failed.isFailure)
    }

    @Test
    fun ignoresUnrelatedArchiveEntries() {
        val bytes = archive(listOf(
            "word/document.xml" to """<w:document xmlns:w="urn:w"><w:body><w:p><w:r><w:t>Valid text</w:t></w:r></w:p></w:body></w:document>""",
            "word/vbaProject.bin" to "not executable"
        ))
        assertEquals("Valid text", StudyDocumentImporter.extractOfficeArchive(bytes, false))
    }


    @Test
    fun rejectsOversizedExpandedUnrelatedArchiveEntries() {
        val bytes = archive(listOf("word/media/image.bin" to "x".repeat(12 * 1024 * 1024 + 1)))
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            StudyDocumentImporter.extractOfficeArchive(bytes, isPowerPoint = false)
        }
    }
}
