package com.linggou.app

import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.feature.project.PlanNotes
import com.linggou.app.feature.project.buildAgentPack
import com.linggou.app.feature.project.desktopSpec
import com.linggou.app.feature.project.withDesktopSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopPackTest {

    private fun desktopProject(): ProjectDetailDto = ProjectDetailDto(
        id = 1,
        name = "桌面端课程项目",
        description = "",
        platform = "DESKTOP",
        durationTag = "COURSE_2W",
        collabMode = "HUMAN_TEAM",
    )

    private fun inline(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

    private fun buildPack(os: String, stack: String, teacherBody: String): Map<String, String> {
        val tech = withDesktopSelection(teacherBody, os, stack)
        val files = buildAgentPack(
            project = desktopProject(),
            origin = null,
            notes = PlanNotes(
                features = "本地任务记录\n数据导入导出",
                tech = tech,
                acceptance = "核心功能可在桌面主窗口完成",
            ),
        )
        assertDesktopOutput(teacherBody, tech, files)
        return files
    }

    private fun assertDesktopOutput(
        teacherBody: String,
        tech: String,
        files: Map<String, String>,
    ) {
        val spec = desktopSpec(tech)
        val agents = files.getValue("AGENTS.md")
        val prd = files.getValue("PRD.md")
        val design = files.getValue("DESIGN.md")
        val arch = files.getValue("ARCHITECTURE.md")
        val database = files.getValue("DATABASE.md")
        val api = files.getValue("API.md")
        val tasks = files.getValue("TASKS.md")
        val acceptance = files.getValue("ACCEPTANCE.md")

        val expectedOs = inline(spec.os)
        val expectedStack = inline(spec.stack)
        val expectedBuild = inline(spec.build)
        val expectedTest = inline(spec.test)
        val expectedArtifact = inline(spec.artifact)
        val expectedStorage = inline(spec.storage)
        val expectedSummary = inline(spec.summary)
        val firstStructureLine = spec.structure
            .lines()
            .map { it.trim() }
            .first { it.isNotBlank() && !it.startsWith("`") }

        assertTrue("spec.os 应返回实际系统", expectedOs.isNotBlank())
        assertTrue("spec.stack 应返回实际推荐技术栈", expectedStack.isNotBlank())

        assertTrue(agents.contains(expectedOs))
        assertTrue(agents.contains(expectedStack))
        assertTrue(agents.contains(expectedBuild))
        assertTrue(agents.contains(expectedTest))
        assertTrue(agents.contains(expectedArtifact))
        assertTrue(agents.contains("主窗口"))
        assertTrue(agents.contains("缩放"))
        assertTrue(agents.contains("键盘"))
        assertTrue(agents.contains("本地文件"))
        assertTrue(agents.contains("权限"))

        assertTrue(prd.contains(expectedOs))
        assertTrue(prd.contains(expectedStack))
        assertTrue(prd.contains(expectedArtifact))
        assertTrue(prd.contains(expectedStorage))

        assertTrue(design.contains("桌面主窗口"))
        assertTrue(design.contains(expectedOs))
        assertTrue(design.contains("缩放"))
        assertTrue(design.contains("键盘"))

        assertTrue(arch.contains(expectedOs))
        assertTrue(arch.contains(expectedStack))
        assertTrue(arch.contains(expectedBuild))
        assertTrue(arch.contains(expectedTest))
        assertTrue(arch.contains(expectedArtifact))
        assertTrue(arch.contains(expectedStorage))
        if (expectedSummary.isNotBlank()) {
            assertTrue(arch.contains(expectedSummary))
        }
        assertTrue(arch.contains(firstStructureLine))
        assertTrue(arch.contains(teacherBody))

        assertTrue(database.contains(expectedStorage))
        assertTrue(database.contains(teacherBody))

        assertTrue(api.contains(expectedStack))
        assertTrue(api.contains(teacherBody))

        assertTrue(tasks.contains(expectedOs))
        assertTrue(tasks.contains(expectedStack))
        assertTrue(tasks.contains(expectedBuild))
        assertTrue(tasks.contains(expectedTest))
        assertTrue(tasks.contains(expectedArtifact))
        assertTrue(tasks.contains(teacherBody))
        assertTrue(tasks.contains("主窗口"))
        assertTrue(tasks.contains("缩放"))
        assertTrue(tasks.contains("键盘"))
        assertTrue(tasks.contains("本地文件"))
        assertTrue(tasks.contains("权限"))

        assertTrue(acceptance.contains(expectedOs))
        assertTrue(acceptance.contains(expectedStack))
        assertTrue(acceptance.contains(expectedArtifact))
        assertTrue(acceptance.contains("主窗口"))
        assertTrue(acceptance.contains("缩放"))
        assertTrue(acceptance.contains("键盘"))
        assertTrue(acceptance.contains("本地文件"))
        assertTrue(acceptance.contains("权限"))

        listOf(agents, prd, design, arch, database, api, tasks, acceptance).forEach { doc ->
            assertFalse(doc.contains("Jetpack Compose"))
            assertFalse(doc.contains("Material 3"))
            assertFalse(doc.contains("Room（SQLite）"))
            assertFalse(doc.contains("Vite + React"))
            assertFalse(doc.contains("localStorage / IndexedDB"))
            assertFalse(doc.contains("底部活动指示器"))
        }
    }

    @Test
    fun `windows wpf desktop pack uses desktop profile`() {
        buildPack(
            os = "Windows",
            stack = "C# + WPF",
            teacherBody = "老师要求：在 Windows 上使用 C# + WPF 开发离线桌面工具，数据保存在本地文件。",
        )
    }

    @Test
    fun `linux pyside6 desktop pack uses desktop profile`() {
        buildPack(
            os = "Linux",
            stack = "Python + PySide6",
            teacherBody = "课程要求：在 Linux 上使用 Python + PySide6 完成本地数据管理桌面应用。",
        )
    }

    @Test
    fun `cross platform tauri desktop pack uses desktop profile`() {
        buildPack(
            os = "跨平台",
            stack = "TypeScript + Tauri",
            teacherBody = "要求：使用 TypeScript + Tauri 构建跨平台桌面应用，所有数据本地离线保存。",
        )
    }

    @Test
    fun `auto recommendation keeps teacher framework and cross platform default`() {
        val teacherBody = "老师指定使用 C# + WPF 完成课程设计，不强制覆盖为其他框架。"
        val tech = withDesktopSelection(teacherBody, "Windows", "自动推荐")
        val spec = desktopSpec(tech)
        assertTrue(inline(spec.stack).contains("WPF"))

        val files = buildAgentPack(
            project = desktopProject(),
            origin = null,
            notes = PlanNotes(features = "本地台账管理", tech = tech),
        )
        assertTrue(files.getValue("ARCHITECTURE.md").contains(teacherBody))
        assertTrue(files.getValue("ARCHITECTURE.md").contains(inline(spec.stack)))
        assertFalse(files.getValue("ARCHITECTURE.md").contains("Jetpack Compose"))

        val defaultSpec = desktopSpec("")
        assertEquals("跨平台", defaultSpec.os)
        assertTrue(defaultSpec.stack.isNotBlank())

        val defaultFiles = buildAgentPack(
            project = desktopProject(),
            origin = null,
            notes = PlanNotes(features = "本地台账管理", tech = ""),
        )
        assertTrue(defaultFiles.getValue("PRD.md").contains("跨平台"))
        assertFalse(defaultFiles.getValue("ARCHITECTURE.md").contains("Room（SQLite）"))
    }

    @Test
    fun `teacher stack outside preset options is preserved as authoritative`() {
        val teacherBody = "必须使用 Flutter Desktop 与本地 SQLite 完成，不接受更换框架。"
        val tech = withDesktopSelection(teacherBody, "Windows", "自动推荐")
        val spec = desktopSpec(tech)
        assertTrue(inline(spec.stack).contains("Flutter"))

        val files = buildAgentPack(
            project = desktopProject(),
            origin = null,
            notes = PlanNotes(features = "本地台账管理", tech = tech),
        )
        assertTrue(files.getValue("ARCHITECTURE.md").contains(teacherBody))
        assertTrue(files.getValue("ARCHITECTURE.md").contains("Flutter Desktop"))
        assertFalse(files.getValue("ARCHITECTURE.md").contains("C# + WPF"))
        assertTrue(files.getValue("AGENTS.md").contains("Flutter Desktop"))
    }
}
