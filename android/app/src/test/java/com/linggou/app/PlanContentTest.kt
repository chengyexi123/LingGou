package com.linggou.app.feature.project

import com.linggou.app.core.network.AiThemeProposalDto
import com.linggou.app.core.network.LayoutTemplateDto
import com.linggou.app.core.network.MoodboardItemDto
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.ProjectMemberDto
import com.linggou.app.core.network.ProjectTaskDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanContentTest {

    private val expectedTitles = listOf(
        "项目背景和灵感",
        "用户与痛点",
        "方案对比与选型",
        "定位与创新",
        "首版功能及产品结构树",
        "核心流程",
        "界面设计",
        "技术架构",
        "排期与分工",
        "风险和验收",
    )

    @Test
    fun emptyProjectBuildsTenUnnumberedSectionsWithPlainTextAndSuggestions() {
        val project = ProjectDetailDto(
            id = 1,
            name = "",
            description = "",
            platform = "ANDROID",
            durationTag = "COURSE_2W",
            collabMode = "SOLO_AGENTS",
        )

        val sections = buildPlan(project = project, origin = null, notes = PlanNotes())

        assertEquals(expectedTitles, sections.map { it.title })
        sections.forEach { section ->
            assertTrue("section ${section.title} should not be blank", section.body.isNotBlank())
            assertFalse("section title should not carry numbering", Regex("""^\d+[.、]""").containsMatchIn(section.title))
            assertFalse("body should stay plain text for PDF wrapping", section.body.contains("**"))
            assertFalse("body should not contain markdown fences", section.body.contains("```"))
            assertFalse("body should not contain markdown headings", section.body.contains("## "))
        }

        val sectionMap = sections.associateBy { it.title }
        assertTrue(sectionMap.getValue("项目背景和灵感").body.contains("未命名项目"))
        assertTrue(sectionMap.getValue("项目背景和灵感").body.contains("待补充"))
        assertTrue(sectionMap.getValue("用户与痛点").body.contains("待补充"))
        assertTrue(sectionMap.getValue("首版功能及产品结构树").body.contains("待补充"))
        assertTrue(sectionMap.getValue("排期与分工").body.contains("暂无可见任务"))
    }

    @Test
    fun legacyProjectParsesPlanningBriefFeaturesAcceptanceAndRisk() {
        val project = ProjectDetailDto(
            id = 2,
            name = "化学实验记录册",
            description = listOf(
                "面向大学生的轻量化实验记录工具",
                "灵感来源　实验室、化学记录、离线保存",
                "首版功能　模板建表、步骤计时、PDF导出",
                "注意　验收：离线新建并导出1份实验单；风险：表格排版在窄屏易错位",
            ).joinToString("\n"),
            platform = "ANDROID",
            durationTag = "COURSE_2W",
            collabMode = "SOLO_AGENTS",
        )

        val sections = buildPlan(project = project, origin = null, notes = PlanNotes())
        val map = sections.associateBy { it.title }

        assertTrue(map.getValue("项目背景和灵感").body.contains("面向大学生的轻量化实验记录工具"))
        assertTrue(map.getValue("项目背景和灵感").body.contains("实验室、化学记录、离线保存"))

        val featureBody = map.getValue("首版功能及产品结构树").body
        assertTrue(featureBody.contains("模板建表"))
        assertTrue(featureBody.contains("步骤计时"))
        assertTrue(featureBody.contains("PDF导出"))

        val riskAcceptanceBody = map.getValue("风险和验收").body
        assertTrue(riskAcceptanceBody.contains("表格排版在窄屏易错位"))
        assertTrue(riskAcceptanceBody.contains("离线新建并导出1份实验单"))
        assertTrue(riskAcceptanceBody.contains("风险提示"))
        assertTrue(riskAcceptanceBody.contains("验收要点"))
    }

    @Test
    fun editedNameTasksAndUserNotesOverrideOldProposalAndDefaults() {
        val proposals = listOf(
            AiThemeProposalDto(
                title = "旧题：校园二手书",
                subtitle = "旧版二手书撮合工具",
                platform = "ANDROID",
                durationTag = "COURSE_2W",
                highlights = listOf("扫码上架", "私信聊天"),
                pitfalls = "注意　风险：聊天消息延迟；验收：发出一条私信",
                comparison = "相比泛电商更聚焦校园教材流转",
            ),
        )
        val project = ProjectDetailDto(
            id = 3,
            name = "书芽·教材循环",
            description = "首版功能　扫码上架、私信聊天",
            platform = "ANDROID",
            durationTag = "COURSE_2W",
            collabMode = "SOLO_AGENTS",
            tasks = listOf(
                ProjectTaskDto(
                    id = 11,
                    title = "ISBN 扫码录入教材",
                    priority = "MVP",
                    isDone = true,
                    assigneeType = "AGENT",
                    assigneeLabel = "开发 Agent",
                    sortOrder = 1,
                ),
                ProjectTaskDto(
                    id = 12,
                    title = "按学院筛选闲置教材",
                    priority = "MVP",
                    isDone = false,
                    assigneeType = "AGENT",
                    assigneeLabel = "UI Agent",
                    sortOrder = 2,
                ),
            ),
        )
        val notes = PlanNotes(
            background = "书芽·教材循环聚焦开学季校园二手教材闲置与流转痛点。",
            audience = "本校大二至大四购书学生，每学期开学集中交易教材。",
            reason = "砍掉重聊天，只做教材扫码与自提点预约，两周可交付。",
            innovation = "绑定学院课程目录自动匹配教材版本，减少手动输入。",
            features = "ISBN 扫码录入教材\n按学院筛选闲置教材",
            flow = "扫码识别ISBN -> 自动填充课程标签 -> 发布到学院列表 -> 预约自提点交接。",
            tech = "Kotlin + Compose + Room 本地缓存 + FastAPI 轻量接口。",
            schedule = "第1周完成扫码录入与列表筛选；第2周完成自提预约与真机测试。",
            acceptance = "30秒内完成1本教材扫码发布并可在学院筛选页检索到。",
            risk = "校园网弱网导致ISBN查询超时，需提供手动补录兜底。",
        )

        val sections = buildPlan(
            project = project,
            origin = PlanOrigin(keywords = "教材、循环", source = "ai", proposals = proposals, selected = 0),
            notes = notes,
        )
        val map = sections.associateBy { it.title }

        assertTrue(map.getValue("项目背景和灵感").body.contains("书芽·教材循环"))
        assertTrue(map.getValue("项目背景和灵感").body.contains(notes.background))
        assertTrue(map.getValue("方案对比与选型").body.contains("已编辑命名为「书芽·教材循环」"))

        val featureBody = map.getValue("首版功能及产品结构树").body
        assertTrue(featureBody.contains("书芽·教材循环"))
        assertTrue(featureBody.contains("ISBN 扫码录入教材"))
        assertTrue(featureBody.contains("按学院筛选闲置教材"))
        assertFalse("user features should override stale brief feature", featureBody.contains("私信聊天"))

        assertEquals(notes.audience, map.getValue("用户与痛点").body)
        assertTrue(map.getValue("方案对比与选型").body.contains(notes.reason))
        assertFalse(map.getValue("方案对比与选型").body.contains("选型理由（待补充）"))
        assertTrue(map.getValue("定位与创新").body.contains(notes.innovation))
        assertFalse(map.getValue("定位与创新").body.contains("创新与差异化（待补充）"))
        assertEquals(notes.flow, map.getValue("核心流程").body)
        assertEquals(notes.tech, map.getValue("技术架构").body)
        assertTrue(map.getValue("排期与分工").body.contains(notes.schedule))
        assertFalse(map.getValue("排期与分工").body.contains("建议阶段排期（待补充确认）"))
        assertTrue(map.getValue("风险和验收").body.contains(notes.risk))
        assertTrue(map.getValue("风险和验收").body.contains(notes.acceptance))
        assertFalse(map.getValue("风险和验收").body.contains("风险提示（源自"))
        assertFalse(map.getValue("风险和验收").body.contains("验收要点（源自"))
    }

    @Test
    fun originDisplaysSelectedCandidateOtherCandidatesAndSource() {
        val proposals = listOf(
            AiThemeProposalDto(
                title = "备选A：社团器材借还",
                subtitle = "登记社团相机与麦克风借用",
                platform = "WEB",
                durationTag = "SPRINT_3D",
                comparison = "偏重审批流，交互步骤较多",
                pitfalls = "归还核验流程长",
            ),
            AiThemeProposalDto(
                title = "自习室空位快报",
                subtitle = "众包上报教学楼空座状态",
                platform = "WEB",
                durationTag = "SPRINT_3D",
                highlights = listOf("楼层热力列表", "一键上报状态"),
                comparison = "高频刚需且首版页面轻量",
            ),
            AiThemeProposalDto(
                title = "备选C：课程表拼车",
                subtitle = "同校返乡拼车匹配",
                platform = "WEB",
                durationTag = "SPRINT_3D",
                comparison = "涉及出行安全与实名校验，课设风险高",
            ),
        )
        val project = ProjectDetailDto(
            id = 4,
            name = "自习室空位快报",
            platform = "WEB",
            durationTag = "SPRINT_3D",
        )

        val aiSections = buildPlan(
            project = project,
            origin = PlanOrigin(keywords = "自习、空位", source = "ai", proposals = proposals, selected = 1),
            notes = PlanNotes(),
        ).associateBy { it.title }
        assertTrue(aiSections.getValue("项目背景和灵感").body.contains("AI 生成"))
        val compareBody = aiSections.getValue("方案对比与选型").body
        assertTrue(compareBody.contains("AI 生成"))
        assertTrue(compareBody.contains("已选方案：自习室空位快报"))
        assertTrue(compareBody.contains("备选A：社团器材借还"))
        assertTrue(compareBody.contains("备选C：课程表拼车"))
        assertTrue(compareBody.contains("涉及出行安全与实名校验"))

        val localSections = buildPlan(
            project = project,
            origin = PlanOrigin(keywords = "自习", source = "local_fallback", proposals = proposals, selected = 99),
            notes = PlanNotes(),
        ).associateBy { it.title }
        assertTrue(localSections.getValue("方案对比与选型").body.contains("本地规则生成"))
        assertTrue(localSections.getValue("方案对比与选型").body.contains("备选A：社团器材借还"))
    }

    @Test
    fun enforcesVisibleTasksPrivacyAndRealDesignReferences() {
        val secretInviteCode = "INV-998877"
        val secretOwnerAccount = "owner_login_2026"
        val secretMemberAccount = "13800138000"
        val secretAgentBriefHuman = "INTERNAL_PROMPT_HUMAN_XYZ"
        val secretAgentBriefAgent = "INTERNAL_PROMPT_AGENT_ABC"

        val teamProject = ProjectDetailDto(
            id = 5,
            name = "社团活动签到台",
            platform = "ANDROID",
            durationTag = "COURSE_2W",
            collabMode = "TEAM",
            inviteCode = secretInviteCode,
            paletteName = "炽橙青灰",
            palette = listOf("#F25A1C", "#1F2937", "#F8FAFC"),
            layoutTemplate = LayoutTemplateDto(
                id = 10,
                name = "底部四Tab + 卡片流",
                platform = "ANDROID",
                structureCode = "NAV4_CARD_FEED",
                summary = "底部导航切主模块，首页聚合活动卡片",
                bestFor = "高频移动活动管理场景",
                recommendedComponents = listOf("NavigationBar", "LazyColumn", "ModalBottomSheet"),
            ),
            pageSkill = PageSkillDto(
                id = 20,
                slug = "clean-mobile-card",
                name = "清晰卡片层级规范",
                platform = "ANDROID",
                summary = "强化主操作按钮与留白节奏",
                rules = listOf("单卡最多两类操作", "主次信息字号拉开层级"),
                antiPatterns = listOf("避免彩虹渐变堆砌"),
            ),
            members = listOf(
                ProjectMemberDto(
                    userId = 1,
                    nickname = "林同学",
                    account = secretOwnerAccount,
                    role = "OWNER",
                ),
                ProjectMemberDto(
                    userId = 2,
                    nickname = "陈同学",
                    account = secretMemberAccount,
                    role = "MEMBER",
                ),
            ),
            moodboard = listOf(
                MoodboardItemDto(
                    id = 30,
                    uiExampleId = 300,
                    title = "极简票务签到卡片",
                    techStack = "Jetpack Compose",
                    coverImageUrl = "https://example.com/cover.png",
                    palette = listOf("#F25A1C", "#FFFFFF"),
                    note = "借鉴二维码核销弹窗布局",
                    addedBy = "林同学",
                ),
            ),
            tasks = listOf(
                ProjectTaskDto(
                    id = 101,
                    title = "活动创建与二维码生成",
                    priority = "MVP",
                    isDone = true,
                    assigneeType = "HUMAN",
                    assigneeLabel = "林同学",
                    agentBrief = secretAgentBriefHuman,
                    sortOrder = 1,
                ),
                ProjectTaskDto(
                    id = 102,
                    title = "隐藏的AI自动化任务",
                    priority = "MVP",
                    isDone = false,
                    assigneeType = "AGENT",
                    assigneeLabel = "Backend Agent",
                    agentBrief = secretAgentBriefAgent,
                    sortOrder = 2,
                ),
            ),
        )

        val teamSections = buildPlan(teamProject, origin = null, notes = PlanNotes())
        val teamMarkdown = planMarkdown(teamProject.name, teamSections)
        val combinedText = teamSections.joinToString("\n") { "${it.title}\n${it.body}" } + "\n" + teamMarkdown

        assertTrue(combinedText.contains("活动创建与二维码生成"))
        assertFalse("TEAM mode must exclude AGENT tasks", combinedText.contains("隐藏的AI自动化任务"))
        assertTrue(combinedText.contains("林同学"))
        assertTrue(combinedText.contains("陈同学"))

        assertFalse("must never export inviteCode", combinedText.contains(secretInviteCode))
        assertFalse("must never export owner account", combinedText.contains(secretOwnerAccount))
        assertFalse("must never export member account", combinedText.contains(secretMemberAccount))
        assertFalse("must never export human task agentBrief", combinedText.contains(secretAgentBriefHuman))
        assertFalse("must never export agent task agentBrief", combinedText.contains(secretAgentBriefAgent))

        val uiBody = teamSections.first { it.title == "界面设计" }.body
        assertTrue(uiBody.contains("底部四Tab + 卡片流"))
        assertTrue(uiBody.contains("NAV4_CARD_FEED"))
        assertTrue(uiBody.contains("炽橙青灰"))
        assertTrue(uiBody.contains("#F25A1C"))
        assertTrue(uiBody.contains("极简票务签到卡片"))
        assertTrue(uiBody.contains("借鉴二维码核销弹窗布局"))
        assertTrue(uiBody.contains("清晰卡片层级规范"))

        val soloProject = teamProject.copy(
            collabMode = "SOLO_AGENTS",
            agentRoles = listOf("产品 Agent", "UI Agent"),
        )
        val soloSections = buildPlan(soloProject, origin = null, notes = PlanNotes())
        val soloCombined = soloSections.joinToString("\n") { it.body }
        assertTrue(soloCombined.contains("隐藏的AI自动化任务"))
        assertFalse("SOLO_AGENTS mode must exclude HUMAN tasks", soloCombined.contains("活动创建与二维码生成"))
        assertFalse("SOLO_AGENTS mode must still never export agentBrief", soloCombined.contains(secretAgentBriefAgent))
    }

    @Test
    fun durationTagsAndPlatformsProduceDistinctGuidance() {
        val sprint = buildPlan(
            project = ProjectDetailDto(id = 6, name = "快记", platform = "ANDROID", durationTag = "SPRINT_3D"),
            origin = null,
            notes = PlanNotes(),
        ).associateBy { it.title }
        val course = buildPlan(
            project = ProjectDetailDto(id = 7, name = "课表通", platform = "WEB", durationTag = "COURSE_2W"),
            origin = null,
            notes = PlanNotes(),
        ).associateBy { it.title }
        val capstone = buildPlan(
            project = ProjectDetailDto(id = 8, name = "实验室调度平台", platform = "MINIAPP", durationTag = "CAPSTONE"),
            origin = null,
            notes = PlanNotes(),
        ).associateBy { it.title }

        assertTrue(sprint.getValue("排期与分工").body.contains("第 1 天"))
        assertTrue(course.getValue("排期与分工").body.contains("第 1～3 天"))
        assertTrue(capstone.getValue("排期与分工").body.contains("第 5 阶段"))

        assertTrue(sprint.getValue("技术架构").body.contains("Jetpack Compose"))
        assertTrue(course.getValue("技术架构").body.contains("TypeScript"))
        assertTrue(capstone.getValue("界面设计").body.contains("胶囊区"))
    }

    @Test
    fun planMarkdownIncludesTitleAllTenNumberedSectionsAndCodeFencedTree() {
        val project = ProjectDetailDto(
            id = 9,
            name = "灵构笔记",
            description = "首版功能　新建笔记、导出文档",
            platform = "ANDROID",
            durationTag = "COURSE_2W",
            collabMode = "SOLO_AGENTS",
        )
        val sections = buildPlan(project, origin = null, notes = PlanNotes())
        val markdown = planMarkdown(project.name, sections)

        assertTrue(markdown.startsWith("# 灵构笔记 项目规划书\n"))
        expectedTitles.forEachIndexed { index, title ->
            assertTrue(
                "missing numbered heading ${index + 1}. $title",
                markdown.contains("## ${index + 1}. $title\n"),
            )
        }
        assertTrue(markdown.contains("```text\n灵构笔记\n"))
        assertTrue(markdown.contains("新建笔记"))
        assertTrue(markdown.contains("导出文档"))

        val untitled = planMarkdown("   ", sections)
        assertTrue(untitled.startsWith("# 未命名项目 项目规划书\n"))
    }

    @Test
    fun devTasksStayInScheduleAndNeverLeakIntoProductStructureOrCoreFlow() {
        val project = ProjectDetailDto(
            id = 10,
            name = "习惯拼图",
            description = "首版功能　制定挑战、解锁拼图",
            platform = "ANDROID",
            durationTag = "COURSE_2W",
            collabMode = "SOLO_AGENTS",
            tasks = listOf(
                ProjectTaskDto(
                    id = 201,
                    title = "合并代码",
                    priority = "MVP",
                    isDone = false,
                    assigneeType = "AGENT",
                    assigneeLabel = "开发 Agent",
                    sortOrder = 1,
                ),
            ),
        )

        val map = buildPlan(project = project, origin = null, notes = PlanNotes()).associateBy { it.title }

        val featureBody = map.getValue("首版功能及产品结构树").body
        assertTrue(featureBody.contains("制定挑战"))
        assertTrue(featureBody.contains("解锁拼图"))
        assertFalse("dev task must not enter product structure", featureBody.contains("合并代码"))

        val flowBody = map.getValue("核心流程").body
        assertTrue(flowBody.contains("制定挑战"))
        assertTrue(flowBody.contains("解锁拼图"))
        assertFalse("dev task must not enter core flow", flowBody.contains("合并代码"))

        val scheduleBody = map.getValue("排期与分工").body
        assertTrue(scheduleBody.contains("合并代码"))
    }

    @Test
    fun planNotesAndPlanOriginSupportJsonSerializationRoundTrip() {
        val json = Json { encodeDefaults = true }
        val notes = PlanNotes(
            background = "校园自习室找座效率低",
            features = "制定挑战\n解锁拼图",
            audience = "高校学生",
            risk = "弱网异常",
        )
        val encodedNotes = json.encodeToString(PlanNotes.serializer(), notes)
        assertEquals(notes, json.decodeFromString(PlanNotes.serializer(), encodedNotes))

        val origin = PlanOrigin(
            keywords = "错题、复盘",
            source = "ai",
            proposals = listOf(
                AiThemeProposalDto(
                    title = "错题雷达",
                    subtitle = "按知识点追踪复习节奏",
                    platform = "ANDROID",
                    durationTag = "COURSE_2W",
                    highlights = listOf("拍照归类"),
                ),
            ),
            selected = 0,
        )
        val encodedOrigin = json.encodeToString(PlanOrigin.serializer(), origin)
        assertEquals(origin, json.decodeFromString(PlanOrigin.serializer(), encodedOrigin))
    }
}
