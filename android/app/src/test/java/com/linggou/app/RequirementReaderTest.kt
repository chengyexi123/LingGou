package com.linggou.app

import com.linggou.app.feature.project.decodeRequirementFile
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

private const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

class RequirementReaderTest {
    @Test
    fun utf8BomTxtIsDecodedWithoutBom() {
        val expected = "需求说明：UTF-8 BOM 文本"
        val bytes = bytesOf(0xEF, 0xBB, 0xBF) + expected.toByteArray(StandardCharsets.UTF_8)

        val actual = decodeRequirementFile("txt", bytes)

        assertEquals(expected, actual.trim())
        assertFalse(actual.contains('\uFEFF'))
    }

    @Test
    fun utf8BomMarkdownIsDecodedWithoutBom() {
        val expected = "# 需求\n\n- 支持 Markdown"
        val bytes = bytesOf(0xEF, 0xBB, 0xBF) + expected.toByteArray(StandardCharsets.UTF_8)

        val actual = decodeRequirementFile("md", bytes)

        assertEquals(expected, actual.trim())
        assertFalse(actual.contains('\uFEFF'))
    }

    @Test
    fun gb18030ChineseTextIsDecoded() {
        val expected = "中文需求：表格、段落与编号"
        val bytes = expected.toByteArray(Charset.forName("GB18030"))

        val actual = decodeRequirementFile("txt", bytes)

        assertEquals(expected, actual.trim())
    }

    @Test
    fun utf16LeWithBomIsDecodedWithoutBom() {
        val expected = "UTF-16LE 中文需求"
        val bytes = bytesOf(0xFF, 0xFE) + expected.toByteArray(StandardCharsets.UTF_16LE)

        val actual = decodeRequirementFile("txt", bytes)

        assertEquals(expected, actual.trim())
        assertFalse(actual.contains('\uFEFF'))
    }

    @Test
    fun emptyFileIsRejected() {
        assertRejected("txt", ByteArray(0))
    }

    @Test
    fun disguisedBinaryFileIsRejected() {
        val pngHeader = bytesOf(
            0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
        )

        assertRejected("txt", pngHeader)
    }

    @Test
    fun legacyDocIsRejected() {
        val oleHeader = bytesOf(0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1)

        assertRejected("doc", oleHeader)
    }

    @Test
    fun invalidDocxIsRejected() {
        assertRejected("docx", "not a zip archive".toByteArray(StandardCharsets.UTF_8))
    }

    @Test
    fun docxWithoutMainDocumentIsRejected() {
        val styles = xmlBytes("""<w:styles xmlns:w="$W_NS"/>""")
        val archive = zipOf("word/styles.xml" to styles)

        assertRejected("docx", archive)
    }

    @Test
    fun docxAdjacentRunsAreMerged() {
        val body = "<w:p><w:r><w:t>跨</w:t></w:r><w:r><w:t>运行合并</w:t></w:r></w:p>"

        val actual = decodeRequirementFile("docx", docxOf(body))

        assertEquals("跨运行合并", actual.trim())
    }

    @Test
    fun docxParagraphsAreSeparated() {
        val body = "<w:p><w:r><w:t>第一段</w:t></w:r></w:p>" +
            "<w:p><w:r><w:t>第二段</w:t></w:r></w:p>"

        val actual = decodeRequirementFile("docx", docxOf(body))
        val lines = actual.lines().map { it.trim() }.filter { it.isNotEmpty() }

        assertEquals(listOf("第一段", "第二段"), lines)
    }

    @Test
    fun docxTableCellsAreSeparated() {
        val body = """
            <w:tbl>
              <w:tr>
                <w:tc><w:p><w:r><w:t>单元格A</w:t></w:r></w:p></w:tc>
                <w:tc><w:p><w:r><w:t>单元格B</w:t></w:r></w:p></w:tc>
              </w:tr>
            </w:tbl>
        """.trimIndent()

        val actual = decodeRequirementFile("docx", docxOf(body))

        assertTrue(actual.contains("单元格A"))
        assertTrue(actual.contains("单元格B"))
        assertFalse(actual.contains("单元格A单元格B"))
        assertTrue(actual.indexOf("单元格A") < actual.indexOf("单元格B"))
    }

    @Test
    fun docxHeaderIsNotIncluded() {
        val header = xmlBytes(
            """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:hdr xmlns:w="$W_NS">
              <w:p><w:r><w:t>页眉内容</w:t></w:r></w:p>
            </w:hdr>
            """
        )
        val rels = xmlBytes(
            """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1"
                Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header"
                Target="header1.xml"/>
            </Relationships>
            """
        )
        val archive = docxOf(
            "<w:p><w:r><w:t>正文内容</w:t></w:r></w:p>",
            "word/header1.xml" to header,
            "word/_rels/document.xml.rels" to rels
        )

        val actual = decodeRequirementFile("docx", archive)

        assertTrue(actual.contains("正文内容"))
        assertFalse(actual.contains("页眉内容"))
    }

    @Test
    fun docxWithLocalDtdEntityIsRejected() {
        val xml = xmlBytes(
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE w:document [
              <!ENTITY local "本地实体">
            ]>
            <w:document xmlns:w="$W_NS">
              <w:body><w:p><w:r><w:t>&local;</w:t></w:r></w:p></w:body>
            </w:document>
            """
        )

        assertRejected("docx", zipOf("word/document.xml" to xml))
    }

    private fun assertRejected(extension: String, bytes: ByteArray) {
        try {
            decodeRequirementFile(extension, bytes)
            fail("Expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            // Expected behavior: malformed or unsupported input is rejected.
        }
    }

    private fun docxOf(body: String, vararg extraEntries: Pair<String, ByteArray>): ByteArray {
        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<w:document xmlns:w="$W_NS"><w:body>""" +
            body +
            """</w:body></w:document>"""
        return zipOf("word/document.xml" to xmlBytes(documentXml), *extraEntries)
    }

    private fun xmlBytes(xml: String): ByteArray =
        xml.trimIndent().toByteArray(StandardCharsets.UTF_8)

    private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun bytesOf(vararg values: Int): ByteArray =
        ByteArray(values.size) { values[it].toByte() }
}
