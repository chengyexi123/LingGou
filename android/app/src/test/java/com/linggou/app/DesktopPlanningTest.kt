package com.linggou.app

import com.linggou.app.feature.project.IdeaDraft
import com.linggou.app.feature.project.PlanNotes
import com.linggou.app.feature.project.desktopSpec
import com.linggou.app.feature.project.desktopStacks
import com.linggou.app.feature.project.desktopSystems
import com.linggou.app.feature.project.mergeRequirementDocument
import com.linggou.app.feature.project.parseCreationDraft
import com.linggou.app.feature.project.withDesktopSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopPlanningTest {

    @Test
    fun `desktop options match collaboration contract`() {
        assertEquals(listOf("跨平台", "Windows", "macOS", "Linux"), desktopSystems)
        assertEquals(
            listOf(
                "自动推荐",
                "C# + WPF",
                "C# + Avalonia",
                "Python + PySide6",
                "TypeScript + Electron",
                "TypeScript + Tauri",
                "Java + JavaFX",
                "C++ + Qt",
                "Swift + SwiftUI",
            ),
            desktopStacks,
        )
    }

    @Test
    fun `default spec uses cross platform system and a concrete stack`() {
        val spec = desktopSpec("")

        assertEquals("跨平台", spec.os)
        assertEquals("TypeScript + Electron", spec.stack)
        assertNotEquals("自动推荐", spec.stack)
        assertTrue(spec.build.isNotBlank())
        assertTrue(spec.test.isNotBlank())
        assertTrue(spec.artifact.isNotBlank())
        assertTrue(spec.storage.isNotBlank())
        assertTrue(spec.structure.isNotBlank())
        assertTrue(spec.summary.isNotBlank())
    }

    @Test
    fun `withDesktopSelection replaces only leading header and preserves teacher body`() {
        val body = "老师要求：必须用 WPF 完成 Windows 桌面客户端，本地 JSON 存储。"
        val first = withDesktopSelection(body, "Windows", "自动推荐")

        assertEquals("目标系统：Windows\n桌面技术栈：自动推荐\n$body", first)
        assertEquals("目标系统：Windows", first.lines()[0])
        assertEquals("桌面技术栈：自动推荐", first.lines()[1])

        val second = withDesktopSelection(first, "macOS", "C# + Avalonia")
        assertTrue(second.startsWith("目标系统：macOS\n桌面技术栈：C# + Avalonia\n"))
        assertTrue(second.endsWith(body))
        assertFalse(second.contains("目标系统：Windows"))
        assertEquals(1, Regex("目标系统：").findAll(second).count())
        assertEquals(1, Regex("桌面技术栈：").findAll(second).count())

        val multiLineBody = "第一行：老师要求\n第二行：本地 JSON 存储"
        assertEquals(
            "目标系统：Linux\n桌面技术栈：C++ + Qt\n$multiLineBody",
            withDesktopSelection(withDesktopSelection(multiLineBody, "Windows", "自动推荐"), "Linux", "C++ + Qt"),
        )
    }

    @Test
    fun `unselected system defaults to cross platform`() {
        val tech = withDesktopSelection("使用 Electron 开发跨平台桌面应用。", "", "自动推荐")

        assertTrue(tech.startsWith("目标系统：跨平台\n桌面技术栈：自动推荐\n"))
        val spec = desktopSpec(tech)
        assertEquals("跨平台", spec.os)
        assertEquals("TypeScript + Electron", spec.stack)

        val blankSystem = desktopSpec(withDesktopSelection("", "   ", ""))
        assertEquals("跨平台", blankSystem.os)
        assertEquals("TypeScript + Electron", blankSystem.stack)
    }

    @Test
    fun `auto recommendation prefers teacher body over target system default`() {
        val javaFxOnWindows = desktopSpec(
            withDesktopSelection("老师要求使用 JavaFX 开发桌面应用。", "Windows", "自动推荐"),
        )
        assertEquals("Windows", javaFxOnWindows.os)
        assertEquals("Java + JavaFX", javaFxOnWindows.stack)

        val wpfOnMac = desktopSpec(
            withDesktopSelection("老师指定使用 C# + WPF，不接受更换框架。", "macOS", "自动推荐"),
        )
        assertEquals("macOS", wpfOnMac.os)
        assertEquals("C# + WPF", wpfOnMac.stack)

        val storedAuto = desktopSpec("目标系统：Windows\n桌面技术栈：自动推荐\n使用 Python + PySide6 开发。")
        assertEquals("Windows", storedAuto.os)
        assertEquals("Python + PySide6", storedAuto.stack)
    }

    @Test
    fun `auto recommendation falls back to default stack per target system`() {
        val genericBody = "老师未指定具体技术框架，仅要求完成课程桌面应用。"

        assertEquals(
            "C# + WPF",
            desktopSpec(withDesktopSelection(genericBody, "Windows", "自动推荐")).stack,
        )
        assertEquals(
            "Swift + SwiftUI",
            desktopSpec(withDesktopSelection(genericBody, "macOS", "自动推荐")).stack,
        )
        assertEquals(
            "C++ + Qt",
            desktopSpec(withDesktopSelection(genericBody, "Linux", "自动推荐")).stack,
        )
        assertEquals(
            "TypeScript + Electron",
            desktopSpec(withDesktopSelection(genericBody, "跨平台", "自动推荐")).stack,
        )
    }

    @Test
    fun `explicit stack selection wins and stays stored as selected`() {
        val body = "老师提到 JavaFX，但学生改选 Python + PySide6。"
        val tech = withDesktopSelection(body, "Windows", "Python + PySide6")
        val spec = desktopSpec(tech)

        assertTrue(tech.startsWith("目标系统：Windows\n桌面技术栈：Python + PySide6\n"))
        assertTrue(tech.endsWith(body))
        assertEquals("Windows", spec.os)
        assertEquals("Python + PySide6", spec.stack)
    }

    @Test
    fun `out of option languages and frameworks are authoritative`() {
        val flutterTech = withDesktopSelection(
            "必须使用 Flutter Desktop 与本地 SQLite 完成，不接受更换框架。",
            "Windows",
            "自动推荐",
        )
        val flutter = desktopSpec(flutterTech)
        assertEquals("Windows", flutter.os)
        assertTrue(flutter.stack.contains("Flutter"))
        assertTrue(flutter.storage.contains("SQLite"))
        assertTrue(flutter.build.contains("flutter build windows"))

        val goTech = withDesktopSelection(
            "老师指定 Go + Fyne 开发 Windows 桌面客户端，数据放本地文件。",
            "Windows",
            "自动推荐",
        )
        val go = desktopSpec(goTech)
        assertEquals("Windows", go.os)
        assertEquals("Go + Fyne", go.stack)
        assertTrue(go.build.contains("go build"))
        assertTrue(go.summary.contains("Go + Fyne"))
        assertFalse(go.summary.contains("C# + WPF"))
        assertTrue(goTech.endsWith("老师指定 Go + Fyne 开发 Windows 桌面客户端，数据放本地文件。"))

        val tk = desktopSpec(withDesktopSelection("按老师要求使用 Python + Tkinter 实现。", "Linux", "自动推荐"))
        assertEquals("Linux", tk.os)
        assertEquals("Python + Tkinter", tk.stack)
        assertTrue(tk.test.contains("pytest"))
    }

    @Test
    fun `teacher wording is preserved and not duplicated across reselection`() {
        val body = "老师要求：必须用 C# + WPF，本地 JSON 存储，不得改用 Electron。"
        val once = withDesktopSelection(body, "Windows", "自动推荐")
        val twice = withDesktopSelection(once, "Windows", "自动推荐")

        assertEquals(once, twice)
        assertEquals(1, Regex("C# \\+ WPF").findAll(twice).count())
        assertEquals("C# + WPF", desktopSpec(twice).stack)
    }

    @Test
    fun `withDesktopSelection never silently truncates long teacher requirements`() {
        val longBody = "老师硬性要求".repeat(80)
        val selected = withDesktopSelection(longBody, "Windows", "自动推荐")

        assertTrue(selected.endsWith(longBody))
        assertTrue(selected.length > longBody.length)
        assertFalse(selected.contains("…"))
    }

    @Test
    fun `spec provides stack specific build test and fields for multiple systems and stacks`() {
        val cases = listOf(
            Triple("C# + WPF", "Windows", "dotnet"),
            Triple("C# + Avalonia", "跨平台", "dotnet"),
            Triple("Python + PySide6", "Linux", "PySide6"),
            Triple("TypeScript + Electron", "Windows", "electron-builder"),
            Triple("TypeScript + Tauri", "macOS", "tauri"),
            Triple("Java + JavaFX", "跨平台", "mvn"),
            Triple("C++ + Qt", "Linux", "cmake"),
            Triple("Swift + SwiftUI", "macOS", "xcodebuild"),
        )
        cases.forEach { (stack, os, buildHint) ->
            val tech = withDesktopSelection("老师要求：$stack。", os, stack)
            val spec = desktopSpec(tech)

            assertEquals(stack, spec.stack)
            assertEquals(os, spec.os)
            assertTrue(spec.build.isNotBlank())
            assertTrue(spec.test.isNotBlank())
            assertTrue(spec.artifact.isNotBlank())
            assertTrue(spec.storage.isNotBlank())
            assertTrue(spec.structure.isNotBlank())
            assertTrue(spec.summary.isNotBlank())
            assertTrue("build for $stack should mention $buildHint: ${spec.build}", spec.build.contains(buildHint))
        }
    }

    @Test
    fun `artifact distinguishes target system and avoids assuming signing certificates`() {
        val crossPlatformStacks = listOf(
            "C# + Avalonia",
            "Python + PySide6",
            "TypeScript + Electron",
            "TypeScript + Tauri",
            "Java + JavaFX",
            "C++ + Qt",
        )
        crossPlatformStacks.forEach { stack ->
            val win = desktopSpec(withDesktopSelection("", "Windows", stack)).artifact
            val mac = desktopSpec(withDesktopSelection("", "macOS", stack)).artifact
            val linux = desktopSpec(withDesktopSelection("", "Linux", stack)).artifact

            assertNotEquals("$stack Windows and macOS artifacts should differ", win, mac)
            assertNotEquals("$stack macOS and Linux artifacts should differ", mac, linux)
            assertTrue("$stack Windows artifact should mention Windows", win.contains("Windows"))
            assertTrue("$stack macOS artifact should mention macOS", mac.contains("macOS"))
            assertTrue("$stack Linux artifact should mention Linux", linux.contains("Linux"))
            assertTrue(
                "$stack macOS artifact should not assume a certificate",
                mac.contains("未假设") || mac.contains("不假设"),
            )
        }

        val swiftOnMac = desktopSpec(withDesktopSelection("", "macOS", "Swift + SwiftUI")).artifact
        assertTrue(swiftOnMac.contains("macOS"))
        assertTrue(swiftOnMac.contains("未签名"))
        assertTrue(swiftOnMac.contains("不假设"))
    }

    @Test
    fun `exclusive stacks resolve actual system when target is default cross platform`() {
        val wpf = desktopSpec(withDesktopSelection("使用 WPF 开发桌面工具。", "跨平台", "自动推荐"))
        assertEquals("Windows", wpf.os)
        assertEquals("C# + WPF", wpf.stack)

        val swift = desktopSpec(withDesktopSelection("使用 SwiftUI 开发桌面应用。", "跨平台", "自动推荐"))
        assertEquals("macOS", swift.os)
        assertEquals("Swift + SwiftUI", swift.stack)

        val swiftWithBodyOs = desktopSpec("Windows 桌面客户端\n使用 WPF 开发")
        assertEquals("Windows", swiftWithBodyOs.os)
        assertEquals("C# + WPF", swiftWithBodyOs.stack)
    }

    @Test
    fun `raw teacher text without header resolves system and stack`() {
        val windows = desktopSpec("Windows 桌面客户端\n使用 C# + WPF 开发，本地文件存储")
        assertEquals("Windows", windows.os)
        assertEquals("C# + WPF", windows.stack)

        val multiOs = desktopSpec("macOS / Linux / PC 桌面端\n使用 Electron 开发")
        assertEquals("跨平台", multiOs.os)
        assertEquals("TypeScript + Electron", multiOs.stack)
    }

    @Test
    fun `storage follows requirement and never forces a database`() {
        val local = desktopSpec(
            withDesktopSelection("离线运行，无需联网也无需数据库，使用本地 JSON 文件保存。", "Windows", "自动推荐"),
        )
        assertTrue(local.storage.contains("本地文件"))
        assertFalse(local.storage.contains("SQLite"))
        assertFalse(local.storage.contains("服务器"))

        val sqlite = desktopSpec(
            withDesktopSelection("使用 Electron 开发，数据用 SQLite 保存。", "Windows", "自动推荐"),
        )
        assertTrue(sqlite.storage.contains("SQLite"))
        assertFalse(sqlite.storage.contains("服务器存储"))

        val server = desktopSpec(
            withDesktopSelection("桌面端通过后端 REST API 访问服务器数据，不要求本地数据库。", "Windows", "自动推荐"),
        )
        assertTrue(server.storage.contains("服务器"))
        assertTrue(server.storage.contains("API"))
        assertTrue(server.storage.contains("不强制"))
        assertFalse(server.storage.contains("SQLite"))

        val unspecified = desktopSpec(withDesktopSelection("使用 C# + WPF 开发台账工具。", "Windows", "自动推荐"))
        assertTrue(unspecified.storage.contains("本地文件"))
        assertTrue(unspecified.storage.contains("不强制"))
        assertFalse(unspecified.storage.contains("SQLite"))
    }

    @Test
    fun `structure starts with plain directory lines for pack consumers`() {
        desktopStacks.filter { it != "自动推荐" }.forEach { stack ->
            val spec = desktopSpec(withDesktopSelection("", "Windows", stack))
            val first = spec.structure.lines().map { it.trim() }.first { it.isNotBlank() }
            assertFalse("$stack structure should not start with backtick", first.startsWith("`"))
        }
    }

    @Test
    fun `desktop import keeps system and tech raw text without duplication`() {
        val doc = """
            项目名称：桌面台账
            目标平台：Windows 桌面客户端
            技术栈：C# + WPF
            编程语言：C#
            开发环境：Visual Studio 2022
            功能需求
            台账录入
            数据导出
        """.trimIndent()
        val result = mergeRequirementDocument(IdeaDraft(), doc)
        val draft = result.draft

        assertEquals("桌面台账", draft.customName)
        assertEquals("DESKTOP", draft.platform)
        val tech = draft.imported.tech
        assertTrue("system raw text should be kept", tech.contains("Windows 桌面客户端"))
        assertTrue("tech heading content should be kept", tech.contains("C# + WPF"))
        assertTrue("language heading content should be kept", tech.contains("C#"))
        assertTrue("dev environment heading content should be kept", tech.contains("Visual Studio 2022"))
        assertEquals(1, Regex("Windows 桌面客户端").findAll(tech).count())
        assertTrue(result.notices.isEmpty())

        val spec = desktopSpec(tech)
        assertEquals("Windows", spec.os)
        assertEquals("C# + WPF", spec.stack)

        val parsed = parseCreationDraft(draft)
        assertEquals(tech, parsed.notes.tech)
    }

    @Test
    fun `desktop import recognizes javafx and multi os task books`() {
        val javaFx = mergeRequirementDocument(
            IdeaDraft(platform = ""),
            "开发平台：JavaFX 桌面应用\n功能需求\n记账录入\n收支统计",
        ).draft
        assertEquals("DESKTOP", javaFx.platform)
        assertEquals("JavaFX 桌面应用", javaFx.imported.tech)
        val javaFxSpec = desktopSpec(javaFx.imported.tech)
        assertEquals("跨平台", javaFxSpec.os)
        assertEquals("Java + JavaFX", javaFxSpec.stack)

        val multiOsDoc = """
            运行平台：macOS / Linux / PC 桌面端
            技术栈：TypeScript + Electron
            编程语言：TypeScript
            开发环境：VS Code + Node.js 20
            功能需求
            笔记同步
            标签检索
        """.trimIndent()
        val multiOs = mergeRequirementDocument(IdeaDraft(), multiOsDoc).draft
        assertEquals("DESKTOP", multiOs.platform)
        val tech = multiOs.imported.tech
        assertTrue(tech.contains("macOS / Linux / PC 桌面端"))
        assertTrue(tech.contains("TypeScript + Electron"))
        assertTrue(tech.contains("VS Code + Node.js 20"))
        assertEquals(1, Regex("macOS / Linux / PC 桌面端").findAll(tech).count())
        val spec = desktopSpec(tech)
        assertEquals("跨平台", spec.os)
        assertEquals("TypeScript + Electron", spec.stack)
        assertTrue(spec.artifact.contains("跨平台"))
    }

    @Test
    fun `desktop import does not duplicate system text already present in tech body`() {
        val doc = """
            目标平台：Windows 桌面客户端
            技术要求
            基于 Windows 桌面客户端使用 C# + WPF 开发，本地 SQLite 存储
            功能需求
            设备台账
            巡检记录
        """.trimIndent()
        val draft = mergeRequirementDocument(IdeaDraft(platform = ""), doc).draft

        assertEquals("DESKTOP", draft.platform)
        val tech = draft.imported.tech
        assertEquals(1, Regex("Windows 桌面客户端").findAll(tech).count())
        assertTrue(tech.contains("基于 Windows 桌面客户端使用 C# + WPF 开发"))
        assertEquals("Windows", desktopSpec(tech).os)
        assertEquals("C# + WPF", desktopSpec(tech).stack)
    }

    @Test
    fun `desktop reimport is idempotent and manual selection stays prior`() {
        val doc = """
            目标平台：Windows 桌面客户端
            技术要求
            使用 C# + WPF 开发离线桌面工具，数据保存在本地 JSON 文件
            功能需求
            台账录入
            到期提醒
        """.trimIndent()
        val first = mergeRequirementDocument(IdeaDraft(), doc).draft
        assertEquals("DESKTOP", first.platform)

        val second = mergeRequirementDocument(first, doc)
        assertSame(first, second.draft)
        assertTrue(second.notices.isEmpty())

        val selected = first.copy(
            imported = first.imported.copy(
                tech = withDesktopSelection(first.imported.tech, "Windows", "C# + Avalonia"),
            ),
        )
        val reimported = mergeRequirementDocument(selected, doc)
        assertEquals(selected.imported.tech, reimported.draft.imported.tech)
        assertTrue(reimported.notices.any { it.contains("技术要求") })
        val spec = desktopSpec(reimported.draft.imported.tech)
        assertEquals("Windows", spec.os)
        assertEquals("C# + Avalonia", spec.stack)
    }

    @Test
    fun `manual notes and platform stay prior to imported desktop document`() {
        val current = IdeaDraft(
            platform = "DESKTOP",
            imported = PlanNotes().copy(tech = "手写技术要求：使用 Qt 开发，数据存本地文件"),
        )
        val result = mergeRequirementDocument(current, "目标平台：Windows 桌面客户端\n技术要求\n使用 WPF 与 C#\n功能需求\n图表展示")

        assertEquals("手写技术要求：使用 Qt 开发，数据存本地文件", result.draft.imported.tech)
        assertTrue(result.notices.any { it.contains("技术要求") })

        val manualWeb = mergeRequirementDocument(
            IdeaDraft(platform = "WEB", idea = "用户登录"),
            "目标平台：Windows 桌面客户端\n功能需求\n订单管理",
        )
        assertEquals("WEB", manualWeb.draft.platform)
        assertEquals("ANDROID", IdeaDraft().platform)
    }

    @Test
    fun `android web and java imports stay compatible and out of desktop tech rewrite`() {
        val android = mergeRequirementDocument(
            IdeaDraft(platform = ""),
            "开发平台：Android 原生\n技术要求\nKotlin 2.1 + Jetpack Compose + Room 本地存储\n功能需求\n登录\n首页",
        ).draft
        assertEquals("ANDROID", android.platform)
        assertEquals("Kotlin 2.1 + Jetpack Compose + Room 本地存储", android.imported.tech)
        assertFalse(android.imported.tech.contains("目标系统："))

        val web = mergeRequirementDocument(
            IdeaDraft(platform = ""),
            "开发平台：Web 浏览器\n技术要求\nTypeScript + Vue 3\n功能需求\n首页\n详情",
        ).draft
        assertEquals("WEB", web.platform)
        assertEquals("TypeScript + Vue 3", web.imported.tech)

        val java = mergeRequirementDocument(
            IdeaDraft(platform = ""),
            "开发平台：Java 后端\n技术要求\nSpring Boot + MySQL\n功能需求\n订单查询\n权限管理",
        ).draft
        assertEquals("JAVA", java.platform)
        assertEquals("Spring Boot + MySQL", java.imported.tech)

        val windowsClient = mergeRequirementDocument(
            IdeaDraft(platform = ""),
            "运行平台：Windows 客户端\n功能需求\n待办清单\n完成勾选",
        ).draft
        assertEquals("DESKTOP", windowsClient.platform)

        val webBrowser = mergeRequirementDocument(
            IdeaDraft(platform = ""),
            "运行平台：Web 浏览器\n功能需求\n待办清单\n完成勾选",
        ).draft
        assertEquals("WEB", webBrowser.platform)
    }

    @Test
    fun `long desktop tech import reports clipping notice instead of silent loss`() {
        val longTech = "要求".repeat(250)
        val result = mergeRequirementDocument(
            IdeaDraft(),
            "目标平台：Windows 桌面客户端\n技术要求\n$longTech\n功能需求\n任务看板",
        )

        assertEquals("DESKTOP", result.draft.platform)
        assertEquals(400, result.draft.imported.tech.length)
        assertTrue(result.notices.any { it.contains("400") })
    }
}
