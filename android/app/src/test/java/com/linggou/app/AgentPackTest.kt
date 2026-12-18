package com.linggou.app.feature.project

import com.linggou.app.core.network.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class AgentPackTest {

    @Test
    fun defaultProjectWithDraftFeaturesGeneratesNineCoreFilesAndClaudePointsToAgents() {
        val project = createProject(
            name = "灵狗记账",
            description = "轻量个人消费记录工具"
        )
        val notes = PlanNotes(
            features = "快速记账\n月度统计",
            tech = "Kotlin Compose",
            audience = "年轻上班族",
            acceptance = "记账数据本地持久化"
        )

        val files = buildAgentPack(project = project, origin = null, notes = notes)

        val expectedFiles = setOf(
            "AGENTS.md",
            "CLAUDE.md",
            "PRD.md",
            "DESIGN.md",
            "ARCHITECTURE.md",
            "DATABASE.md",
            "API.md",
            "TASKS.md",
            "ACCEPTANCE.md"
        )
        assertEquals(expectedFiles, files.keys)
        expectedFiles.forEach { path ->
            assertTrue("Expected $path to be non-blank", files.getValue(path).isNotBlank())
        }
        assertTrue(files.getValue("CLAUDE.md").contains("AGENTS.md"))
    }

    @Test
    fun draftFeaturesOverrideDescriptionAndExcludeLegacyTasksUnselectedProposalsAndMemberSecrets() {
        val selectedProposal = AiThemeProposalDto(
            title = "选中主题方案",
            subtitle = "高效极简记账",
            platform = "ANDROID",
            durationTag = "2周",
            highlights = listOf("方案默认亮点")
        )
        val unselectedProposal = AiThemeProposalDto(
            title = "未选废弃方案标题",
            subtitle = "未选废弃副标题",
            platform = "ANDROID",
            durationTag = "4周",
            highlights = listOf("未选废弃亮点")
        )
        val project = createProject(
            name = "校园记账助手",
            description = "面向大学生的记账工具。\n首版功能：旧需求",
            inviteCode = "INVITE-SECRET-9527",
            tasks = listOf(
                ProjectTaskDto(
                    id = 11,
                    title = "旧任务初始化脚手架",
                    agentBrief = "旧任务指令BRIEF_LEGACY_99"
                )
            ),
            members = listOf(
                ProjectMemberDto(
                    userId = 7,
                    nickname = "内部成员王五",
                    account = "wangwu_private_acct"
                )
            )
        )
        val notes = PlanNotes(
            features = "智能记账\n预算提醒",
            tech = "Kotlin + Jetpack Compose",
            audience = "在校大学生",
            acceptance = "离线启动两秒内完成且账单不丢失"
        )
        val origin = PlanOrigin(
            proposals = listOf(selectedProposal, unselectedProposal),
            selected = 0
        )

        val files = buildAgentPack(project = project, origin = origin, notes = notes)

        listOf("PRD.md", "TASKS.md", "ACCEPTANCE.md").forEach { path ->
            val content = files.getValue(path)
            assertTrue("$path should contain F01", content.contains("F01"))
            assertTrue("$path should contain F02", content.contains("F02"))
            assertTrue("$path should contain 智能记账", content.contains("智能记账"))
            assertTrue("$path should contain 预算提醒", content.contains("预算提醒"))
        }
        assertTrue(
            files.getValue("ACCEPTANCE.md").contains("离线启动两秒内完成且账单不丢失")
        )

        val allContent = files.values.joinToString("\n")
        val forbiddenFragments = listOf(
            "旧需求",
            "旧任务初始化脚手架",
            "旧任务指令BRIEF_LEGACY_99",
            "未选废弃方案标题",
            "未选废弃副标题",
            "未选废弃亮点",
            "INVITE-SECRET-9527",
            "内部成员王五",
            "wangwu_private_acct"
        )
        forbiddenFragments.forEach { forbidden ->
            assertFalse("Should not export: $forbidden", allContent.contains(forbidden))
        }
    }

    @Test
    fun descriptionFeaturesTakePriorityOverSelectedProposalWhenDraftIsBlank() {
        val selectedProposal = AiThemeProposalDto(
            title = "备选规划方案",
            subtitle = "备选副标题",
            platform = "ANDROID",
            durationTag = "2周",
            highlights = listOf("回退方案功能甲", "回退方案功能乙")
        )
        val project = createProject(
            name = "学习专注工具",
            description = "帮助学生保持专注。\n首版功能：离线笔记同步"
        )
        val origin = PlanOrigin(
            proposals = listOf(selectedProposal),
            selected = 0
        )

        val files = buildAgentPack(project = project, origin = origin, notes = PlanNotes())

        listOf("PRD.md", "TASKS.md", "ACCEPTANCE.md").forEach { path ->
            val content = files.getValue(path)
            assertTrue("$path should contain F01", content.contains("F01"))
            assertTrue("$path should contain 离线笔记同步", content.contains("离线笔记同步"))
            assertFalse("$path should not use fallback highlight", content.contains("回退方案功能甲"))
            assertFalse("$path should not use fallback highlight", content.contains("回退方案功能乙"))
        }
    }

    @Test
    fun selectedProposalHighlightsUsedAsFallbackWhenDraftAndDescriptionHaveNoFeatures() {
        val unselectedProposal = AiThemeProposalDto(
            title = "未选宠物方案",
            subtitle = "宠物喂养提醒",
            platform = "ANDROID",
            durationTag = "3周",
            highlights = listOf("未选喂食记录")
        )
        val selectedProposal = AiThemeProposalDto(
            title = "健康运动方案",
            subtitle = "日常习惯养成",
            platform = "ANDROID",
            durationTag = "2周",
            highlights = listOf("步数统计", "喝水提醒")
        )
        val project = createProject(
            name = "轻健康打卡",
            description = "记录每日基础健康习惯的移动应用"
        )
        val origin = PlanOrigin(
            proposals = listOf(unselectedProposal, selectedProposal),
            selected = 1
        )

        val files = buildAgentPack(project = project, origin = origin, notes = PlanNotes())

        listOf("PRD.md", "TASKS.md", "ACCEPTANCE.md").forEach { path ->
            val content = files.getValue(path)
            assertTrue("$path should contain F01", content.contains("F01"))
            assertTrue("$path should contain F02", content.contains("F02"))
            assertTrue("$path should contain 步数统计", content.contains("步数统计"))
            assertTrue("$path should contain 喝水提醒", content.contains("喝水提醒"))
        }
        val allContent = files.values.joinToString("\n")
        assertFalse(allContent.contains("未选宠物方案"))
        assertFalse(allContent.contains("未选喂食记录"))
    }

    @Test
    fun missingFeaturesThrowsIllegalArgumentExceptionWithExpectedMessage() {
        val project = createProject(
            name = "空白项目",
            description = "尚未填写任何功能范围的项目简介"
        )

        try {
            buildAgentPack(project = project, origin = null, notes = PlanNotes())
            fail("Expected IllegalArgumentException when no initial features exist")
        } catch (e: IllegalArgumentException) {
            assertEquals("请先在项目规划书填写首版功能并保存草稿", e.message)
        }
    }

    @Test
    fun pageSkillAndMoodboardAddSanitizedSkillAndReferenceFilesWithoutSensitiveMetadata() {
        val project = createProject(
            name = "灵感设计项目",
            description = "视觉规范与界面参考整合",
            pageSkill = PageSkillDto(
                id = 501,
                slug = "../evil/../../compose-cards",
                name = "极简卡片规范",
                rules = listOf("主色调保持高对比度", "统一圆角与留白节奏"),
                installCmd = "npx skills add internal/compose-cards"
            ),
            moodboard = listOf(
                MoodboardItemDto(
                    id = 301,
                    uiExampleId = 401,
                    title = "清新账本首页参考",
                    techStack = "Compose Material3",
                    coverImageUrl = "https://cdn.example.com/private/cover-301.png",
                    addedBy = "设计师李四"
                )
            )
        )
        val notes = PlanNotes(features = "卡片首页\n主题切换")

        val files = buildAgentPack(project = project, origin = null, notes = notes)

        val skillPath = requireNotNull(
            files.keys.firstOrNull { path ->
                path.startsWith("skills/") && path.endsWith("/SKILL.md")
            }
        ) { "Expected SKILL.md under skills/" }
        val referencePath = requireNotNull(
            files.keys.firstOrNull { path ->
                path == "references/README.md" ||
                    (path.startsWith("skills/") && path.endsWith("/references/README.md"))
            }
        ) { "Expected references/README.md" }

        assertTrue(files.getValue(skillPath).isNotBlank())
        assertTrue(files.getValue(referencePath).isNotBlank())
        assertTrue(files.getValue(skillPath).contains("极简卡片规范"))
        assertTrue(files.getValue(referencePath).contains("清新账本首页参考"))

        files.keys.forEach { path ->
            assertFalse("Path traversal detected: $path", path.contains(".."))
            assertFalse("Absolute path detected: $path", path.startsWith("/"))
            assertFalse("Backslash detected: $path", path.contains("\\"))
        }

        val allContent = files.values.joinToString("\n")
        assertFalse(allContent.contains("https://cdn.example.com/private/cover-301.png"))
        assertFalse(allContent.contains("npx skills add internal/compose-cards"))
        assertFalse(allContent.contains("设计师李四"))
    }

    @Test
    fun agentPackFilenameRemovesDangerousCharsAndPreservesChineseWithZipExtension() {
        val safeName = agentPackFilename("../灵狗/项目\\规划:*?\"<>|助手")

        assertTrue(safeName.endsWith(".zip"))
        assertTrue(safeName.contains("灵狗"))
        assertTrue(safeName.contains("项目"))
        assertTrue(safeName.contains("规划"))
        assertTrue(safeName.contains("助手"))
        assertFalse(safeName.contains("/"))
        assertFalse(safeName.contains("\\"))
        assertFalse(safeName.contains(".."))
        listOf(':', '*', '?', '"', '<', '>', '|').forEach { forbidden ->
            assertFalse("Filename should not contain $forbidden", safeName.contains(forbidden))
        }

        val fallbackName = agentPackFilename(" / \\ .. : * ? ")
        assertTrue(fallbackName.endsWith(".zip"))
        assertTrue(fallbackName.removeSuffix(".zip").isNotBlank())
        assertFalse(fallbackName.contains("/"))
        assertFalse(fallbackName.contains("\\"))
        assertFalse(fallbackName.contains(".."))
    }

    @Test
    fun writeAgentPackWritesAllEntriesWithExactPathsAndUtf8Content() {
        val project = createProject(
            name = "压缩校验项目",
            description = "校验压缩包完整还原",
            pageSkill = PageSkillDto(
                id = 502,
                slug = "clean-ui",
                name = "干净排版规范",
                rules = listOf("层级清晰"),
                installCmd = "npx install-ignored"
            ),
            moodboard = listOf(
                MoodboardItemDto(
                    id = 302,
                    uiExampleId = 402,
                    title = "列表页样式参考",
                    techStack = "Jetpack Compose",
                    coverImageUrl = "https://cdn.example.com/ignored.png",
                    addedBy = "成员甲"
                )
            )
        )
        val notes = PlanNotes(
            features = "核心列表\n详情编辑",
            tech = "Kotlin 2.1",
            audience = "移动端开发者",
            acceptance = "支持中文与特殊符号验收"
        )
        val originalFiles = buildAgentPack(project = project, origin = null, notes = notes)

        val output = ByteArrayOutputStream()
        writeAgentPack(output, originalFiles)

        val extracted = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                assertFalse("Unexpected directory entry: ${entry.name}", entry.isDirectory)
                val entryBytes = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val read = zip.read(buffer)
                    if (read == -1) break
                    entryBytes.write(buffer, 0, read)
                }
                val content = entryBytes.toString(Charsets.UTF_8.name())
                assertNull("Duplicate zip entry: ${entry.name}", extracted.put(entry.name, content))
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        assertEquals(originalFiles.keys, extracted.keys)
        assertEquals(originalFiles, extracted)
    }

    private fun createProject(
        id: Int = 1,
        name: String = "示例项目",
        description: String = "",
        platform: String = "ANDROID",
        inviteCode: String = "CODE-0001",
        tasks: List<ProjectTaskDto> = emptyList(),
        members: List<ProjectMemberDto> = emptyList(),
        moodboard: List<MoodboardItemDto> = emptyList(),
        pageSkill: PageSkillDto? = null
    ): ProjectDetailDto = ProjectDetailDto(
        id = id,
        name = name,
        description = description,
        platform = platform,
        inviteCode = inviteCode,
        tasks = tasks,
        members = members,
        moodboard = moodboard,
        pageSkill = pageSkill
    )
}
