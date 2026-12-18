package com.linggou.app.feature.project

import android.content.ContentResolver
import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.SAXParseException
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.ArrayDeque
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.ParserConfigurationException
import javax.xml.parsers.SAXParserFactory

private const val MAX_FILE_BYTES = 8 * 1024 * 1024
private const val MAX_TEXT_CHARS = 2_000_000
private const val MAX_DOCX_ENTRIES = 2_000
private const val MAX_DOCX_TOTAL_BYTES = 32L * 1024 * 1024
private const val MAX_DOCUMENT_XML_BYTES = 16L * 1024 * 1024
private const val MAX_PDF_PAGES = 200
private const val DOCUMENT_ENTRY = "word/document.xml"

private const val MSG_UNSUPPORTED = "仅支持 DOCX、MD、TXT 和文本 PDF 文件"
private const val MSG_DOC = "暂不支持旧版 .doc，请另存为 .docx 后重试"
private const val MSG_EMPTY = "文件内容为空"
private const val MSG_READ = "无法读取所选文件，请重新选择"
private const val MSG_TOO_LARGE_FILE = "文件超过 8 MiB，无法读取"
private const val MSG_DOCX_INVALID = "DOCX 文档损坏、已加密或格式不受支持"
private const val MSG_TEXT_LIMIT = "文档文字超过上限"
private const val MSG_BINARY = "文本内容无法识别或包含二进制数据，请转换为 UTF-8、GB18030 或带 BOM 的 UTF-16"
private const val MSG_PDF_VERSION = "当前系统版本不支持直接读取 PDF（需 Android 15 及以上），请将文件转换为 DOCX 或 TXT 后重试"
private const val MSG_PDF_OPEN = "PDF 无法读取，可能已加密或损坏；请解除密码或转换为 DOCX/TXT 后重试"
private const val MSG_PDF_NO_TEXT = "未能从 PDF 提取文字（可能是扫描件），请转换为 DOCX 或 TXT 后重试"

private val MIME_EXTENSIONS = mapOf(
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document" to "docx",
    "application/pdf" to "pdf",
    "application/msword" to "doc",
    "text/markdown" to "md",
    "text/x-markdown" to "md",
    "text/plain" to "txt",
)

private val GB18030: Charset = Charset.forName("GB18030")
private val DOCTYPE_MARKER = "<!DOCTYPE".toByteArray(Charsets.US_ASCII)

internal suspend fun readRequirementDocument(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    currentCoroutineContext().ensureActive()
    if (!uri.scheme.equals("content", ignoreCase = true)) {
        throw invalid("仅支持通过系统文件选择器选择的文件")
    }
    val resolver = context.contentResolver
    val extension = resolveExtension(resolver, uri)
    val bytes = try {
        (resolver.openInputStream(uri) ?: throw invalid(MSG_READ)).use { readBounded(it) }
    } catch (e: IOException) {
        throw invalid(MSG_READ)
    } catch (e: SecurityException) {
        throw invalid(MSG_READ)
    }
    currentCoroutineContext().ensureActive()
    if (bytes.isEmpty()) throw invalid(MSG_EMPTY)
    val result = if (extension == "pdf") {
        readPdf(context, bytes)
    } else {
        decodeRequirementFile(extension, bytes)
    }
    currentCoroutineContext().ensureActive()
    result
}

internal fun decodeRequirementFile(extension: String, bytes: ByteArray): String {
    val normalized = extension.trim().lowercase(Locale.ROOT)
    if (bytes.size > MAX_FILE_BYTES) throw invalid(MSG_TOO_LARGE_FILE)
    if (bytes.isEmpty()) throw invalid(MSG_EMPTY)
    return when (normalized) {
        "docx" -> decodeDocx(bytes)
        "txt", "md" -> decodeText(bytes)
        "doc" -> throw invalid(MSG_DOC)
        else -> throw invalid(MSG_UNSUPPORTED)
    }
}

private suspend fun readBounded(input: InputStream): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    var total = 0
    while (true) {
        currentCoroutineContext().ensureActive()
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) continue
        total += count
        if (total > MAX_FILE_BYTES) throw invalid(MSG_TOO_LARGE_FILE)
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

private fun resolveExtension(resolver: ContentResolver, uri: Uri): String {
    val displayName = queryDisplayName(resolver, uri)
    val extension = displayName?.substringAfterLast('.', "").orEmpty().trim().lowercase(Locale.ROOT)
    if (extension.isNotEmpty()) {
        return when (extension) {
            "doc" -> throw invalid(MSG_DOC)
            "docx", "md", "txt", "pdf" -> extension
            else -> throw invalid(MSG_UNSUPPORTED)
        }
    }
    val mime = try {
        resolver.getType(uri)
    } catch (e: SecurityException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }
    val fallback = mime?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)?.let { MIME_EXTENSIONS[it] }
        ?: throw invalid(MSG_UNSUPPORTED)
    if (fallback == "doc") throw invalid(MSG_DOC)
    return fallback
}

private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
    return try {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) {
                cursor.getString(index)
            } else {
                null
            }
        }
    } catch (e: SecurityException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }
}

private fun decodeText(bytes: ByteArray): String {
    val text = when {
        bytes.hasPrefix(0xEF, 0xBB, 0xBF) -> decodeStrict(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        bytes.hasPrefix(0xFF, 0xFE) -> decodeStrict(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        bytes.hasPrefix(0xFE, 0xFF) -> decodeStrict(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        else -> decodeOrNull(bytes, 0, bytes.size, Charsets.UTF_8)
            ?: decodeOrNull(bytes, 0, bytes.size, GB18030)
            ?: throw invalid(MSG_BINARY)
    }.removePrefix("\uFEFF")
    if (text.length > MAX_TEXT_CHARS) throw invalid(MSG_TEXT_LIMIT)
    if (!isPlausibleText(text)) throw invalid(MSG_BINARY)
    if (text.isBlank()) throw invalid(MSG_EMPTY)
    return text
}

private fun decodeStrict(bytes: ByteArray, offset: Int, length: Int, charset: Charset): String =
    decodeOrNull(bytes, offset, length, charset) ?: throw invalid(MSG_BINARY)

private fun decodeOrNull(bytes: ByteArray, offset: Int, length: Int, charset: Charset): String? {
    val decoder = charset.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    return try {
        decoder.decode(ByteBuffer.wrap(bytes, offset, length)).toString()
    } catch (e: CharacterCodingException) {
        null
    }
}

private fun ByteArray.hasPrefix(vararg prefix: Int): Boolean {
    if (size < prefix.size) return false
    for (index in prefix.indices) {
        if ((this[index].toInt() and 0xFF) != prefix[index]) return false
    }
    return true
}

private fun isPlausibleText(text: String): Boolean {
    var index = 0
    while (index < text.length) {
        val codePoint = text.codePointAt(index)
        index += Character.charCount(codePoint)
        if (codePoint == '\n'.code || codePoint == '\r'.code || codePoint == '\t'.code || codePoint == '\u000C'.code) {
            continue
        }
        if (Character.isISOControl(codePoint)) return false
        when (Character.getType(codePoint)) {
            Character.PRIVATE_USE.toInt(), Character.SURROGATE.toInt() -> return false
        }
    }
    return true
}

private fun decodeDocx(bytes: ByteArray): String {
    val budget = DecompressionBudget()
    val handler = DocxTextHandler()
    var found = false
    var entries = 0
    try {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                if (entries > MAX_DOCX_ENTRIES) throw invalid("DOCX 压缩包条目过多")
                if (entry.name == DOCUMENT_ENTRY) {
                    if (found) throw invalid(MSG_DOCX_INVALID)
                    found = true
                    val xml = LimitedInputStream(zip, MAX_DOCUMENT_XML_BYTES, budget)
                    parseDocumentXml(xml, handler, budget)
                    drain(xml)
                } else {
                    drain(LimitedInputStream(zip, Long.MAX_VALUE, budget))
                }
            }
        }
    } catch (e: IOException) {
        throw invalid(budget.errorMessage ?: MSG_DOCX_INVALID)
    }
    if (!found) throw invalid(MSG_DOCX_INVALID)
    val text = handler.text()
    if (text.isBlank()) throw invalid(MSG_EMPTY)
    return text
}

private fun drain(input: InputStream) {
    val buffer = ByteArray(8 * 1024)
    while (input.read(buffer) >= 0) {
        // Discard the rest of the ZIP entry; limits are enforced by LimitedInputStream.
    }
}

private fun parseDocumentXml(input: InputStream, handler: DocxTextHandler, budget: DecompressionBudget) {
    try {
        val factory = SAXParserFactory.newInstance()
        factory.isNamespaceAware = true
        factory.isValidating = false
        disableDtdAndExternalEntities(factory)
        val reader = factory.newSAXParser().xmlReader
        reader.contentHandler = handler
        reader.entityResolver = handler
        reader.errorHandler = handler
        val source = InputSource(NoDoctypeInputStream(NonClosingInputStream(input)))
        reader.parse(source)
    } catch (e: SAXException) {
        throw invalid(budget.errorMessage ?: handler.errorMessage ?: MSG_DOCX_INVALID)
    } catch (e: IOException) {
        throw invalid(budget.errorMessage ?: MSG_DOCX_INVALID)
    } catch (e: ParserConfigurationException) {
        throw invalid(MSG_DOCX_INVALID)
    }
}

private fun disableDtdAndExternalEntities(factory: SAXParserFactory) {
    setFeatureQuietly(factory, "http://apache.org/xml/features/disallow-doctype-decl", true)
    setFeatureQuietly(factory, "http://xml.org/sax/features/external-general-entities", false)
    setFeatureQuietly(factory, "http://xml.org/sax/features/external-parameter-entities", false)
    setFeatureQuietly(factory, "http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
}

private fun setFeatureQuietly(factory: SAXParserFactory, name: String, value: Boolean) {
    try {
        factory.setFeature(name, value)
    } catch (_: Exception) {
        // Unsupported features are covered by the DOCTYPE filter and EntityResolver.
    }
}

private suspend fun readPdf(context: Context, bytes: ByteArray): String {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) throw invalid(MSG_PDF_VERSION)
    var file: File? = null
    var descriptor: ParcelFileDescriptor? = null
    var renderer: PdfRenderer? = null
    try {
        val temp = try {
            File.createTempFile("linggou-pdf-", ".pdf", context.cacheDir)
        } catch (e: IOException) {
            throw invalid("无法准备 PDF 临时文件，请重试")
        }
        file = temp
        try {
            FileOutputStream(temp).use { output ->
                var offset = 0
                while (offset < bytes.size) {
                    currentCoroutineContext().ensureActive()
                    val count = minOf(64 * 1024, bytes.size - offset)
                    output.write(bytes, offset, count)
                    offset += count
                }
            }
        } catch (e: IOException) {
            throw invalid("无法准备 PDF 临时文件，请重试")
        }
        currentCoroutineContext().ensureActive()
        val fd = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
        descriptor = fd
        val pdf = try {
            PdfRenderer(fd)
        } catch (e: IOException) {
            throw invalid(MSG_PDF_OPEN)
        } catch (e: SecurityException) {
            throw invalid(MSG_PDF_OPEN)
        }
        renderer = pdf
        val pageCount = pdf.pageCount
        if (pageCount <= 0) throw invalid("PDF 文件为空或没有页面")
        if (pageCount > MAX_PDF_PAGES) throw invalid("PDF 页数超过 $MAX_PDF_PAGES 页上限")
        val text = StringBuilder()
        for (index in 0 until pageCount) {
            currentCoroutineContext().ensureActive()
            val page = pdf.openPage(index)
            val pageText: String = try {
                val blocks = page.textContents
                buildString {
                    for (block in blocks) {
                        val blockText = block.text
                        if (blockText.isEmpty()) continue
                        if (isNotEmpty()) append('\n')
                        append(blockText)
                    }
                }
            } finally {
                page.close()
            }
            if (pageText.isNotBlank()) {
                val separator = if (text.isEmpty()) 0 else 1
                if (pageText.length > MAX_TEXT_CHARS - text.length - separator) throw invalid(MSG_TEXT_LIMIT)
                if (separator == 1) text.append('\n')
                text.append(pageText)
            }
        }
        val result = text.toString().trim('\n', '\r')
        if (result.isBlank()) throw invalid(MSG_PDF_NO_TEXT)
        return result
    } catch (e: IOException) {
        throw invalid(MSG_PDF_OPEN)
    } catch (e: SecurityException) {
        throw invalid(MSG_PDF_OPEN)
    } finally {
        try {
            renderer?.close()
        } catch (_: IOException) {
        }
        try {
            descriptor?.close()
        } catch (_: IOException) {
        }
        file?.delete()
    }
}

private class DecompressionBudget {
    private var total = 0L
    var errorMessage: String? = null
        private set

    fun consume(count: Int, entryRead: Long, entryLimit: Long) {
        total += count
        if (total > MAX_DOCX_TOTAL_BYTES) fail("DOCX 解压后内容过大")
        if (entryRead > entryLimit) fail("DOCX 正文超过大小上限")
    }

    private fun fail(message: String): Nothing {
        errorMessage = message
        throw IOException(message)
    }
}

private class LimitedInputStream(
    input: InputStream,
    private val entryLimit: Long,
    private val budget: DecompressionBudget,
) : FilterInputStream(input) {
    private var entryRead = 0L

    override fun read(): Int {
        val value = super.read()
        if (value >= 0) account(1)
        return value
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val count = super.read(b, off, len)
        if (count > 0) account(count)
        return count
    }

    private fun account(count: Int) {
        entryRead += count
        budget.consume(count, entryRead, entryLimit)
    }
}

private class NonClosingInputStream(input: InputStream) : FilterInputStream(input) {
    override fun close() = Unit
}

private class NoDoctypeInputStream(input: InputStream) : FilterInputStream(input) {
    private var matched = 0

    override fun read(): Int {
        val value = super.read()
        if (value >= 0) inspect(value)
        return value
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val count = super.read(b, off, len)
        if (count > 0) {
            for (index in 0 until count) inspect(b[off + index].toInt() and 0xFF)
        }
        return count
    }

    private fun inspect(value: Int) {
        if (value == (DOCTYPE_MARKER[matched].toInt() and 0xFF)) {
            matched++
            if (matched == DOCTYPE_MARKER.size) throw IOException("DOCTYPE is forbidden")
        } else {
            matched = if (value == (DOCTYPE_MARKER[0].toInt() and 0xFF)) 1 else 0
        }
    }
}

private class DocxTextHandler : DefaultHandler() {
    private val out = StringBuilder()
    private val rowCells = ArrayDeque<Int>()
    private val cellParagraphs = ArrayDeque<Int>()
    private var ignoredDepth = 0
    private var runDepth = 0
    private var textDepth = 0
    var errorMessage: String? = null
        private set

    fun text(): String = out.toString().trim('\n', '\r')

    override fun resolveEntity(publicId: String?, systemId: String?): InputSource {
        throw SAXException("External entity is forbidden")
    }

    override fun error(exception: SAXParseException) {
        throw exception
    }

    override fun fatalError(exception: SAXParseException) {
        throw exception
    }

    override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
        val name = elementName(localName, qName)
        if (name == "del" || name == "moveFrom") {
            ignoredDepth++
            return
        }
        if (ignoredDepth > 0) return
        when (name) {
            "r" -> runDepth++
            "t" -> textDepth++
            "tab" -> if (runDepth > 0) append('\t')
            "br", "cr" -> if (runDepth > 0) append('\n')
            "tr" -> rowCells.addLast(0)
            "tc" -> startCell()
            "p" -> startParagraph()
        }
    }

    override fun endElement(uri: String?, localName: String?, qName: String?) {
        val name = elementName(localName, qName)
        if (name == "del" || name == "moveFrom") {
            if (ignoredDepth > 0) ignoredDepth--
            return
        }
        if (ignoredDepth > 0) return
        when (name) {
            "r" -> if (runDepth > 0) runDepth--
            "t" -> if (textDepth > 0) textDepth--
            "p" -> if (cellParagraphs.isEmpty()) append('\n')
            "tc" -> if (cellParagraphs.isNotEmpty()) cellParagraphs.removeLast()
            "tr" -> {
                append('\n')
                if (rowCells.isNotEmpty()) rowCells.removeLast()
            }
        }
    }

    override fun characters(ch: CharArray?, start: Int, length: Int) {
        if (ignoredDepth > 0 || textDepth <= 0 || ch == null) return
        if (length > MAX_TEXT_CHARS - out.length) fail(MSG_TEXT_LIMIT)
        out.append(ch, start, length)
    }

    private fun startCell() {
        val previous = rowCells.peekLast() ?: 0
        if (previous > 0) append('\t')
        if (rowCells.isNotEmpty()) {
            rowCells.removeLast()
            rowCells.addLast(previous + 1)
        }
        cellParagraphs.addLast(0)
    }

    private fun startParagraph() {
        if (cellParagraphs.isEmpty()) return
        val previous = cellParagraphs.removeLast()
        if (previous > 0) append('\n')
        cellParagraphs.addLast(previous + 1)
    }

    private fun append(value: Char) {
        if (out.length >= MAX_TEXT_CHARS) fail(MSG_TEXT_LIMIT)
        out.append(value)
    }

    private fun fail(message: String): Nothing {
        errorMessage = message
        throw IllegalArgumentException(message)
    }

    private fun elementName(localName: String?, qName: String?): String =
        localName?.takeIf { it.isNotEmpty() } ?: qName?.substringAfter(':').orEmpty()
}

private fun invalid(message: String): IllegalArgumentException = IllegalArgumentException(message)
