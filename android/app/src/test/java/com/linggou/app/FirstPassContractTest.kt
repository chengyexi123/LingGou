package com.linggou.app.feature.project

import com.linggou.app.core.network.ProjectDetailDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstPassContractTest {

    @Test
    fun csvFullExportContractIsSharedAndVerifiableAcrossThreeDocs() {
        val files = buildFiles(
            features = "发布失物信息\n按关键词搜索\n导出失物清单",
            flow = "失物清单支持全量导出为 CSV",
            acceptance = "导出失败或取消不覆盖旧文件",
        )
        val database = files.getValue("DATABASE.md")
        val api = files.getValue("API.md")
        val acceptance = files.getValue("ACCEPTANCE.md")
        assertTrue(database.contains("| F01 | 发布失物信息 |"))
        assertTrue(database.contains("| F02 | 按关键词搜索 |"))
        assertTrue(database.contains("| F03 | 导出失物清单 |"))

        val dbRow = featureRow(database, "导出失物清单")
        listOf(
            "导出类功能", "只读原记录", "全量", "CSV", "不凭空新增字段",
            "独立导出表", "演示种子数据", "不覆盖旧文件", "复用核心业务实体同一字段约定",
        ).forEach { assertTrue("DATABASE row missing $it: $dbRow", dbRow.contains(it)) }

        val apiRow = featureRow(api, "导出失物清单")
        listOf(
            "导出契约", "只读原记录", "全量", "CSV", "列头", "引号", "换行",
            "公式注入防护", "导出条数", "失败或取消",
        ).forEach { assertTrue("API row missing $it: $apiRow", apiRow.contains(it)) }

        val acceptanceRow = featureRow(acceptance, "导出失物清单")
        listOf(
            "实际产物", "全量", "导出条数", "内容", "只读原记录", "原数据不变",
            "CSV", "列头", "引号", "换行", "公式", "不覆盖旧文件",
        ).forEach { assertTrue("ACCEPTANCE row missing $it: $acceptanceRow", acceptanceRow.contains(it)) }

        val createRow = featureRow(database, "发布失物信息")
        val searchRow = featureRow(database, "按关键词搜索")
        assertTrue(createRow.contains("复用同一实体字段约定"))
        assertTrue(searchRow.contains("复用核心业务实体同一字段约定"))
    }

    @Test
    fun filteredExportDoesNotForceFullScopeOrFormat() {
        val files = buildFiles(
            features = "导出筛选后的失物记录",
            flow = "失物记录按当前筛选条件导出",
        )
        contractRows(files, "导出筛选后的失物记录").forEach { row ->
            assertTrue("Expected filtered scope: $row", row.contains("筛选"))
            assertTrue("Expected adjustable inference: $row", row.contains("按约定（可调整推断）"))
            listOf("CSV", "JSON", "PDF", "全量").forEach { forbidden ->
                assertFalse("Should not force $forbidden: $row", row.contains(forbidden))
            }
        }
    }

    @Test
    fun separateExportFeaturesKeepTheirOwnScopeAndFormat() {
        val files = buildFiles(
            features = "导出失物清单CSV\n导出统计报表PDF",
            flow = "失物清单全量导出 CSV；统计报表筛选后导出 PDF",
        )
        contractRows(files, "导出失物清单CSV").forEach { row ->
            listOf("CSV", "全量", "列头").forEach { expected ->
                assertTrue("CSV export row missing $expected: $row", row.contains(expected))
            }
            listOf("PDF", "筛选").forEach { forbidden ->
                assertFalse("CSV export row should not contain $forbidden: $row", row.contains(forbidden))
            }
        }
        contractRows(files, "导出统计报表PDF").forEach { row ->
            listOf("PDF", "筛选").forEach { expected ->
                assertTrue("PDF export row missing $expected: $row", row.contains(expected))
            }
            listOf("CSV", "列头", "引号", "换行", "公式", "全量").forEach { forbidden ->
                assertFalse("PDF export row should not contain $forbidden: $row", row.contains(forbidden))
            }
        }
    }

    @Test
    fun singleFeatureWithMultipleScopesAndFormatsKeepsEachRuleExplicit() {
        val files = buildFiles(
            features = "导出失物清单",
            flow = "失物清单支持全量导出 CSV，也支持筛选结果导出 PDF",
        )
        val rows = contractRows(files, "导出失物清单")
        rows.forEach { row ->
            listOf("全量", "筛选", "CSV", "PDF").forEach { expected ->
                assertTrue("Combined export row missing $expected: $row", row.contains(expected))
            }
        }
        val apiRow = featureRow(files.getValue("API.md"), "导出失物清单")
        assertTrue(apiRow.contains("格式 CSV"))
        assertTrue(apiRow.contains("格式 PDF"))
        val acceptanceRow = featureRow(files.getValue("ACCEPTANCE.md"), "导出失物清单")
        assertTrue(acceptanceRow.contains("CSV 核验"))
        assertTrue(acceptanceRow.contains("PDF 为真实可打开"))
    }

    @Test
    fun unspecifiedExportDoesNotInventFormatOrScope() {
        val files = buildFiles(features = "导出失物清单")
        contractRows(files, "导出失物清单").forEach { row ->
            listOf("只读原记录", "按约定（可调整推断）").forEach { expected ->
                assertTrue("Unspecified export row missing $expected: $row", row.contains(expected))
            }
            listOf("CSV", "JSON", "PDF", "Excel", "全量", "筛选", "选中").forEach { forbidden ->
                assertFalse("Should not invent $forbidden: $row", row.contains(forbidden))
            }
        }
    }

    @Test
    fun importOnlyFeatureValidatesDeduplicatesRollsBackAndNeverMentionsExport() {
        val csvFiles = buildFiles(
            features = "导入CSV失物记录",
            acceptance = "导入需校验、去重、失败回滚",
        )
        contractRows(csvFiles, "导入CSV失物记录").forEach { row ->
            listOf("导入", "CSV", "校验", "去重", "回滚", "不凭空新增字段").forEach { expected ->
                assertTrue("Import row missing $expected: $row", row.contains(expected))
            }
            assertFalse("Import-only row must not mention 导出: $row", row.contains("导出"))
        }

        val plainFiles = buildFiles(features = "导入失物数据")
        contractRows(plainFiles, "导入失物数据").forEach { row ->
            listOf("导入", "按约定（可调整推断）", "校验", "去重", "回滚").forEach { expected ->
                assertTrue("Plain import row missing $expected: $row", row.contains(expected))
            }
            listOf("CSV", "JSON", "PDF", "导出").forEach { forbidden ->
                assertFalse("Plain import row should not contain $forbidden: $row", row.contains(forbidden))
            }
        }
    }

    @Test
    fun exporterPrefixIsNotExportAndExportBeatsStatisticsQueryAndCreate() {
        val exporterFiles = buildFiles(features = "Exporter 工具")
        contractRows(exporterFiles, "Exporter 工具").forEach { row ->
            assertFalse("Exporter must not be treated as export: $row", row.contains("导出"))
        }

        val priorityFiles = buildFiles(features = "导出报表记录列表")
        val dbRow = featureRow(priorityFiles.getValue("DATABASE.md"), "导出报表记录列表")
        val apiRow = featureRow(priorityFiles.getValue("API.md"), "导出报表记录列表")
        val acceptanceRow = featureRow(priorityFiles.getValue("ACCEPTANCE.md"), "导出报表记录列表")
        assertTrue(dbRow.contains("导出类功能"))
        assertTrue(apiRow.contains("导出契约"))
        assertTrue(acceptanceRow.contains("导出"))
        listOf(dbRow, apiRow, acceptanceRow).forEach { row ->
            listOf("只读聚合", "写入核心记录表", "修改并确认后新值").forEach { forbidden ->
                assertFalse("Export must take priority over $forbidden: $row", row.contains(forbidden))
            }
        }
    }

    @Test
    fun searchUsesLiteralMatchingWithPositiveNegativeCasesAndStaysReadOnly() {
        val files = buildFiles(
            features = "按关键词搜索失物",
            flow = "搜索失物支持关键词查询",
        )
        val dbRow = featureRow(files.getValue("DATABASE.md"), "按关键词搜索失物")
        val apiRow = featureRow(files.getValue("API.md"), "按关键词搜索失物")
        val acceptanceRow = featureRow(files.getValue("ACCEPTANCE.md"), "按关键词搜索失物")
        assertTrue(dbRow.contains("只读检索"))
        assertTrue(dbRow.contains("不改动原数据"))
        assertTrue(dbRow.contains("复用核心业务实体同一字段约定"))
        listOf("字面", "特殊符号", "空关键词", "无匹配", "不修改原数据").forEach { expected ->
            assertTrue("Search API row missing $expected: $apiRow", apiRow.contains(expected))
        }
        listOf("字面", "特殊符号", "正例", "反例", "空搜索", "无匹配", "不修改原数据").forEach { expected ->
            assertTrue("Search acceptance row missing $expected: $acceptanceRow", acceptanceRow.contains(expected))
        }
        listOf(dbRow, apiRow, acceptanceRow).forEach { row ->
            assertFalse("Search row should not mention 导出: $row", row.contains("导出"))
        }
        assertTrue(
            "Search API row missing return type/ID assertion rule: $apiRow",
            apiRow.contains("明确返回类型") && apiRow.contains("按同一返回类型断言") && apiRow.contains("从实体中提取 ID"),
        )
    }

    @Test
    fun exportContractIsIdenticalAcrossAndroidWebJavaAndOtherPlatforms() {
        val platforms = listOf("ANDROID", "WEB", "JAVA", "OTHER")
        val rowsByPlatform = platforms.associateWith { platform ->
            val files = buildFiles(
                platform = platform,
                features = "导出失物清单",
                flow = "全量导出 CSV",
            )
            contractRows(files, "导出失物清单").also { rows ->
                rows.forEach { row ->
                    listOf("导出", "只读原记录", "全量", "CSV", "不覆盖旧文件").forEach { expected ->
                        assertTrue("$platform row missing $expected: $row", row.contains(expected))
                    }
                }
            }
        }
        val androidRows = requireNotNull(rowsByPlatform["ANDROID"])
        platforms.drop(1).forEach { platform ->
            assertEquals(androidRows, rowsByPlatform[platform])
        }
    }

    @Test
    fun nonPersistentSmallToolDoesNotForceDatabaseOrTables() {
        val files = buildFiles(features = "单位换算小工具")
        val dbRow = featureRow(files.getValue("DATABASE.md"), "单位换算小工具")
        assertTrue(dbRow.contains("非持久化小工具"))
        assertTrue(dbRow.contains("不强制建库或建表"))
        assertTrue(dbRow.contains("不凭空新增字段"))
        assertFalse(dbRow.contains("写入核心记录表"))
        assertFalse(dbRow.contains("导出类功能"))
    }

    private fun buildFiles(
        platform: String = "ANDROID",
        features: String,
        flow: String = "",
        acceptance: String = "",
        tech: String = "",
    ): Map<String, String> = buildAgentPack(
        project = ProjectDetailDto(
            id = 1,
            name = "校园失物招领",
            description = "校园失物招领工具",
            platform = platform,
        ),
        origin = null,
        notes = PlanNotes(
            features = features,
            flow = flow,
            acceptance = acceptance,
            tech = tech,
        ),
    )

    private fun contractRows(files: Map<String, String>, title: String): List<String> =
        listOf("DATABASE.md", "API.md", "ACCEPTANCE.md").map { path ->
            featureRow(files.getValue(path), title)
        }

    private fun featureRow(doc: String, title: String): String =
        doc.lineSequence().firstOrNull { line ->
            line.trimStart().startsWith("| F") && line.contains("| $title |")
        } ?: error("Missing feature row for $title")
}
