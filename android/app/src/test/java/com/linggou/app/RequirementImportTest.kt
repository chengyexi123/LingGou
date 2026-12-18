package com.linggou.app

import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.feature.project.IdeaDraft
import com.linggou.app.feature.project.PlanNotes
import com.linggou.app.feature.project.hasImportedText
import com.linggou.app.feature.project.mergeRequirementDocument
import com.linggou.app.feature.project.nextInterviewGap
import com.linggou.app.feature.project.parseCreationDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RequirementImportTest {

    private val sampleTaskBook = """
        # 智能书架设计与实现任务书
        姓名：张三  学号：2021001
        项目名称：灵构书架
        开发平台：Web

        一、项目背景
        学生宿舍图书多且杂乱，借阅登记靠手写，容易丢失。
        二、目标用户
        在校大学生与宿舍图书管理员。
        三、功能需求
        F01 图书录入
        F02 借阅登记
        F03 到期提醒
        四、核心流程
        录入图书→登记借阅→到期提醒→归还入库
        五、验收标准
        借阅登记成功率 100%，提醒无遗漏
        六、技术要求
        使用 Kotlin 与 Compose 开发，本地 Room 存储
        七、进度安排
        第1-2周需求分析，第3-4周开发
        八、风险分析
        需求变更与进度延期风险
    """.trimIndent()

    @Test
    fun `structured task book flows fields into plan notes`() {
        val result = mergeRequirementDocument(IdeaDraft(platform = ""), sampleTaskBook)
        val draft = result.draft

        assertEquals("灵构书架", draft.customName)
        assertEquals("WEB", draft.platform)
        assertEquals(listOf("图书录入", "借阅登记", "到期提醒"), draft.idea.lines())
        assertTrue(draft.imported.background.contains("学生宿舍图书多且杂乱"))
        assertEquals("在校大学生与宿舍图书管理员。", draft.imported.audience)
        assertEquals("录入图书→登记借阅→到期提醒→归还入库", draft.imported.flow)
        assertEquals("借阅登记成功率 100%，提醒无遗漏", draft.imported.acceptance)
        assertEquals("使用 Kotlin 与 Compose 开发，本地 Room 存储", draft.imported.tech)
        assertEquals("第1-2周需求分析，第3-4周开发", draft.imported.schedule)
        assertEquals("需求变更与进度延期风险", draft.imported.risk)
        assertTrue(result.notices.isEmpty())
        assertTrue(draft.hasContent)

        val parsed = parseCreationDraft(draft)
        assertEquals("灵构书架", parsed.projectName)
        assertEquals(draft.imported.background, parsed.notes.background)
        assertEquals(draft.imported.audience, parsed.notes.audience)
        assertEquals(draft.imported.flow, parsed.notes.flow)
        assertEquals(draft.imported.acceptance, parsed.notes.acceptance)
        assertEquals(draft.imported.tech, parsed.notes.tech)
        assertEquals(draft.imported.schedule, parsed.notes.schedule)
        assertEquals(draft.imported.risk, parsed.notes.risk)
    }

    @Test
    fun `reimporting same document is idempotent and returns same draft`() {
        val first = mergeRequirementDocument(IdeaDraft(platform = ""), sampleTaskBook).draft
        val second = mergeRequirementDocument(first, sampleTaskBook)

        assertSame(first, second.draft)
        assertTrue(second.notices.isEmpty())
        assertEquals(3, second.draft.idea.lines().size)
        assertEquals(first.imported, second.draft.imported)
    }

    @Test
    fun `blank document keeps current draft untouched`() {
        val current = IdeaDraft(idea = "用户点击添加图书")
        val result = mergeRequirementDocument(current, "   \n  ")

        assertSame(current, result.draft)
        assertTrue(result.notices.isEmpty())
    }

    @Test
    fun `manual input name platform and notes are preserved on import`() {
        val current = IdeaDraft(
            idea = "用户登录\n图书借阅统计",
            customName = "我的书架",
            platform = "ANDROID",
            imported = PlanNotes().copy(tech = "已手动填写的技术方案"),
        )
        val doc = """
            项目名称：别的名字
            平台：Java
            功能需求
            1. 用户登录
            2. 图书借阅统计
            3. 逾期罚款计算
            技术要求
            Spring Boot 后端
        """.trimIndent()

        val result = mergeRequirementDocument(current, doc)
        val draft = result.draft

        assertEquals("我的书架", draft.customName)
        assertEquals("ANDROID", draft.platform)
        assertEquals("已手动填写的技术方案", draft.imported.tech)
        assertTrue(draft.idea.startsWith("用户登录\n图书借阅统计"))
        assertEquals(1, Regex("用户登录").findAll(draft.idea).count())
        assertTrue(draft.idea.lines().contains("逾期罚款计算"))
    }

    @Test
    fun `dedup ignores case spaces punctuation and prefixes without merging distinct features`() {
        val current = IdeaDraft(idea = "支持 用户登录！")
        val doc = """
            功能需求
            F01 用户可以登录
            F02 用户登录
            F03 图书搜索
            F04 图书 搜索。
            F05 书架管理
        """.trimIndent()

        val result = mergeRequirementDocument(current, doc)
        val lines = result.draft.idea.lines()

        assertEquals("支持 用户登录！", lines.first())
        assertEquals(listOf("图书搜索", "书架管理"), lines.drop(1))
        assertEquals(lines.size, lines.map { it.replace(" ", "").lowercase() }.distinct().size)
    }

    @Test
    fun `exported product tree parses F ids and skips cover toc references and non functional`() {
        val doc = """
            《校园二手交易平台》课程设计任务书
            姓名：李四
            学号：20231234
            目录
            1. 功能需求 ........ 3
            2. 技术要求 ........ 4
            ## 首版功能及产品结构树
            - F01 商品发布
              - F02 商品搜索
            - F03 订单管理
            ## 非功能需求
            - 响应时间小于 2 秒
            - 支持 1000 用户并发
            ## 技术要求
            - Android 原生开发
            参考文献
            [1] 张三. 二手交易系统设计[J]. 2020.
            第 5 页
        """.trimIndent()

        val result = mergeRequirementDocument(IdeaDraft(), doc)
        val draft = result.draft

        assertEquals(listOf("商品发布", "商品搜索", "订单管理"), draft.idea.lines())
        assertTrue(draft.imported.tech.contains("Android"))
        assertFalse(draft.idea.contains("响应时间"))
        assertFalse(draft.idea.contains("并发"))
        assertFalse(draft.idea.contains("张三"))
        assertFalse(draft.idea.contains("第 5 页"))
        assertFalse(draft.imported.background.contains("姓名"))
    }

    @Test
    fun `tab separated table rows parse project fields and feature rows`() {
        val doc = "项目名称\t灵构书架\t\n开发平台\tJava\n功能需求\t功能名称\nF01\t图书录入\t支持扫码录入\nF02\t借阅管理\t借还登记\n"

        val result = mergeRequirementDocument(IdeaDraft(platform = ""), doc)
        val draft = result.draft

        assertEquals("灵构书架", draft.customName)
        assertEquals("JAVA", draft.platform)
        assertEquals(listOf("图书录入", "借阅管理"), draft.idea.lines())
    }

    @Test
    fun `markdown pipe table rows parse target audience`() {
        val doc = """
            | 项目名称 | 灵构书架 |
            | 目标用户 | 高校学生 |
            | 功能需求 | 说明 |
            | F01 | 图书录入 | 扫码录入 |
            | F02 | 借阅统计 | 统计借阅次数 |
        """.trimIndent()

        val result = mergeRequirementDocument(IdeaDraft(platform = ""), doc)
        val draft = result.draft

        assertEquals("灵构书架", draft.customName)
        assertEquals("高校学生", draft.imported.audience)
        assertEquals(listOf("图书录入", "借阅统计"), draft.idea.lines())
    }

    @Test
    fun `unstructured short text is accepted as requirement input`() {
        val shortText = "我想做一个宿舍共享书架工具，支持图书录入、借阅登记和到期提醒。"
        val result = mergeRequirementDocument(IdeaDraft(), shortText)

        assertEquals(shortText, result.draft.idea)
        assertTrue(result.notices.isEmpty())
    }

    @Test
    fun `unstructured long text is clipped to 400 with notice`() {
        val longText = "图书管理".repeat(120)
        val result = mergeRequirementDocument(IdeaDraft(), longText)

        assertEquals(400, result.draft.idea.length)
        assertTrue(result.notices.any { it.contains("400") })
    }

    @Test
    fun `long imported field is clipped to 400 with notice and counts as content`() {
        val longTech = "技术".repeat(300)
        val doc = "技术要求\n$longTech\n风险分析\n进度延期风险"
        val result = mergeRequirementDocument(IdeaDraft(), doc)
        val draft = result.draft

        assertEquals(400, draft.imported.tech.length)
        assertEquals("进度延期风险", draft.imported.risk)
        assertTrue(result.notices.any { it.contains("技术要求") })
        assertTrue(draft.hasContent)
        assertTrue(draft.imported.hasImportedText())
    }

    @Test
    fun `features are capped at twelve items and each item at fifty chars with notices`() {
        val longFeature = "超长功能".repeat(15)
        val doc = buildString {
            appendLine("功能需求")
            appendLine("F01 $longFeature")
            for (i in 1..14) {
                appendLine("F${(i + 1).toString().padStart(2, '0')} 功能项目$i")
            }
        }

        val result = mergeRequirementDocument(IdeaDraft(), doc)
        val lines = result.draft.idea.lines()

        assertEquals(12, lines.size)
        assertTrue(lines.all { it.length <= 50 })
        assertTrue(result.notices.isNotEmpty())
    }

    @Test
    fun `parse creation draft keeps manual features and resolves background fallback`() {
        val manualText = "用户点击添加图书并保存"
        val draft = IdeaDraft(
            idea = manualText,
            imported = PlanNotes().copy(
                background = manualText,
                audience = "学生",
                features = "不应被使用",
            ),
        )
        val parsed = parseCreationDraft(draft)

        assertEquals(manualText, parsed.notes.background)
        assertEquals("学生", parsed.notes.audience)
        assertTrue(parsed.notes.features.contains("添加图书"))
        assertFalse(parsed.notes.features.contains("不应被使用"))

        val withoutImported = IdeaDraft(
            idea = "用户点击添加图书并保存，支持借阅登记",
            imported = PlanNotes().copy(audience = "学生"),
        )
        val fallback = parseCreationDraft(withoutImported)
        assertEquals(withoutImported.idea, fallback.notes.background)

        val separateBackground = IdeaDraft(
            idea = manualText,
            imported = PlanNotes().copy(background = "独立的项目背景"),
        )
        assertEquals("独立的项目背景", parseCreationDraft(separateBackground).notes.background)
    }

    @Test
    fun `default android draft reads platform from document when draft is empty`() {
        assertEquals("ANDROID", IdeaDraft().platform)

        val web = mergeRequirementDocument(IdeaDraft(), "开发平台：Web\n功能需求\n图书录入")
        assertEquals("WEB", web.draft.platform)

        val java = mergeRequirementDocument(IdeaDraft(), "开发平台：Java\n功能需求\n图书录入")
        assertEquals("JAVA", java.draft.platform)
    }

    @Test
    fun `existing name features and non default platform are preserved on platform import`() {
        val named = mergeRequirementDocument(
            IdeaDraft(customName = "已有名称"),
            "项目名称：新名称\n开发平台：Web\n功能需求\n图书录入",
        )
        assertEquals("ANDROID", named.draft.platform)
        assertEquals("已有名称", named.draft.customName)

        val withFeatures = mergeRequirementDocument(
            IdeaDraft(idea = "用户登录"),
            "开发平台：Java\n功能需求\n图书搜索",
        )
        assertEquals("ANDROID", withFeatures.draft.platform)

        val nonDefault = mergeRequirementDocument(
            IdeaDraft(platform = "IOS"),
            "开发平台：Web\n功能需求\n图书录入",
        )
        assertEquals("IOS", nonDefault.draft.platform)
    }

    @Test
    fun `javascript website is not treated as java desktop platform`() {
        val result = mergeRequirementDocument(IdeaDraft(), "开发平台：JavaScript 网站\n功能需求\n图书录入")
        assertFalse(result.draft.platform == "JAVA")
        assertEquals("WEB", result.draft.platform)
    }

    @Test
    fun `reimporting ordinary single line text does not write it into background`() {
        val text = "我想做一个宿舍共享书架工具，支持图书录入、借阅登记和到期提醒。"
        val first = mergeRequirementDocument(IdeaDraft(), text).draft
        assertEquals(text, first.idea)
        assertTrue(first.imported.background.isBlank())

        val second = mergeRequirementDocument(first, text)
        assertEquals(text, second.draft.idea)
        assertTrue(second.draft.imported.background.isBlank())
        assertTrue(second.notices.isEmpty())
    }

    @Test
    fun `untitled multiline list dedupes normalized lines and merges into existing idea`() {
        val current = IdeaDraft(idea = "1、用户登录。\n2. 图书搜索！")
        val doc = """
            1) 用户可以登录。
            2）图书 搜索
            3. 订单管理
            4、订单管理！
            5. 逾期提醒
        """.trimIndent()

        val result = mergeRequirementDocument(current, doc)
        val lines = result.draft.idea.lines()

        assertEquals(listOf("1、用户登录。", "2. 图书搜索！"), lines.take(2))
        assertEquals(listOf("订单管理", "逾期提醒"), lines.drop(2))
        assertTrue(result.draft.imported.background.isBlank())
    }

    @Test
    fun `non functional lines dedupe within field and preserve existing values with short notice`() {
        val current = IdeaDraft(
            imported = PlanNotes().copy(tech = "已有技术方案"),
        )
        val doc = """
            技术要求
            Spring Boot 后端
            Spring Boot 后端。
            风险分析
            进度延期风险
            进度延期风险！
        """.trimIndent()

        val result = mergeRequirementDocument(current, doc)

        assertEquals("已有技术方案", result.draft.imported.tech)
        assertEquals("进度延期风险", result.draft.imported.risk)
        assertTrue(result.notices.any { it.contains("技术要求") })
    }

    @Test
    fun `identical preserved field does not repeat notice`() {
        val current = IdeaDraft(
            idea = "用户登录",
            imported = PlanNotes().copy(tech = "Spring Boot 后端"),
        )
        val result = mergeRequirementDocument(current, "技术要求\nSpring Boot 后端\n功能需求\n图书搜索")

        assertEquals("Spring Boot 后端", result.draft.imported.tech)
        assertTrue(result.draft.idea.contains("图书搜索"))
        assertTrue(result.notices.none { it.contains("技术要求") })
    }

    @Test
    fun `unchanged document still reports useful clipping and append notices`() {
        val longFeature = "超长功能".repeat(15)
        val doc = "功能需求\nF01 $longFeature"
        val first = mergeRequirementDocument(IdeaDraft(), doc).draft
        val second = mergeRequirementDocument(first, doc)
        assertSame(first, second.draft)
        assertTrue(second.notices.isNotEmpty())

        val fullText = "需".repeat(400)
        val fullResult = mergeRequirementDocument(
            IdeaDraft(idea = fullText),
            "功能需求\nF01 图书录入",
        )
        assertSame(fullText, fullResult.draft.idea)
        assertTrue(fullResult.notices.any { it.contains("未追加") })
    }

    @Test
    fun `sample task book features are carried into planning`() {
        val draft = mergeRequirementDocument(IdeaDraft(platform = ""), sampleTaskBook).draft
        assertEquals("图书录入\n借阅登记\n到期提醒", draft.imported.features)

        val parsed = parseCreationDraft(draft)
        assertEquals(listOf("图书录入", "借阅登记", "到期提醒"), parsed.extractedFeatures)
        assertEquals("图书录入\n借阅登记\n到期提醒", parsed.notes.features)
    }

    @Test
    fun `three feature lines dedupe to two and reach planning`() {
        val doc = """
            功能需求
            发布失物信息
            按关键词搜索失物
            支持发布失物信息。
        """.trimIndent()
        val draft = mergeRequirementDocument(IdeaDraft(), doc).draft

        assertEquals(listOf("发布失物信息", "按关键词搜索失物"), draft.idea.lines())
        assertEquals("发布失物信息\n按关键词搜索失物", draft.imported.features)

        val parsed = parseCreationDraft(draft)
        assertEquals(listOf("发布失物信息", "按关键词搜索失物"), parsed.extractedFeatures)
        assertEquals("发布失物信息\n按关键词搜索失物", parsed.notes.features)
    }

    @Test
    fun `deleted imported feature is not restored and reimport does not revive it`() {
        val first = mergeRequirementDocument(IdeaDraft(), sampleTaskBook).draft
        val edited = first.copy(idea = "图书录入\n到期提醒")
        val parsed = parseCreationDraft(edited)
        assertEquals(listOf("图书录入", "到期提醒"), parsed.extractedFeatures)
        assertEquals("图书录入\n到期提醒", parsed.notes.features)

        val reimported = mergeRequirementDocument(edited, sampleTaskBook).draft
        assertEquals("图书录入\n到期提醒", reimported.idea)
        assertEquals(first.imported.features, reimported.imported.features)
        assertEquals(listOf("图书录入", "到期提醒"), parseCreationDraft(reimported).extractedFeatures)

        val again = mergeRequirementDocument(first, sampleTaskBook)
        assertSame(first, again.draft)
        assertEquals("图书录入\n借阅登记\n到期提醒", again.draft.imported.features)
    }

    @Test
    fun `one line handwritten requirement keeps manual flow without reviving markers`() {
        val imported = mergeRequirementDocument(IdeaDraft(), sampleTaskBook).draft
        val handwritten = imported.copy(idea = "用户点击添加图书并保存")

        val parsed = parseCreationDraft(handwritten)
        assertEquals(listOf("用户点击添加图书并保存"), parsed.extractedFeatures)
        assertEquals("用户点击添加图书并保存", parsed.notes.features)
        assertFalse(parsed.notes.features.contains("图书录入"))
        assertFalse(parsed.notes.features.contains("借阅登记"))
    }

    @Test
    fun `project name and technical description are not counted as features`() {
        val doc = """
            项目名称：灵构书架
            开发平台：Web
            功能需求
            图书录入
            技术要求
            使用 Kotlin 与 Compose 开发，本地 Room 存储
        """.trimIndent()
        val draft = mergeRequirementDocument(IdeaDraft(platform = ""), doc).draft

        assertEquals("灵构书架", draft.customName)
        assertEquals("WEB", draft.platform)
        assertTrue(draft.imported.tech.contains("Kotlin"))
        assertEquals("图书录入", draft.imported.features)

        val parsed = parseCreationDraft(draft)
        assertEquals(listOf("图书录入"), parsed.extractedFeatures)
        assertEquals("图书录入", parsed.notes.features)
        assertFalse(parsed.notes.features.contains("灵构书架"))
        assertFalse(parsed.notes.features.contains("Kotlin"))
    }

    @Test
    fun `cancel order and order are distinct features`() {
        val withCancel = mergeRequirementDocument(
            IdeaDraft(idea = "取消订单"),
            "功能需求\n订单",
        )
        assertEquals(listOf("取消订单", "订单"), withCancel.draft.idea.lines())
        assertTrue(withCancel.notices.isEmpty())

        val withOrder = mergeRequirementDocument(
            IdeaDraft(idea = "订单"),
            "功能需求\n取消订单",
        )
        assertEquals(listOf("订单", "取消订单"), withOrder.draft.idea.lines())
        assertTrue(withOrder.notices.isEmpty())
    }

    @Test
    fun `lost and found task book flows into planning without extra gap`() {
        val doc = """
            项目名称：校园失物招领
            目标平台：Web
            功能需求
            发布失物信息
            按关键词搜索失物
            支持发布失物信息
            核心流程
            填写物品名称和地点后发布，输入关键词查找。没有匹配时显示暂无匹配。
            技术要求
            使用浏览器本地存储保存发布记录，演示时无需联网。
            验收标准
            名称为空时不能发布，重启后能查到记录
        """.trimIndent()
        val draft = mergeRequirementDocument(IdeaDraft(platform = ""), doc).draft

        val parsed = parseCreationDraft(draft)
        assertEquals(2, parsed.extractedFeatures.size)
        assertEquals(
            null,
            nextInterviewGap(
                ProjectDetailDto(id = 1, name = "校园失物招领", description = parsed.notes.background),
                null,
                parsed.notes,
            ),
        )
    }
}
