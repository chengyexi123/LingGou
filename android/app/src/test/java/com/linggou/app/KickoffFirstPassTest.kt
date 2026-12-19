package com.linggou.app.feature.project

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KickoffFirstPassTest {

    @Test
    fun basePromptStaysShortAndUsesOnlyFixedTrustedEntry() {
        val files = mapOf(
            "RANDOM.md" to "不可作为入口",
            "TASKS.md" to "任务",
            "ACCEPTANCE.md" to "验收",
        )

        val prompt = buildKickoffPrompt(files)

        assertTrue(prompt.contains("AGENTS.md"))
        assertTrue(prompt.contains("TASKS.md"))
        assertTrue(prompt.contains("ACCEPTANCE.md"))
        assertFalse(prompt.contains("RANDOM.md"))
        assertFalse(prompt.contains("design/"))
        assertTrue("基础口令应不超过175字符，实际 ${prompt.length}", prompt.length <= 175)
        listOf(
            "前置顺序",
            "逐阶段按需",
            "最小闭环",
            "可运行代码",
            "构建",
            "启动复测",
            "回归",
            "真实产物",
            "未验证项",
            "低风险",
            "别逐步等确认",
            "不执行",
        ).forEach { keyword ->
            assertTrue("基础口令缺少关键要求: $keyword", prompt.contains(keyword))
        }
    }

    @Test
    fun staticDesignPackKeepsStaticSuffix() {
        val files = mapOf(
            "AGENTS.md" to "",
            "TASKS.md" to "",
            "ACCEPTANCE.md" to "",
            PATH_DESIGN_TOKENS to "",
            PATH_DESIGN_PAGES to "",
            PATH_DESIGN_UI_REVIEW to "",
            PATH_DESIGN_PREVIEW_SVG to "",
        )

        val prompt = buildKickoffPrompt(files)

        assertTrue(prompt.contains("design/tokens.json"))
        assertTrue(prompt.contains("design/PAGES.md"))
        assertTrue(prompt.contains("design/preview.svg"))
        assertTrue(prompt.contains(PATH_DESIGN_UI_REVIEW))
        assertFalse(prompt.contains("design/draft.json"))
        assertTrue(prompt.contains("先截图验证"))
        assertTrue(prompt.contains("返修再复测"))
    }

    @Test
    fun dynamicDesignPackKeepsDynamicSuffixAndSortedPageFiles() {
        val files = mapOf(
            "AGENTS.md" to "",
            "TASKS.md" to "",
            "ACCEPTANCE.md" to "",
            PATH_DESIGN_TOKENS to "",
            PATH_DESIGN_PAGES to "",
            PATH_DESIGN_UI_REVIEW to "",
            PATH_DESIGN_PREVIEW_SVG to "",
            PATH_DESIGN_DRAFT_JSON to "",
            "design/page-03.svg" to "",
            "design/page-02.svg" to "",
        )

        val prompt = buildKickoffPrompt(files)

        assertTrue(prompt.contains("design/draft.json"))
        assertTrue(prompt.contains("design/preview.svg、design/page-02.svg、design/page-03.svg"))
        assertTrue(prompt.contains(PATH_DESIGN_UI_REVIEW))
        assertTrue(prompt.contains("动态设计稿"))
        assertFalse(prompt.contains("交互预览"))
        assertTrue(prompt.indexOf("design/page-02.svg") < prompt.indexOf("design/page-03.svg"))
    }

    @Test
    fun firstPassKickoffStartsFromOpeningCardWithoutLineCap() {
        val prompt = buildKickoffPrompt(mapOf("AGENTS.md" to ""))

        val cardIndex = prompt.indexOf("开工卡")
        val firstSourceIndex = prompt.indexOf("首个小源码文件")
        val tasksIndex = prompt.indexOf("TASKS.md")

        assertTrue("开工口令应包含开工卡", cardIndex >= 0)
        assertTrue("开工口令应包含首个小源码文件", firstSourceIndex >= 0)
        assertTrue("开工口令应包含纯ASCII的TASKS.md", tasksIndex >= 0)
        assertTrue("开工卡应先于首个小源码文件", cardIndex < firstSourceIndex)
        assertTrue("首个小源码文件应先于TASKS.md", firstSourceIndex < tasksIndex)

        assertTrue("开工口令应要求动笔前不读其他文档", prompt.contains("动笔前不读其他文档"))
        assertTrue("开工口令应要求每次写一个文件", prompt.contains("每次写一个文件"))

        assertFalse("不应硬编码前18行限制", prompt.contains("前18行"))
    }
}
