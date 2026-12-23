package com.mozakra.app

import android.content.Context
import android.net.Uri
import android.text.Html
import android.os.Build
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * Extracts text from common study documents without executing embedded macros,
 * scripts, or external XML entities. Only document text is imported.
 */
internal object StudyDocumentImporter {
    private const val MAX_ARCHIVE_BYTES = 12 * 1024 * 1024
    private const val MAX_ENTRY_BYTES = 2 * 1024 * 1024
    private const val MAX_ENTRIES = 250
    private const val MAX_OUTPUT_CHARS = 100_000

    fun read(context: Context, uri: Uri, filename: String, mimeType: String?): String {
        val lowerName = filename.lowercase()
        val type = mimeType.orEmpty().lowercase()
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to open this document.")
        val raw = input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_ARCHIVE_BYTES) { "Document is larger than the 12 MB import limit." }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }

        val text = when {
            lowerName.endsWith(".docx") || type.contains("wordprocessingml") ->
                extractOfficeArchive(raw, isPowerPoint = false)
            lowerName.endsWith(".pptx") || type.contains("presentationml") ->
                extractOfficeArchive(raw, isPowerPoint = true)
            lowerName.endsWith(".html") || lowerName.endsWith(".htm") || type.contains("text/html") ->
                if (Build.VERSION.SDK_INT >= 24) Html.fromHtml(raw.toString(Charsets.UTF_8), Html.FROM_HTML_MODE_COMPACT).toString()
                else Html.fromHtml(raw.toString(Charsets.UTF_8)).toString()
            lowerName.endsWith(".rtf") || type.contains("rtf") ->
                raw.toString(Charsets.UTF_8)
                    .replace(Regex("\\\\'[0-9a-fA-F]{2}"), " ")
                    .replace(Regex("\\\\[a-zA-Z]+-?\\d* ?"), " ")
                    .replace(Regex("[{}]"), " ")
            else -> raw.toString(Charsets.UTF_8)
        }
        return text.replace('\u0000', ' ').take(MAX_OUTPUT_CHARS).trim()
    }

    internal fun extractOfficeArchive(bytes: ByteArray, isPowerPoint: Boolean): String {
        require(bytes.size <= MAX_ARCHIVE_BYTES) { "Document archive is too large." }
        val entries = linkedMapOf<String, ByteArray>()
        var totalUncompressed = 0
        ZipInputStream(bytes.inputStream()).use { zip ->
            var count = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                count++
                require(count <= MAX_ENTRIES) { "Document contains too many archive entries." }
                if (!entry.isDirectory) {
                    val name = entry.name
                    val relevant = if (isPowerPoint) {
                        Regex("ppt/slides/slide\\d+\\.xml").matches(name)
                    } else name == "word/document.xml"
                    val output = if (relevant) ByteArrayOutputStream() else null
                    val buffer = ByteArray(4 * 1024)
                    var entryBytes = 0
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        entryBytes += read
                        totalUncompressed += read
                        require(totalUncompressed <= MAX_ARCHIVE_BYTES) {
                            "Expanded document archive is too large."
                        }
                        if (relevant) {
                            require(entryBytes <= MAX_ENTRY_BYTES) {
                                "Expanded document content is too large."
                            }
                            output?.write(buffer, 0, read)
                        }
                    }
                    if (relevant && output != null) entries[name] = output.toByteArray()
                }
                zip.closeEntry()
            }
        }
        val orderedNames = if (isPowerPoint) entries.keys.sortedWith(
            compareBy<String> { Regex("slide(\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() ?: Int.MAX_VALUE }
        ) else entries.keys.toList()
        return orderedNames.joinToString("\n\n") { name ->
            xmlParagraphText(entries.getValue(name))
        }.take(MAX_OUTPUT_CHARS)
    }

    internal fun xmlParagraphText(xml: ByteArray): String {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            runCatching { setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "") }
            runCatching { setAttribute("http://javax.xml.XMLConstants/property/accessExternalSchema", "") }
            isXIncludeAware = false
            isExpandEntityReferences = false
        }
        val document = factory.newDocumentBuilder().parse(xml.inputStream())
        val paragraphs = document.getElementsByTagNameNS("*", "p")
        val lines = (0 until paragraphs.length).mapNotNull { index ->
            val paragraph = paragraphs.item(index) as? Element ?: return@mapNotNull null
            val textNodes = paragraph.getElementsByTagNameNS("*", "t")
            val text = (0 until textNodes.length).joinToString("") { textNodes.item(it).textContent.orEmpty() }
                .trim()
            text.takeIf { it.isNotBlank() }
        }
        return lines.joinToString("\n")
    }
}
