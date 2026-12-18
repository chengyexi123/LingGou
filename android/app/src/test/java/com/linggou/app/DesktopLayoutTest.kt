package com.linggou.app

import com.linggou.app.backend.neutralizeDesktopLayout
import com.linggou.app.core.network.LayoutTemplateDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopLayoutTest {

    private val leakedTokens = listOf(
        "javafx",
        "flatlaf",
        "spring",
        "java",
        "jdk",
        "kotlin",
        "react",
        "electron",
        "mysql",
    )

    private fun desktopThreePane(): LayoutTemplateDto = LayoutTemplateDto(
        id = 11,
        name = "JavaFX 三栏工作台",
        platform = "JAVA",
        structureCode = "DESKTOP_3PANE",
        summary = "基于 JavaFX 21 与 FlatLaf 的三栏布局",
        bestFor = "Spring Boot 管理后台",
        difficulty = 3,
        recommendedComponents = listOf("JavaFX TableView", "FlatLaf Panel"),
    )

    private fun splitApiStudio(): LayoutTemplateDto = LayoutTemplateDto(
        id = 12,
        name = "Spring Boot 接口调试台",
        platform = "JAVA",
        structureCode = "SPLIT_API_STUDIO",
        summary = "JavaFX 分栏搭配 Spring Boot 接口调试",
        bestFor = "JavaFX 桌面接口工具",
        difficulty = 4,
        recommendedComponents = listOf("JavaFX SplitPane", "FlatLaf TabbedPane"),
    )

    private fun assertNeutralText(result: LayoutTemplateDto) {
        val combined = buildString {
            append(result.name).append(' ')
            append(result.summary).append(' ')
            append(result.bestFor).append(' ')
            append(result.recommendedComponents.joinToString(" "))
        }.lowercase()
        for (token in leakedTokens) {
            assertFalse("不应包含特定技术栈: $token", combined.contains(token))
        }
        assertTrue(result.summary.isNotBlank())
        assertTrue(result.bestFor.isNotBlank())
        assertTrue(result.recommendedComponents.isNotEmpty())
    }

    @Test
    fun desktopThreePaneIsNeutralizedInDesktopContext() {
        val source = desktopThreePane()

        val result = neutralizeDesktopLayout(source, "DESKTOP")

        assertEquals(source.id, result.id)
        assertEquals(source.structureCode, result.structureCode)
        assertEquals(source.difficulty, result.difficulty)
        assertEquals("DESKTOP", result.platform)
        assertEquals("三栏工作台", result.name)
        assertTrue(result.summary != source.summary)
        assertTrue(result.bestFor != source.bestFor)
        assertTrue(result.recommendedComponents != source.recommendedComponents)
        assertNeutralText(result)
    }

    @Test
    fun splitApiStudioIsNeutralizedInDesktopContext() {
        val source = splitApiStudio()

        val result = neutralizeDesktopLayout(source, "DESKTOP")

        assertEquals(source.id, result.id)
        assertEquals(source.structureCode, result.structureCode)
        assertEquals(source.difficulty, result.difficulty)
        assertEquals("DESKTOP", result.platform)
        assertEquals("分屏调试工作台", result.name)
        assertTrue(result.summary != source.summary)
        assertTrue(result.bestFor != source.bestFor)
        assertTrue(result.recommendedComponents != source.recommendedComponents)
        assertNeutralText(result)
    }

    @Test
    fun commandDockStudioNeutralizesOnlyPlatformAndComponentsInDesktopContext() {
        val source = LayoutTemplateDto(
            id = 13,
            name = "JavaFX 命令工作台",
            platform = "JAVA",
            structureCode = "COMMAND_DOCK_STUDIO",
            summary = "基于 JavaFX 21 与 FlatLaf 的命令面板布局",
            bestFor = "Spring Boot 桌面工具",
            difficulty = 4,
            recommendedComponents = listOf("JavaFX TabPane", "FlatLaf ToolBar"),
        )

        val result = neutralizeDesktopLayout(source, "DESKTOP")

        assertEquals(source.id, result.id)
        assertEquals(source.name, result.name)
        assertEquals(source.summary, result.summary)
        assertEquals(source.difficulty, result.difficulty)
        assertEquals(source.bestFor, result.bestFor)
        assertEquals("DESKTOP", result.platform)
        assertTrue(result.recommendedComponents != source.recommendedComponents)
        assertTrue(result.recommendedComponents.contains("命令搜索框"))
        assertTrue(result.recommendedComponents.contains("可调分屏"))
        assertTrue(result.recommendedComponents.contains("悬浮工具栏"))
        val componentsText = result.recommendedComponents.joinToString(" ").lowercase()
        for (token in leakedTokens) {
            assertFalse("组件不应包含特定技术栈: $token", componentsText.contains(token))
        }
        assertSame(source, neutralizeDesktopLayout(source, "JAVA"))
    }

    @Test
    fun desktopNeutralizationIsIdempotent() {
        val threePaneOnce = neutralizeDesktopLayout(desktopThreePane(), "DESKTOP")
        assertEquals(threePaneOnce, neutralizeDesktopLayout(threePaneOnce, "DESKTOP"))
        assertEquals(threePaneOnce, neutralizeDesktopLayout(threePaneOnce))

        val studioOnce = neutralizeDesktopLayout(splitApiStudio(), "desktop")
        assertEquals(studioOnce, neutralizeDesktopLayout(studioOnce, "DESKTOP"))
        assertEquals(studioOnce, neutralizeDesktopLayout(studioOnce))
    }

    @Test
    fun javaContextKeepsOriginalLayoutsUnchanged() {
        val threePane = desktopThreePane()
        val studio = splitApiStudio()

        assertSame(threePane, neutralizeDesktopLayout(threePane, "JAVA"))
        assertSame(threePane, neutralizeDesktopLayout(threePane))
        assertSame(studio, neutralizeDesktopLayout(studio, "JAVA"))
        assertSame(studio, neutralizeDesktopLayout(studio))
    }

    @Test
    fun webContextAndWebLayoutsStayUnchanged() {
        val webThreePane = desktopThreePane().copy(platform = "WEB")
        val webStudio = splitApiStudio().copy(platform = "WEB")

        assertSame(webThreePane, neutralizeDesktopLayout(webThreePane, "WEB"))
        assertSame(webThreePane, neutralizeDesktopLayout(webThreePane))
        assertSame(webStudio, neutralizeDesktopLayout(webStudio, "WEB"))
        assertSame(webStudio, neutralizeDesktopLayout(webStudio))

        val webDashboard = LayoutTemplateDto(
            id = 21,
            name = "Web 仪表盘",
            platform = "WEB",
            structureCode = "WEB_DASHBOARD",
            summary = "Web 布局",
            bestFor = "浏览器场景",
            difficulty = 2,
            recommendedComponents = listOf("侧边栏", "卡片网格"),
        )
        assertSame(webDashboard, neutralizeDesktopLayout(webDashboard, "DESKTOP"))
        assertSame(webDashboard, neutralizeDesktopLayout(webDashboard, "WEB"))
    }

    @Test
    fun desktopCustomLayoutsStayUnchanged() {
        val customDesktop = LayoutTemplateDto(
            id = 31,
            name = "我的自定义桌面布局",
            platform = "DESKTOP",
            structureCode = "CUSTOM_DESKTOP_GRID",
            summary = "用户自定义布局",
            bestFor = "个人工作流",
            difficulty = 2,
            recommendedComponents = listOf("自定义画布"),
        )

        assertSame(customDesktop, neutralizeDesktopLayout(customDesktop, "DESKTOP"))
        assertSame(customDesktop, neutralizeDesktopLayout(customDesktop))
    }
}
