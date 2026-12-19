package com.linggou.app.feature.project

import com.linggou.app.core.network.ProjectDetailDto
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstPassReviewTest {

    private val defaultFeatures = "登记失物信息\n按关键字查找失物\n导出失物清单"
    private val coreTableDocs = listOf("PRD.md", "API.md", "DATABASE.md", "ACCEPTANCE.md")

    private fun sampleProject() = ProjectDetailDto(
        id = 202,
        name = "桌面失物登记台",
        description = "登记、查找并导出失物清单",
        platform = "ANDROID",
        durationTag = "COURSE_2W",
        inviteCode = "INVITE-LOCAL-2026",
        members = emptyList(),
        moodboard = emptyList(),
        tasks = emptyList(),
    )

    private fun sampleNotes(features: String = defaultFeatures) = PlanNotes(
        audience = "值班同学",
        features = features,
        flow = "先登记失物，再按关键字查找，最后导出清单",
        tech = "Kotlin + Room 本地离线存储",
        acceptance = "重启后失物记录仍可查询和导出",
    )

    private fun generatedPack(features: String = defaultFeatures): Map<String, String> =
        buildAgentPack(sampleProject(), null, sampleNotes(features))

    private fun removeFeatureRow(content: String, id: String): String {
        val rowPrefix = "| $id |"
        val lines = content.lines()
        assertTrue("Expected generated feature row for $id", lines.any { it.trimStart().startsWith(rowPrefix) })
        return lines
            .filterNot { it.trimStart().startsWith(rowPrefix) }
            .joinToString("\n") + "\n\n补充说明：正文仍出现 $id，但对应表格行已被移除。\n"
    }

    private fun swapRowTitles(content: String, idA: String, idB: String): String {
        val lines = content.lines()
        fun titleOf(id: String): String {
            val row = lines.first { it.trimStart().startsWith("| $id |") }.trim()
            return row.trim('|').split('|')[1].trim()
        }
        val titleA = titleOf(idA)
        val titleB = titleOf(idB)
        return lines.joinToString("\n") { line ->
            when {
                line.trimStart().startsWith("| $idA |") ->
                    line.replaceFirst("| $titleA |", "| $titleB |")
                line.trimStart().startsWith("| $idB |") ->
                    line.replaceFirst("| $titleB |", "| $titleA |")
                else -> line
            }
        }
    }

    @Test
    fun generatedPackWithPipeBackslashWhitespaceAndMarkdownTitles_passesTableChecks() {
        val features = listOf(
            "登记|查询失物",
            "导出\\备份 清单",
            "**统计** 报表",
            "路径 C:\\data|导出 清单",
        ).joinToString("\n")
        val files = generatedPack(features)
        val report = reviewAgentPack(sampleProject(), null, sampleNotes(features), files)

        assertFalse(
            "Expected no traceability findings for escaped titles: ${report.findings}",
            report.findings.any { it.code == "MISSING_FEATURE_IDS" },
        )
    }

    @Test
    fun missingTableRowWithIdStillInBody_reportsEachCoreDocAndId() {
        val files = generatedPack()
        coreTableDocs.forEach { doc ->
            val patched = files + (doc to removeFeatureRow(files.getValue(doc), "F02"))
            assertTrue("F02 should still exist in body of $doc", "F02" in patched.getValue(doc))

            val report = reviewAgentPack(sampleProject(), null, sampleNotes(), patched)
            val finding = report.findings.firstOrNull { it.code == "MISSING_FEATURE_IDS" }
            assertNotNull("Missing row in $doc must report MISSING_FEATURE_IDS: ${report.findings}", finding)
            val detail = finding!!.detail
            assertTrue("Detail should mention $doc: $detail", doc in detail)
            assertTrue("Detail should mention F02: $detail", "F02" in detail)
        }
    }

    @Test
    fun swappedTitlesInFeatureRows_reportDocAndConflictingIds() {
        val files = generatedPack()
        val patchedApi = swapRowTitles(files.getValue("API.md"), "F01", "F02")
        val report = reviewAgentPack(
            sampleProject(),
            null,
            sampleNotes(),
            files + ("API.md" to patchedApi),
        )
        val finding = report.findings.firstOrNull { it.code == "MISSING_FEATURE_IDS" }
        assertNotNull("Swapped feature titles must be reported: ${report.findings}", finding)
        val detail = finding!!.detail
        assertTrue("Detail should mention API.md: $detail", "API.md" in detail)
        assertTrue("Detail should mention F01: $detail", "F01" in detail)
        assertTrue("Detail should mention F02: $detail", "F02" in detail)
    }

    @Test
    fun quotedRowsAndOtherTables_doNotSatisfyFeatureTableCoverage() {
        val files = generatedPack()
        val apiWithoutRow = removeFeatureRow(files.getValue("API.md"), "F02")

        val withQuotedFakeRow = apiWithoutRow +
            "\n> 用户资料引用：\n" +
            "> | 功能编号 | 功能名称 | 建议服务操作与边界校验 |\n" +
            "> | --- | --- | --- |\n" +
            "> | F02 | 按关键字查找失物 | 伪造引用行 |\n"
        val quotedReport = reviewAgentPack(
            sampleProject(),
            null,
            sampleNotes(),
            files + ("API.md" to withQuotedFakeRow),
        )
        assertTrue(
            "Quoted fake row must not satisfy F02 coverage: ${quotedReport.findings}",
            quotedReport.findings.any {
                it.code == "MISSING_FEATURE_IDS" && "API.md" in it.detail && "F02" in it.detail
            },
        )

        val withUnrelatedTable = apiWithoutRow +
            "\n| 编号 | 说明 |\n" +
            "| --- | --- |\n" +
            "| F02 | 非功能清单表格，不应视为功能行 |\n"
        val otherTableReport = reviewAgentPack(
            sampleProject(),
            null,
            sampleNotes(),
            files + ("API.md" to withUnrelatedTable),
        )
        assertTrue(
            "Other table must not satisfy F02 coverage: ${otherTableReport.findings}",
            otherTableReport.findings.any {
                it.code == "MISSING_FEATURE_IDS" && "API.md" in it.detail && "F02" in it.detail
            },
        )
    }

    @Test
    fun nonStandardLegacyDocsWithoutFeatureTables_doNotFalseReport() {
        val files = generatedPack().toMutableMap()
        files["PRD.md"] = "# PRD 旧版\n首版功能：F01 登记失物信息；F02 按关键字查找失物；F03 导出失物清单。\n"
        files["API.md"] = "# API 旧版\nF01 F02 F03 的旧格式正文接口说明。\n"
        files["DATABASE.md"] = "# DATABASE 旧版\nF01 F02 F03 的旧格式正文数据说明。\n"
        files["ACCEPTANCE.md"] = "# ACCEPTANCE 旧版\nF01 F02 F03 的旧格式正文验收说明。\n"

        val report = reviewAgentPack(sampleProject(), null, sampleNotes(), files)
        assertFalse(
            "Legacy non-table docs should keep old compatibility without table false positives: ${report.findings}",
            report.findings.any { it.code == "MISSING_FEATURE_IDS" },
        )
    }
}
