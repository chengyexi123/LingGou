package com.linggou.app.feature.project

import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.network.AiThemeProposalDto
import com.linggou.app.core.network.LayoutTemplateDto
import com.linggou.app.core.network.MoodboardItemDto
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.ProjectTaskDto
import com.linggou.app.core.network.visibleTasks
import kotlinx.serialization.Serializable

internal data class PlanSection(
    val title: String,
    val body: String,
)

@Serializable
internal data class PlanNotes(
    val audience: String = "",
    val reason: String = "",
    val innovation: String = "",
    val flow: String = "",
    val tech: String = "",
    val schedule: String = "",
    val acceptance: String = "",
    val risk: String = "",
    val background: String = "",
    val features: String = "",
    val visualStyleId: String = "",
    val dynamicDraftJson: String = "",
    val dynamicDraftKey: String = "",
)

@Serializable
internal data class PlanOrigin(
    val keywords: String = "",
    val source: String = "",
    val proposals: List<AiThemeProposalDto> = emptyList(),
    val selected: Int = 0,
)

private enum class FeatureSource {
    NOTES,
    BRIEF,
    PROPOSAL,
    NONE,
}

private data class ResolvedFeatures(
    val items: List<String>,
    val source: FeatureSource,
)

private data class ParsedCaution(
    val acceptances: List<String> = emptyList(),
    val risks: List<String> = emptyList(),
)

private data class ParsedBrief(
    val summary: String = "",
    val keywords: String = "",
    val features: List<String> = emptyList(),
    val caution: ParsedCaution = ParsedCaution(),
)

internal fun buildPlan(
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    notes: PlanNotes,
): List<PlanSection> {
    val projectName = project.name.cleanLine().ifBlank { "未命名项目" }
    val brief = parseBrief(project.description)
    val selectedProposal = origin?.proposals?.getOrNull(origin.selected)
    val selectedCaution = parseCaution(selectedProposal?.pitfalls.orEmpty())
    val activeTasks = visibleTasks(project.tasks, project.collabMode)
        .sortedWith(compareBy<ProjectTaskDto> { it.sortOrder }.thenBy { it.id })
    val resolvedFeatures = resolveProductFeatures(notes.features, brief, selectedProposal)
    val desktop = desktopSpecOrNull(project.platform, notes.tech)
    val dynamicDesign = resolveDynamicPackDesign(
        project = project,
        features = resolvedFeatures.items,
        notes = notes,
        keywords = origin?.keywords.orEmpty().ifBlank { brief.keywords },
    )

    return listOf(
        PlanSection(
            title = "项目背景和灵感",
            body = buildBackgroundSection(project, projectName, brief, origin, selectedProposal, notes.background, desktop),
        ),
        PlanSection(
            title = "用户与痛点",
            body = buildAudienceSection(project, brief, selectedProposal, notes.audience),
        ),
        PlanSection(
            title = "方案对比与选型",
            body = buildComparisonSection(project, projectName, origin, selectedProposal, resolvedFeatures, notes.reason),
        ),
        PlanSection(
            title = "定位与创新",
            body = buildInnovationSection(project, projectName, brief, selectedProposal, resolvedFeatures, notes.innovation),
        ),
        PlanSection(
            title = "首版功能及产品结构树",
            body = buildFeatureTreeSection(
                project = project,
                projectName = projectName,
                features = resolvedFeatures,
                visualStyle = findVisualStyle(notes.visualStyleId),
                dynamicDesign = dynamicDesign,
            ),
        ),
        PlanSection(
            title = "核心流程",
            body = buildFlowSection(project, projectName, resolvedFeatures, notes.flow),
        ),
        PlanSection(
            title = "界面设计",
            body = buildUiDesignSection(
                project = project,
                projectName = projectName,
                briefKeywords = brief.keywords,
                origin = origin,
                visualStyle = findVisualStyle(notes.visualStyleId),
                features = resolvedFeatures.items,
                notes = notes,
                dynamicDesign = dynamicDesign,
                desktop = desktop,
            ),
        ),
        PlanSection(
            title = "技术架构",
            body = buildTechSection(project, notes.tech, desktop),
        ),
        PlanSection(
            title = "排期与分工",
            body = buildScheduleSection(project, origin, notes, activeTasks),
        ),
        PlanSection(
            title = "风险和验收",
            body = buildRiskAndAcceptanceSection(
                project = project,
                features = resolvedFeatures,
                briefCaution = brief.caution,
                proposalCaution = selectedCaution,
                riskNote = notes.risk,
                acceptanceNote = notes.acceptance,
            ),
        ),
    )
}

internal fun planMarkdown(name: String, sections: List<PlanSection>): String {
    val safeName = name.cleanLine().ifBlank { "未命名项目" }
    val heading = if (safeName.endsWith("规划书")) safeName else "$safeName 项目规划书"

    return buildString {
        append("# ").append(heading).append("\n")
        sections.forEachIndexed { index, section ->
            append("\n## ").append(index + 1).append(". ").append(section.title.cleanLine()).append("\n\n")
            val formattedBody = formatBodyForMarkdown(section.body)
            if (formattedBody.isNotEmpty()) {
                append(formattedBody).append("\n")
            }
        }
    }.trimEnd() + "\n"
}

private fun buildBackgroundSection(
    project: ProjectDetailDto,
    projectName: String,
    brief: ParsedBrief,
    origin: PlanOrigin?,
    selectedProposal: AiThemeProposalDto?,
    backgroundNote: String,
    desktop: DesktopSpec? = null,
): String {
    val editedBackground = backgroundNote.cleanBlock()
    val summary = brief.summary.ifBlank { selectedProposal?.subtitle?.cleanLine().orEmpty() }
    val keywords = origin?.keywords?.cleanLine().orEmpty().ifBlank { brief.keywords }
    val lines = mutableListOf(
        "项目名称：$projectName",
        "目标平台：${platformLabel(project.platform)}",
        "计划周期：${durationLabel(project.durationTag)}",
        "协作模式：${collabModeLabel(project.collabMode)}",
    )
    if (desktop != null) {
        lines += "目标系统：${desktop.os.ifBlank { "跨平台" }}"
        lines += "桌面技术栈：${desktop.stack.ifBlank { "按老师要求自动推荐" }}"
        if (desktop.summary.isNotBlank()) {
            lines += "技术约束：${desktop.summary.trim()}"
        }
    }
    if (origin != null) {
        lines += "立项来源：${sourceLabel(origin.source)}"
    }
    if (keywords.isNotBlank()) {
        lines += "灵感关键词：$keywords"
    }
    lines += ""
    when {
        editedBackground.isNotBlank() -> {
            lines += "项目背景："
            lines += editedBackground
        }

        summary.isNotBlank() -> {
            lines += "项目概述：$summary"
        }

        keywords.isBlank() && origin == null -> {
            lines += "待补充：请用 2～3 句话补充选题缘起、真实场景与拟解决的问题。"
        }

        else -> {
            lines += "待补充：请补充 2～3 句项目背景，明确选题对应的真实场景与课程目标。"
        }
    }
    return lines.joinToString("\n").trim()
}

private fun buildAudienceSection(
    project: ProjectDetailDto,
    brief: ParsedBrief,
    selectedProposal: AiThemeProposalDto?,
    audienceNote: String,
): String {
    val edited = audienceNote.cleanBlock()
    if (edited.isNotBlank()) return edited

    val summary = brief.summary.ifBlank { selectedProposal?.subtitle?.cleanLine().orEmpty() }
    val lines = mutableListOf(
        "待补充：尚未填写目标用户与痛点分析。",
        "- 目标用户与场景：明确核心使用群体，以及在${platformShortLabel(project.platform)}端的典型使用时机与频次。",
        "- 核心痛点：梳理 2～3 个现有方式中耗时、易错或不便追踪的具体环节。",
    )
    if (summary.isNotBlank()) {
        lines += "- 待验证问题：围绕「$summary」，目标人群目前处理该事务最耗时的环节是什么，现有方式有哪些不足？"
    } else {
        lines += "- 待验证问题：目标人群目前如何处理这一需求，哪个环节最容易出错或中断？"
    }
    return lines.joinToString("\n")
}

private fun buildComparisonSection(
    project: ProjectDetailDto,
    projectName: String,
    origin: PlanOrigin?,
    selectedProposal: AiThemeProposalDto?,
    features: ResolvedFeatures,
    reasonNote: String,
): String {
    val lines = mutableListOf<String>()
    val proposals = origin?.proposals.orEmpty()
    val validSelectedIndex = origin?.selected?.takeIf { it in proposals.indices } ?: -1
    val others = if (origin != null && proposals.isNotEmpty()) {
        proposals.withIndex().filter { it.index != validSelectedIndex }.map { it.value }
    } else {
        emptyList()
    }

    if (origin != null && proposals.isNotEmpty()) {
        val keywordSuffix = origin.keywords.cleanLine().takeIf { it.isNotBlank() }?.let { "（关键词：$it）" }.orEmpty()
        lines += "立项生成来源：${sourceLabel(origin.source)}$keywordSuffix"

        if (selectedProposal != null) {
            val proposalTitle = selectedProposal.title.cleanLine().ifBlank { "未命名方案" }
            lines += ""
            lines += "立项时已选方案：$proposalTitle"
            selectedProposal.subtitle.cleanLine().takeIf { it.isNotBlank() }?.let {
                lines += "  简介：$it"
            }
            selectedProposal.comparison.cleanLine().takeIf { it.isNotBlank() }?.let {
                lines += "  差异点：$it"
            }
            val highlights = selectedProposal.highlights.map { it.cleanLine() }.filter { it.isNotBlank() }
            if (highlights.isNotEmpty()) {
                lines += "  初始要点：${highlights.joinToString("、")}"
            }
        }

        if (others.isNotEmpty()) {
            lines += ""
            lines += "未选候选方案："
            others.forEach { candidate ->
                val title = candidate.title.cleanLine().ifBlank { "未命名候选" }
                val sub = candidate.subtitle.cleanLine().ifBlank { "未填写简介" }
                lines += "- $title：$sub"
                candidate.comparison.cleanLine().takeIf { it.isNotBlank() }?.let {
                    lines += "  差异：$it"
                }
                val candidateHighlights = candidate.highlights.map { it.cleanLine() }.filter { it.isNotBlank() }
                if (candidateHighlights.isNotEmpty()) {
                    lines += "  要点：${candidateHighlights.joinToString("、")}"
                }
                candidate.pitfalls.cleanLine().takeIf { it.isNotBlank() }?.let {
                    lines += "  难点：$it"
                }
            }
        }

        val selectedTitle = selectedProposal?.title?.cleanLine().orEmpty()
        val renamed = selectedTitle.isNotBlank() && selectedTitle != projectName
        val hasCurrentFeatures = features.source == FeatureSource.NOTES || features.source == FeatureSource.BRIEF
        if (renamed || hasCurrentFeatures) {
            lines += ""
            if (renamed) {
                lines += "当前版本：项目已编辑命名为「$projectName」，立项方案仅作前期参考。"
            }
            if (hasCurrentFeatures) {
                lines += "当前首版范围：${features.items.joinToString("、")}。"
            }
        }
    } else if (origin != null && origin.source.isNotBlank()) {
        lines += "立项生成来源：${sourceLabel(origin.source)}（未保存候选方案明细）。"
        if (features.source == FeatureSource.NOTES || features.source == FeatureSource.BRIEF) {
            lines += "当前首版范围：${features.items.joinToString("、")}。"
        }
    } else {
        lines += "暂无立项候选方案对比记录。"
        if (features.source == FeatureSource.NOTES || features.source == FeatureSource.BRIEF) {
            lines += "当前首版范围：${features.items.joinToString("、")}。"
        }
    }

    lines += ""
    val editedReason = reasonNote.cleanBlock()
    if (editedReason.isNotBlank()) {
        lines += "选型理由："
        lines += editedReason
    } else {
        lines += "选型理由（待补充）：${buildReasonSuggestion(project, selectedProposal, others, features)}"
    }
    return lines.joinToString("\n").trim()
}

private fun buildReasonSuggestion(
    project: ProjectDetailDto,
    selectedProposal: AiThemeProposalDto?,
    others: List<AiThemeProposalDto>,
    features: ResolvedFeatures,
): String {
    val duration = durationLabel(project.durationTag)
    val platform = platformLabel(project.platform)
    val coreFeatures = features.items.take(3).joinToString("、")
    val otherTitles = others.map { it.title.cleanLine() }.filter { it.isNotBlank() }.take(2)
    val diffCue = selectedProposal?.comparison?.cleanLine().orEmpty()
        .ifBlank { others.firstOrNull()?.comparison?.cleanLine().orEmpty() }

    return when {
        coreFeatures.isNotBlank() && otherTitles.isNotEmpty() && diffCue.isNotBlank() ->
            "建议说明聚焦「$coreFeatures」时，为何在${duration}内比「${otherTitles.joinToString("」「")}」更契合（可结合「$diffCue」对比工作量与演示效果）。"

        coreFeatures.isNotBlank() && otherTitles.isNotEmpty() ->
            "建议结合${duration}与${platform}，说明围绕「$coreFeatures」落地相比「${otherTitles.joinToString("」「")}」在工作量与演示聚焦度上的优势。"

        coreFeatures.isNotBlank() ->
            "建议结合${duration}，说明聚焦首版功能「$coreFeatures」的原因，并补充 1 个被排除的备选思路作对比。"

        otherTitles.isNotEmpty() ->
            "建议结合${duration}与${platform}，对比「${otherTitles.joinToString("」「")}」说明当前方案在工作量可控性与演示清晰度上的取舍。"

        else ->
            "建议结合${duration}与${platform}，从工作量可控性与问题聚焦度说明选题取舍，并补充 1 个被排除的备选思路。"
    }
}

private fun buildInnovationSection(
    project: ProjectDetailDto,
    projectName: String,
    brief: ParsedBrief,
    selectedProposal: AiThemeProposalDto?,
    features: ResolvedFeatures,
    innovationNote: String,
): String {
    val summary = brief.summary.ifBlank { selectedProposal?.subtitle?.cleanLine().orEmpty() }
    val lines = mutableListOf(
        "产品定位：「$projectName」面向${platformShortLabel(project.platform)}端，定位为${durationScopeHint(project.durationTag)}。",
    )
    if (summary.isNotBlank()) {
        lines += "聚焦方向：$summary"
    }
    selectedProposal?.comparison?.cleanLine()?.takeIf { it.isNotBlank() }?.let {
        lines += "立项差异参考：$it"
    }

    lines += ""
    val edited = innovationNote.cleanBlock()
    if (edited.isNotBlank()) {
        lines += "创新与差异化："
        lines += edited
    } else {
        val demoTarget = features.items.take(2).joinToString("、")
        val demoProposal = if (demoTarget.isNotBlank()) {
            "优先准备 1～2 个可现场演示的亮点，例如通过「$demoTarget」展示相比通用工具更精简的操作路径或专属场景模板。"
        } else {
            "优先准备 1～2 个可现场演示的亮点，例如展示相比通用工具更精简的高频操作路径，或针对目标场景定制的专属模板与视图。"
        }
        lines += "创新与差异化（待补充）：$demoProposal"
    }
    return lines.joinToString("\n").trim()
}

private fun buildFeatureTreeSection(
    project: ProjectDetailDto,
    projectName: String,
    features: ResolvedFeatures,
    visualStyle: VisualStylePreset? = null,
    dynamicDesign: DynamicPackDesign? = null,
): String {
    val lines = mutableListOf<String>()
    when (features.source) {
        FeatureSource.NOTES, FeatureSource.BRIEF -> {
            lines += "首版核心功能（共 ${features.items.size} 项）："
            lines += ""
            lines += renderSimpleFeatureTree(projectName, "首版核心功能", features.items)
        }

        FeatureSource.PROPOSAL -> {
            lines += "首版功能参考（源自立项构想，共 ${features.items.size} 项，可按实际交付范围调整）："
            lines += ""
            lines += renderSimpleFeatureTree(projectName, "首版功能参考", features.items)
        }

        FeatureSource.NONE -> {
            lines += "待补充：尚未明确首版核心功能，建议聚焦 3～5 个可演示的用户功能模块。"
        }
    }

    if (visualStyle != null) {
        lines += ""
        if (dynamicDesign != null) {
            val pageSummary = dynamicDesign.draft.pages.indices.joinToString("；") { index ->
                val page = dynamicDesign.draft.pages[index]
                val pageTitle = sanitizeDynamicPackInline(page.title).ifBlank { "未命名页面" }
                val layout = dynamicDesign.pageLayouts.getOrElse(index) { page.layout }
                "第 ${index + 1} 页「$pageTitle」（布局：$layout）"
            }
            lines += "关联页面结构：已采纳动态界面设计稿共 ${dynamicDesign.draft.pages.size} 页——$pageSummary（视觉预设：${visualStyle.name}，详见界面设计章节与 design/PAGES.md）"
        } else {
            lines += "关联页面结构：${visualStyle.layoutName}（视觉预设：${visualStyle.name}，只细化构图、密度和色彩倾向）"
        }
    } else {
        project.layoutTemplate?.let { layout ->
            val name = layout.name.cleanLine()
            val code = layout.structureCode.cleanLine()
            if (name.isNotBlank()) {
                lines += ""
                lines += if (code.isNotBlank()) {
                    "关联页面结构：$name（$code）"
                } else {
                    "关联页面结构：$name"
                }
            }
        }
    }
    return lines.joinToString("\n").trim()
}

private fun buildFlowSection(
    project: ProjectDetailDto,
    projectName: String,
    features: ResolvedFeatures,
    flowNote: String,
): String {
    val edited = flowNote.cleanBlock()
    if (edited.isNotBlank()) return edited

    val lines = mutableListOf<String>()
    if (features.items.isNotEmpty()) {
        val coreSteps = features.items.take(5)
        lines += "建议主流程（按首版功能初步梳理，可补充页面跳转与异常处理）："
        lines += "1. 在${platformShortLabel(project.platform)}端进入「$projectName」主界面"
        coreSteps.forEachIndexed { idx, feature ->
            lines += "${idx + 2}. $feature"
        }
        lines += "${coreSteps.size + 2}. 查看结果反馈并保存记录"
    } else {
        lines += "待补充：尚未填写核心业务流程，建议确定首版功能后，按「进入主界面 -> 触发核心功能 -> 查看与保存结果 -> 异常分支处理」的顺序补充操作路径。"
    }
    return lines.joinToString("\n")
}

private fun buildUiDesignSection(
    project: ProjectDetailDto,
    projectName: String = project.name.cleanLine().ifBlank { "未命名项目" },
    briefKeywords: String = "",
    origin: PlanOrigin? = null,
    visualStyle: VisualStylePreset? = null,
    features: List<String> = emptyList(),
    notes: PlanNotes? = null,
    dynamicDesign: DynamicPackDesign? = null,
    desktop: DesktopSpec? = null,
): String {
    val resolvedDynamic = dynamicDesign ?: notes?.let { note ->
        resolveDynamicPackDesign(
            project = project,
            features = features,
            notes = note,
            keywords = origin?.keywords.orEmpty().ifBlank { briefKeywords },
        )
    }
    if (visualStyle != null && resolvedDynamic != null) {
        val lines = buildDynamicUiDesignSectionLines(resolvedDynamic).toMutableList()
        appendDesktopUiGuidance(lines, desktop)
        lines += ""
        appendMoodboardBlock(lines, project.moodboard)
        if (!resolvedDynamic.blueprint.skill.isBuiltIn) {
            project.pageSkill?.let { skill ->
                lines += ""
                appendPageSkillBlock(lines, skill)
            }
        }
        return lines.joinToString("\n").trim()
    }
    if (visualStyle != null) {
        val featureRefs = features.mapIndexed { idx, title ->
            VisualFeatureRef(
                id = "F${(idx + 1).toString().padStart(2, '0')}",
                title = title,
            )
        }
        val blueprint = buildVisualDesignBlueprint(
            projectName = projectName,
            platform = project.platform,
            description = project.description,
            keywords = origin?.keywords.orEmpty().ifBlank { briefKeywords },
            style = visualStyle,
            features = featureRefs,
            pageSkill = project.pageSkill,
        )
        val lines = mutableListOf<String>()
        lines += buildVisualStylePlanSectionLines(blueprint, project)
        appendDesktopUiGuidance(lines, desktop)
        lines += ""
        appendMoodboardBlock(lines, project.moodboard)
        if (!blueprint.skill.isBuiltIn) {
            project.pageSkill?.let { skill ->
                lines += ""
                appendPageSkillBlock(lines, skill)
            }
        }
        return lines.joinToString("\n").trim()
    }
    val lines = mutableListOf(
        "平台交互方向：${platformUiGuidance(project.platform, project.pageSkill, desktop)}",
        "",
    )
    appendLayoutBlock(lines, project.layoutTemplate)
    lines += ""
    appendPaletteBlock(lines, project.paletteName, project.palette)
    lines += ""
    appendMoodboardBlock(lines, project.moodboard)
    project.pageSkill?.let { skill ->
        lines += ""
        appendPageSkillBlock(lines, skill)
    }
    return lines.joinToString("\n").trim()
}

private fun appendLayoutBlock(lines: MutableList<String>, layout: LayoutTemplateDto?) {
    if (layout == null) {
        lines += "布局骨架（待补充）：尚未选定布局模板，建议先明确主导航形态与首屏核心信息层级。"
        return
    }
    val name = layout.name.cleanLine().ifBlank { "已选布局" }
    val code = layout.structureCode.cleanLine()
    lines += if (code.isNotBlank()) "布局骨架：$name（结构编码：$code）" else "布局骨架：$name"
    layout.summary.cleanLine().takeIf { it.isNotBlank() }?.let {
        lines += "  结构说明：$it"
    }
    layout.bestFor.cleanLine().takeIf { it.isNotBlank() }?.let {
        lines += "  适用场景：$it"
    }
    val components = layout.recommendedComponents.map { it.cleanLine() }.filter { it.isNotBlank() }
    if (components.isNotEmpty()) {
        lines += "  推荐组件：${components.joinToString("、")}"
    }
}

private fun appendPaletteBlock(
    lines: MutableList<String>,
    paletteName: String?,
    palette: List<String>,
) {
    val colors = palette.map { it.cleanLine() }.filter { it.isNotBlank() }
    val cleanName = paletteName?.cleanLine().orEmpty()
    if (colors.isEmpty() && cleanName.isBlank()) {
        lines += "配色方案（待补充）：尚未配置主题色板，建议确定 1 个主色、1 个强调色及清晰的中性背景层级。"
        return
    }
    val displayName = cleanName.ifBlank { "自定义色板" }
    val colorText = if (colors.isNotEmpty()) "（${colors.joinToString("、")}）" else ""
    lines += "配色方案：$displayName$colorText"
    lines += "  应用建议：明确主按钮、卡片底色与正文的对比度，保持全站语义色一致。"
}

private fun appendMoodboardBlock(lines: MutableList<String>, moodboard: List<MoodboardItemDto>) {
    if (moodboard.isEmpty()) {
        lines += "情绪板参考（待补充）：尚未收集界面参考，建议添加 2～3 个同类参考案例并备注可借鉴的排布与细节。"
        return
    }
    lines += "情绪板参考（共 ${moodboard.size} 项）："
    moodboard.forEach { item ->
        val title = item.title.cleanLine().ifBlank { "未命名参考" }
        val details = buildList {
            item.techStack.cleanLine().takeIf { it.isNotBlank() }?.let { add("技术栈：$it") }
            val itemColors = item.palette.map { it.cleanLine() }.filter { it.isNotBlank() }
            if (itemColors.isNotEmpty()) add("配色：${itemColors.joinToString("/")}")
            item.note.cleanLine().takeIf { it.isNotBlank() }?.let { add("参考笔记：$it") }
        }
        lines += if (details.isNotEmpty()) {
            "- $title（${details.joinToString("；")}）"
        } else {
            "- $title"
        }
    }
}

private fun appendPageSkillBlock(lines: MutableList<String>, skill: PageSkillDto) {
    val title = skill.name.cleanLine().ifBlank { "已选页面规范" }
    val summary = skill.summary.cleanLine()
    lines += if (summary.isNotBlank()) "页面设计规范：$title——$summary" else "页面设计规范：$title"
    val rules = skill.rules.map { it.cleanLine() }.filter { it.isNotBlank() }.take(4)
    if (rules.isNotEmpty()) {
        lines += "  核心准则：${rules.joinToString("；")}"
    }
    val antiPatterns = skill.antiPatterns.map { it.cleanLine() }.filter { it.isNotBlank() }.take(3)
    if (antiPatterns.isNotEmpty()) {
        lines += "  避免反模式：${antiPatterns.joinToString("；")}"
    }
}

private fun buildTechSection(
    project: ProjectDetailDto,
    techNote: String,
    desktop: DesktopSpec? = null,
): String {
    if (desktop != null) {
        return desktopTechLines(desktop, techNote).joinToString("\n").trim()
    }
    val edited = techNote.cleanBlock()
    if (edited.isNotBlank()) return edited

    val lines = mutableListOf(
        "建议技术架构（待补充确认，基于${platformLabel(project.platform)}）：",
        platformTechGuidance(project.platform),
    )

    val refStacks = project.moodboard
        .map { it.techStack.cleanLine() }
        .filter { it.isNotBlank() }
        .distinct()
    if (refStacks.isNotEmpty()) {
        lines += "情绪板参考技术栈：${refStacks.joinToString("、")}"
    }

    val components = project.layoutTemplate?.recommendedComponents
        ?.map { it.cleanLine() }
        ?.filter { it.isNotBlank() }
        .orEmpty()
    if (components.isNotEmpty()) {
        lines += "页面关键组件参考：${components.joinToString("、")}"
    }

    lines += ""
    lines += "待补充：请根据课程技术要求进一步确认数据存储方案（本地数据库或后端接口）、关键数据结构及异常降级策略。"
    return lines.joinToString("\n").trim()
}

private fun buildScheduleSection(
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    notes: PlanNotes,
    activeTasks: List<ProjectTaskDto>,
): String {
    val lines = mutableListOf(
        "计划周期：${durationLabel(project.durationTag)}",
        "协作模式：${collabModeLabel(project.collabMode)}",
        "",
    )

    val editedSchedule = notes.schedule.cleanBlock()
    if (editedSchedule.isNotBlank()) {
        lines += "排期安排："
        lines += editedSchedule
    } else {
        lines += "建议阶段排期（待补充确认）："
        lines += durationPhaseSuggestions(project.durationTag)
    }
    lines += ""

    if (project.collabMode == "SOLO_AGENTS") {
        val plan = planAgentWork(project, origin, notes)
        val display = buildAgentWorkDisplay(project, plan)
        val visibleSolo = visibleTasks(project.tasks, project.collabMode)
            .sortedWith(compareBy<ProjectTaskDto> { it.sortOrder }.thenBy { it.id })
        val displayTaskIds = display.tasks.map { it.task.id }.toSet()
        val preservedVisible = visibleSolo.filter { it.id !in displayTaskIds }
        when {
            !display.hasConfirmedTasks -> {
                if (visibleSolo.isNotEmpty()) {
                    lines += "当前可见任务（共 ${visibleSolo.size} 项，保留原状态与角色）："
                    appendSoloVisibleTaskLines(lines, visibleSolo)
                    lines += "说明：开发包仅导出已确认的 AI 任务，可见手工任务不会被当作开发任务导出。"
                } else {
                    lines += "角色与任务分工（待补充）：当前为单人 + AI 协作模式，暂无可见任务。"
                    val suggestion = plan.reason.cleanBlock().ifBlank {
                        val featuresText = notes.features.cleanLine()
                        if (featuresText.isNotBlank()) {
                            "建议围绕首版功能（$featuresText）在灵构生成并确认分工。"
                        } else {
                            "建议先补充首版功能，再在灵构生成并确认分工。"
                        }
                    }
                    lines += "建议：$suggestion"
                    lines += "说明：开发包暂按本地默认方案生成待确认任务，规划书不将其视为已确认任务。"
                }
            }

            display.pendingUpdate -> {
                lines += "任务分工（待更新）：当前任务与最新功能/计划不一致，以下为预览建议。"
                lines += "变更预览：新增 ${plan.added} 项、受影响 ${plan.changed} 项、待移除 ${plan.removed} 项。"
                if (display.tasks.isEmpty()) {
                    lines += "预览建议：暂无任务预览，请先补充首版功能后再生成分工。"
                } else {
                    lines += "预览建议任务（共 ${display.tasks.size} 项）："
                    appendAgentWorkDisplayLines(lines, display)
                }
                if (preservedVisible.isNotEmpty()) {
                    lines += "现有可见任务（共 ${preservedVisible.size} 项，保留原状态与角色）："
                    appendSoloVisibleTaskLines(lines, preservedVisible)
                }
                lines += "请在灵构确认更新分工，开发包当前按最新功能预览导出。"
            }

            else -> {
                if (display.tasks.isNotEmpty()) {
                    lines += "当前任务分工（共 ${display.tasks.size} 项）："
                    appendAgentWorkDisplayLines(lines, display)
                    if (preservedVisible.isNotEmpty()) {
                        lines += "其他可见任务（共 ${preservedVisible.size} 项，保留原状态与角色）："
                        appendSoloVisibleTaskLines(lines, preservedVisible)
                    }
                } else if (preservedVisible.isNotEmpty()) {
                    lines += "当前可见任务（共 ${preservedVisible.size} 项，保留原状态与角色）："
                    appendSoloVisibleTaskLines(lines, preservedVisible)
                } else {
                    lines += "当前任务分工（共 0 项）："
                    lines += "- 暂无可见任务。"
                }
            }
        }
    } else {
        if (project.members.isNotEmpty()) {
            lines += "团队成员："
            project.members.forEach { member ->
                val nickname = member.nickname.cleanLine().ifBlank { "未命名成员" }
                lines += "- $nickname（${roleLabel(member.role)}）"
            }
        } else {
            lines += "团队分工（待补充）：当前尚未添加成员，建议明确界面设计、前端/客户端、数据接口与测试各自负责人。"
        }

        lines += ""
        if (activeTasks.isNotEmpty()) {
            val doneCount = activeTasks.count { it.isDone }
            lines += "当前可见任务分工（共 ${activeTasks.size} 项，已完成 $doneCount 项）："
            val grouped = activeTasks.groupBy { it.assigneeLabel.cleanLine().ifBlank { "未指派" } }
            grouped.forEach { (assignee, tasks) ->
                val groupDone = tasks.count { it.isDone }
                val summary = tasks.joinToString("；") { task ->
                    val status = if (task.isDone) "已完成" else "待完成"
                    "${task.title.cleanLine()}（${priorityLabel(task.priority)}/$status）"
                }
                lines += "- $assignee（$groupDone/${tasks.size} 已完成）：$summary"
            }
        } else {
            lines += "任务分配（待补充）：当前协作模式下暂无可见任务，建议按阶段拆解任务并明确负责人。"
        }
    }

    return lines.joinToString("\n").trim()
}

private fun appendAgentWorkDisplayLines(
    lines: MutableList<String>,
    display: AgentWorkDisplay,
) {
    display.tasks.forEach { item ->
        val assignee = item.assignee.cleanLine().ifBlank { "未指派" }
        val deps = if (item.dependencyNumbers.isEmpty()) "无" else item.dependencyNumbers.joinToString("、")
        val features = if (item.features.isEmpty()) "无" else item.features.joinToString("、")
        val scope = item.scope.cleanLine().ifBlank { "按 TASKS.md 约束" }
        val progress = if (item.isDone) "手机端已勾选（仍需实际验收）" else "未完成"
        lines += "- ${item.number} ${item.title.cleanLine()}｜负责人：$assignee｜前置依赖：$deps｜关联功能：$features｜允许范围：$scope｜手机端进度：$progress"
    }
}

private fun appendSoloVisibleTaskLines(
    lines: MutableList<String>,
    tasks: List<ProjectTaskDto>,
) {
    tasks.forEach { task ->
        val title = task.title.cleanLine().ifBlank { "未命名任务" }
        val assignee = task.assigneeLabel.cleanLine().ifBlank { "未指派" }
        val status = if (task.isDone) "已完成（手机端已勾选，仍需验收）" else "未完成"
        lines += "- $title｜负责人：$assignee｜状态：$status"
    }
}

private fun buildRiskAndAcceptanceSection(
    project: ProjectDetailDto,
    features: ResolvedFeatures,
    briefCaution: ParsedCaution,
    proposalCaution: ParsedCaution,
    riskNote: String,
    acceptanceNote: String,
): String {
    val lines = mutableListOf<String>()

    val editedRisk = riskNote.cleanBlock()
    if (editedRisk.isNotBlank()) {
        lines += "风险与应对："
        lines += editedRisk
    } else {
        val realRisks = mergeDistinctEntries(proposalCaution.risks, briefCaution.risks)
        if (realRisks.isNotEmpty()) {
            lines += "风险提示（源自项目简介/立项记录）："
            realRisks.forEach { lines += "- $it" }
            lines += "建议补充：为以上风险明确预警信号与降级处理方案。"
        } else {
            lines += "风险与应对（待补充）：建议结合「${durationLabel(project.durationTag)}」补充 2～3 项关键风险与预案："
            lines += "- 范围膨胀风险：优先冻结 MVP 主链路，非核心增强需求延后处理。"
            lines += "- 技术实现风险：提前验证${platformShortLabel(project.platform)}端关键组件或接口可行性，必要时准备本地兜底数据。"
            lines += "- 联调与演示风险：预留回归测试与演示演练时间，避免临近提交才首次整合。"
        }
    }

    lines += ""
    val editedAcceptance = acceptanceNote.cleanBlock()
    if (editedAcceptance.isNotBlank()) {
        lines += "验收标准："
        lines += editedAcceptance
    } else {
        val realAcceptances = mergeDistinctEntries(proposalCaution.acceptances, briefCaution.acceptances)
        if (realAcceptances.isNotEmpty()) {
            lines += "验收要点（源自项目简介/立项记录）："
            realAcceptances.forEach { lines += "- $it" }
            lines += "建议补充：可将上述要点细化为具体的操作步骤、输入样本与预期结果。"
        } else {
            lines += "验收标准（待补充）：建议以可演示、可复现的方式逐项确认："
            val coreFeatures = features.items.take(4)
            if (coreFeatures.isNotEmpty()) {
                lines += "- 核心功能闭环：${coreFeatures.joinToString("、")}均可从入口到结果完整操作并正确留存。"
            } else {
                lines += "- 核心功能闭环：首版主要功能可从入口到结果完整跑通，无崩溃或阻塞性错误。"
            }
            lines += "- 界面与适配：在目标${platformShortLabel(project.platform)}端常用屏幕下排版清晰，无明显重叠或截断。"
            lines += "- 异常与交付：空状态与非法输入有明确反馈，规划书与演示成果可稳定复现。"
        }
    }

    return lines.joinToString("\n").trim()
}

private fun mergeDistinctEntries(primary: List<String>, secondary: List<String>): List<String> {
    val result = mutableListOf<String>()
    (primary + secondary).forEach { raw ->
        val item = raw.cleanLine()
        if (item.isBlank()) return@forEach
        val prefix = item.removeSuffix("…")
        val duplicated = result.any { existing ->
            existing == item || (item.endsWith("…") && existing.startsWith(prefix))
        }
        if (!duplicated) {
            result += item
        }
    }
    return result
}

private fun parseBrief(description: String): ParsedBrief {
    if (description.isBlank()) return ParsedBrief()

    val summaryLines = mutableListOf<String>()
    var keywords = ""
    val features = mutableListOf<String>()
    val acceptances = mutableListOf<String>()
    val risks = mutableListOf<String>()

    description.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .forEach { line ->
            when {
                KEYWORDS_PREFIX.containsMatchIn(line) -> {
                    keywords = line.replaceFirst(KEYWORDS_PREFIX, "").cleanLine()
                }

                FEATURES_PREFIX.containsMatchIn(line) -> {
                    val raw = line.replaceFirst(FEATURES_PREFIX, "")
                    raw.split(FEATURE_DELIMITERS)
                        .map { it.cleanLine() }
                        .filter { it.isNotBlank() }
                        .forEach { features += it }
                }

                CAUTION_PREFIX.containsMatchIn(line) -> {
                    val parsed = parseCaution(line.replaceFirst(CAUTION_PREFIX, ""))
                    acceptances += parsed.acceptances
                    risks += parsed.risks
                }

                STANDALONE_ACCEPTANCE_PREFIX.containsMatchIn(line) ||
                    STANDALONE_RISK_PREFIX.containsMatchIn(line) -> {
                    val parsed = parseCaution(line)
                    acceptances += parsed.acceptances
                    risks += parsed.risks
                }

                else -> summaryLines += line.cleanLine()
            }
        }

    return ParsedBrief(
        summary = summaryLines.joinToString(" "),
        keywords = keywords,
        features = features.distinct(),
        caution = ParsedCaution(
            acceptances = acceptances.distinct(),
            risks = risks.distinct(),
        ),
    )
}

private fun parseCaution(raw: String): ParsedCaution {
    val cleaned = raw.cleanLine()
    if (cleaned.isBlank()) return ParsedCaution()

    val normalized = cleaned
        .replaceFirst(CAUTION_PREFIX, "")
        .replace(SENTENCE_BEFORE_CLAUSE, "；")
    val acceptances = mutableListOf<String>()
    val risks = mutableListOf<String>()

    normalized.split(CLAUSE_DELIMITERS)
        .map { it.cleanLine() }
        .filter { it.isNotBlank() }
        .forEach { segment ->
            when {
                ACCEPTANCE_PREFIX.containsMatchIn(segment) -> {
                    val body = segment.replaceFirst(ACCEPTANCE_PREFIX, "").cleanLine()
                    if (body.isNotBlank()) acceptances += body
                }

                RISK_PREFIX.containsMatchIn(segment) -> {
                    val body = segment.replaceFirst(RISK_PREFIX, "").cleanLine()
                    if (body.isNotBlank()) risks += body
                }

                else -> risks += segment
            }
        }

    return ParsedCaution(
        acceptances = acceptances.distinct(),
        risks = risks.distinct(),
    )
}

private fun resolveProductFeatures(
    featuresNote: String,
    brief: ParsedBrief,
    selectedProposal: AiThemeProposalDto?,
): ResolvedFeatures {
    val noteFeatures = parseNoteFeatures(featuresNote)
    if (noteFeatures.isNotEmpty()) {
        return ResolvedFeatures(noteFeatures, FeatureSource.NOTES)
    }
    if (brief.features.isNotEmpty()) {
        return ResolvedFeatures(brief.features, FeatureSource.BRIEF)
    }
    val proposalHighlights = selectedProposal?.highlights
        ?.map { it.cleanLine() }
        ?.filter { it.isNotBlank() }
        ?.distinct()
        .orEmpty()
    if (proposalHighlights.isNotEmpty()) {
        return ResolvedFeatures(proposalHighlights, FeatureSource.PROPOSAL)
    }
    return ResolvedFeatures(emptyList(), FeatureSource.NONE)
}

private fun parseNoteFeatures(raw: String): List<String> =
    raw.lines()
        .map { it.trim().replaceFirst(NOTE_LIST_PREFIX, "").cleanLine() }
        .filter { it.isNotBlank() }
        .distinct()

private fun renderSimpleFeatureTree(root: String, groupTitle: String, items: List<String>): String {
    val lines = mutableListOf(
        root,
        "└── $groupTitle",
    )
    items.forEachIndexed { idx, item ->
        val branch = if (idx == items.lastIndex) "└── " else "├── "
        lines += "    $branch$item"
    }
    return lines.joinToString("\n")
}

private fun formatBodyForMarkdown(body: String): String {
    val rawLines = body.trim().lines()
    if (rawLines.isEmpty() || (rawLines.size == 1 && rawLines[0].isBlank())) return ""

    val output = mutableListOf<String>()
    var i = 0
    while (i < rawLines.size) {
        val startsTreeBlock = i + 1 < rawLines.size &&
            !isTreeLine(rawLines[i]) &&
            rawLines[i].isNotBlank() &&
            isTreeLine(rawLines[i + 1])

        if (startsTreeBlock || isTreeLine(rawLines[i])) {
            output += "```text"
            if (startsTreeBlock) {
                output += rawLines[i]
                i++
            }
            while (i < rawLines.size && isTreeLine(rawLines[i])) {
                output += rawLines[i]
                i++
            }
            output += "```"
        } else {
            output += rawLines[i]
            i++
        }
    }
    return output.joinToString("\n").trim()
}

private fun isTreeLine(line: String): Boolean {
    val trimmed = line.trimStart()
    return trimmed.startsWith("├──") || trimmed.startsWith("└──") || trimmed.startsWith("│")
}

private fun platformLabel(platform: String): String = when (platform.trim().uppercase()) {
    "ANDROID" -> "Android 移动端"
    "WEB" -> "Web 网页端"
    "MINIAPP", "WECHAT", "MINIPROGRAM" -> "小程序端"
    "IOS" -> "iOS 移动端"
    "HARMONYOS", "ARKTS" -> "HarmonyOS 端"
    "DESKTOP" -> "桌面端"
    "FLUTTER", "KMP", "CROSS_PLATFORM" -> "跨端应用"
    else -> platform.cleanLine().ifBlank { "未指定平台" }
}

private fun platformShortLabel(platform: String): String = when (platform.trim().uppercase()) {
    "ANDROID" -> "Android "
    "WEB" -> "Web "
    "MINIAPP", "WECHAT", "MINIPROGRAM" -> "小程序"
    "IOS" -> "iOS "
    "HARMONYOS", "ARKTS" -> "HarmonyOS "
    "DESKTOP" -> "桌面"
    else -> platform.cleanLine().ifBlank { "目标" }
}

private fun desktopSpecOrNull(platform: String, tech: String): DesktopSpec? =
    if (platform.trim().uppercase() == "DESKTOP") desktopSpec(tech) else null

private fun desktopInteractionGuidance(spec: DesktopSpec): String {
    val os = spec.os.ifBlank { "跨平台" }
    val stack = spec.stack.ifBlank { "按老师要求" }
    val structure = spec.structure.trim()
    val base = "面向 $os 桌面端（$stack）：以键盘鼠标交互为主，提供清晰焦点态、常用快捷键与菜单/右键操作；窗口缩放支持自由调整大小、最小尺寸约束与高 DPI 适配，宽屏下采用侧栏与主工作区分栏布局。"
    return if (structure.isNotBlank()) "$base 项目结构：$structure。" else base
}

private fun appendDesktopUiGuidance(lines: MutableList<String>, desktop: DesktopSpec?) {
    if (desktop == null) return
    if (lines.isNotEmpty() && lines.last().isNotBlank()) lines += ""
    lines += "桌面交互方向：${desktopInteractionGuidance(desktop)}"
}

private fun desktopTechLines(spec: DesktopSpec, techNote: String): List<String> {
    val lines = mutableListOf<String>()
    val edited = techNote.cleanBlock()
    if (edited.isNotBlank()) {
        lines += "老师要求与技术选型："
        lines += edited
        lines += ""
    }
    val os = spec.os.ifBlank { "跨平台" }
    val stack = spec.stack.ifBlank { "按老师要求自动推荐" }
    lines += "桌面架构与交付说明（目标系统：$os｜技术栈：$stack）："
    if (spec.summary.isNotBlank()) lines += "- 总体说明：${spec.summary.trim()}"
    if (spec.structure.isNotBlank()) lines += "- 项目结构：${spec.structure.trim()}"
    if (spec.storage.isNotBlank()) lines += "- 数据存储：${spec.storage.trim()}"
    if (spec.build.isNotBlank()) lines += "- 构建方式：${spec.build.trim()}"
    if (spec.test.isNotBlank()) lines += "- 测试方式：${spec.test.trim()}"
    if (spec.artifact.isNotBlank()) lines += "- 交付产物：${spec.artifact.trim()}"
    return lines
}

private fun platformUiGuidance(
    platform: String,
    pageSkill: PageSkillDto? = null,
    desktop: DesktopSpec? = null,
): String = when (platform.trim().uppercase()) {
    "ANDROID" -> {
        val isDefaultMaterial = pageSkill == null ||
            (!pageSkill.isCustom && DesignSkillCatalog.isDefaultDesignSkill(pageSkill))
        val skillName = if (isDefaultMaterial) "" else pageSkill?.name?.cleanLine().orEmpty()
        if (skillName.isNotBlank()) {
            "由「$skillName」设计 Skill 主导全局视觉，统一导航、组件、表面层次、圆角间距、字体与语义色基调；视觉预设只细化构图、密度和色彩倾向，二者互不覆盖；兼顾单手触达、清晰导航层级、列表滚动流畅度与不同屏幕密度。"
        } else {
            "由 Material 3 Expressive 设计 Skill 主导全局视觉（无衬线字阶、大圆角按钮、色调选中底板、清晰表面层次与静态语义色；静态预览未读取壁纸动态色），视觉预设只细化构图、密度和色彩倾向，二者互不覆盖；兼顾单手触达、底部活动指示器标签栏或顶栏清晰层级、列表滚动流畅度与不同屏幕密度适配。"
        }
    }
    "WEB" -> "采用响应式网格布局，明确桌面端与移动端断点切换，兼顾顶部/侧边导航层级、键盘聚焦状态与内容留白。"
    "MINIAPP", "WECHAT", "MINIPROGRAM" -> "控制页面层级与首屏信息密度，预留右上角胶囊区安全空间，突出轻量高频操作入口。"
    "IOS" -> "遵循 Human Interface Guidelines，注重清晰的导航标题层级、手势返回一致性与安全区适配。"
    "HARMONYOS", "ARKTS" -> "遵循 HarmonyOS 设计规范，采用声明式卡片与分栏/底部页签结构，兼顾多尺寸屏幕自适应。"
    "DESKTOP" -> if (desktop != null) {
        desktopInteractionGuidance(desktop)
    } else {
        "面向桌面端：以键盘鼠标交互为主，提供清晰焦点态、常用快捷键与菜单/右键操作；窗口缩放支持自由调整大小、最小尺寸约束与高 DPI 适配，宽屏下采用侧栏与主工作区分栏布局。"
    }
    else -> "保持主次信息层级清晰、交互反馈及时，优先适配目标设备的主流视口尺寸。"
}

private fun platformTechGuidance(
    platform: String,
    desktop: DesktopSpec? = null,
    techNote: String = "",
): String = when (platform.trim().uppercase()) {
    "ANDROID" -> "- 客户端架构：Kotlin + Jetpack Compose + Material 3，采用单向数据流（ViewModel + StateFlow）拆分界面与状态。\n- 数据与网络：本地配置或离线数据使用 DataStore/Room，远端交互使用 Retrofit/OkHttp + kotlinx.serialization。"
    "WEB" -> "- 前端架构：TypeScript + 现代组件化框架（Vue 或 React）+ 清晰路由与状态管理。\n- 数据与接口：通过 REST API 与后端交互，配合浏览器本地存储缓存草稿与用户偏好。"
    "MINIAPP", "WECHAT", "MINIPROGRAM" -> "- 客户端架构：小程序原生或跨端框架（如 uni-app/Taro），按功能分包控制包体大小。\n- 数据与服务：使用本地 Storage 做轻量缓存，结合后端 API 或云开发实现核心数据持久化。"
    "IOS" -> "- 客户端架构：Swift + SwiftUI，采用 MVVM 分层管理界面状态与业务逻辑。\n- 数据与网络：使用 SwiftData/UserDefaults 做本地存储，URLSession 封装接口请求与错误映射。"
    "HARMONYOS", "ARKTS" -> "- 客户端架构：ArkTS + ArkUI 声明式组件，按页面与业务模块分层解耦。\n- 数据与网络：使用 Preferences/关系型数据库管理本地状态，HTTP 模块处理远端数据同步。"
    "DESKTOP" -> desktopTechLines(desktop ?: desktopSpec(techNote), techNote).joinToString("\n")
    else -> "- 分层架构：建议划分为界面展示层、业务逻辑层与数据存储层，明确模块边界。\n- 持久化与接口：根据课程要求确定本地存储与远端服务边界，统一处理异常状态。"
}

private fun durationLabel(durationTag: String): String = when (durationTag.trim().uppercase()) {
    "SPRINT_3D" -> "3天冲刺（SPRINT_3D）"
    "COURSE_2W" -> "两周课设（COURSE_2W）"
    "CAPSTONE" -> "大作业/毕业设计（CAPSTONE）"
    else -> durationTag.cleanLine().ifBlank { "未指定周期" }
}

private fun durationScopeHint(durationTag: String): String = when (durationTag.trim().uppercase()) {
    "SPRINT_3D" -> "聚焦单一核心闭环的 3 天快节奏最小可行版本（MVP）"
    "COURSE_2W" -> "结构完整、核心闭环可演示的两周课程设计项目"
    "CAPSTONE" -> "具备完整业务闭环、系统设计深度与可扩展性的综合大作业/毕业设计项目"
    else -> "聚焦真实使用场景的首版可运行项目"
}

private fun durationPhaseSuggestions(durationTag: String): List<String> = when (durationTag.trim().uppercase()) {
    "SPRINT_3D" -> listOf(
        "- 第 1 天（定型与骨架）：冻结 MVP 需求边界，搭建核心导航、基础界面与数据结构。",
        "- 第 2 天（主链路实现）：完成核心功能开发与数据打通，确保主流程可端到端运行。",
        "- 第 3 天（自测与交付）：修复阻塞性问题、准备演示样例并完成录屏或答辩展示。",
    )

    "COURSE_2W" -> listOf(
        "- 第 1～3 天（立项与原型）：收敛需求范围、敲定布局配色方案并完成基础工程搭建。",
        "- 第 4～9 天（核心开发）：按 MVP 优先级实现主要功能模块与本地/接口数据流转。",
        "- 第 10～12 天（联调与打磨）：补齐空状态、异常提示与界面细节，完成全链路自测。",
        "- 第 13～14 天（验收与汇报）：对照验收清单回归测试、整理规划书与答辩演示材料。",
    )

    "CAPSTONE" -> listOf(
        "- 第 1 阶段（需求与架构）：完成真实场景调研、功能边界界定、原型与数据模型设计。",
        "- 第 2 阶段（工程底座）：搭建分层架构、基础组件库与核心页面骨架。",
        "- 第 3 阶段（核心迭代）：分里程碑实现核心业务闭环与特色模块，持续自测复盘。",
        "- 第 4 阶段（系统测试）：执行功能回归、边界异常与多设备适配测试，优化体验与性能。",
        "- 第 5 阶段（总结与答辩）：完善设计说明书、准备可复现演示包并演练答辩。",
    )

    else -> listOf(
        "- 阶段 1（需求与原型）：明确 MVP 范围、页面骨架与数据结构。",
        "- 阶段 2（核心实现）：实现核心业务闭环并完成数据持久化。",
        "- 阶段 3（测试与交付）：回归测试修复缺陷，整理规划文档与演示材料。",
    )
}

private fun collabModeLabel(mode: String): String = when (mode.trim().uppercase()) {
    "SOLO_AGENTS" -> "单人 + AI 角色协作"
    "HUMAN_TEAM" -> "小组协作"
    "TEAM", "MULTI", "GROUP" -> "多人团队协作"
    else -> mode.cleanLine().ifBlank { "未指定协作模式" }
}

private fun sourceLabel(source: String): String {
    val clean = source.cleanLine()
    if (clean.isBlank()) return "未记录立项来源"
    val lower = clean.lowercase()
    return when {
        lower.contains("fallback") || lower.contains("local") || lower == "offline" ||
            lower == "preset" || lower == "curated" || lower == "template" || lower == "mock" ->
            "本地规则生成"

        lower == "ai" || lower == "llm" || lower == "remote" || lower == "online" ||
            lower.contains("ai_") || lower.startsWith("ai ") || lower == "openai" ->
            "AI 生成"

        else -> clean
    }
}

private fun roleLabel(role: String): String = when (role.trim().uppercase()) {
    "OWNER", "LEADER" -> "负责人"
    "MEMBER" -> "成员"
    else -> role.cleanLine().ifBlank { "成员" }
}

private fun priorityLabel(priority: String): String = when (priority.trim().uppercase()) {
    "MVP", "P0", "CORE", "MUST" -> "MVP"
    "P1", "PLUS", "ENHANCE", "NICE_TO_HAVE", "STRETCH" -> "进阶"
    else -> priority.cleanLine().ifBlank { "常规" }
}

private fun String.cleanLine(): String =
    trim().replace(Regex("""[ \t　]+"""), " ")

private fun String.cleanBlock(): String =
    lines()
        .map { it.trimEnd() }
        .dropWhile { it.isBlank() }
        .dropLastWhile { it.isBlank() }
        .joinToString("\n")

private val NOTE_LIST_PREFIX = Regex("""^(?:[-*•·]+|\d{1,2}[.、)）])\s*""")
private val KEYWORDS_PREFIX = Regex("""^灵感来源[:：\s　]+""")
private val FEATURES_PREFIX = Regex("""^首版功能[:：\s　]+""")
private val CAUTION_PREFIX = Regex("""^注意[:：\s　]+""")
private val STANDALONE_ACCEPTANCE_PREFIX = Regex("""^验收(?:标准|要点|目标|条件)?[:：\s　]+""")
private val STANDALONE_RISK_PREFIX = Regex("""^风险(?:提示|点|项)?[:：\s　]+""")
private val ACCEPTANCE_PREFIX = Regex("""^验收(?:标准|要点|目标|条件)?[:：\s　]*""")
private val RISK_PREFIX = Regex("""^风险(?:提示|点|项)?[:：\s　]*""")
private val FEATURE_DELIMITERS = Regex("""[、,，;；]+""")
private val CLAUSE_DELIMITERS = Regex("""[;；\n]+""")
private val SENTENCE_BEFORE_CLAUSE = Regex("""[。.]\s*(?=(?:验收|风险))""")

internal enum class AgentPackFeatureSource {
    NOTES,
    BRIEF,
    PROPOSAL,
    NONE,
}

internal data class AgentPackPlanContext(
    val projectName: String,
    val briefSummary: String,
    val briefKeywords: String,
    val briefAcceptances: List<String>,
    val briefRisks: List<String>,
    val selectedProposalSubtitle: String,
    val proposalAcceptances: List<String>,
    val proposalRisks: List<String>,
    val features: List<String>,
    val featureSource: AgentPackFeatureSource,
    val uiDesignSection: String,
    val platformName: String,
    val platformUiHint: String,
    val platformTechHint: String,
    val durationName: String,
    val durationHint: String,
    val durationPhases: List<String>,
    val visualStyleId: String = "",
)

internal fun resolveAgentPackPlanContext(
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    notes: PlanNotes,
): AgentPackPlanContext {
    val projectName = project.name.cleanLine().ifBlank { "未命名项目" }
    val brief = parseBrief(project.description)
    val selectedProposal = origin?.proposals?.getOrNull(origin.selected)
    val proposalCaution = parseCaution(selectedProposal?.pitfalls.orEmpty())
    val resolved = resolveProductFeatures(notes.features, brief, selectedProposal)
    val visualStyle = findVisualStyle(notes.visualStyleId)
    val desktop = desktopSpecOrNull(project.platform, notes.tech)
    val mappedSource = when (resolved.source) {
        FeatureSource.NOTES -> AgentPackFeatureSource.NOTES
        FeatureSource.BRIEF -> AgentPackFeatureSource.BRIEF
        FeatureSource.PROPOSAL -> AgentPackFeatureSource.PROPOSAL
        FeatureSource.NONE -> AgentPackFeatureSource.NONE
    }
    return AgentPackPlanContext(
        projectName = projectName,
        briefSummary = brief.summary,
        briefKeywords = brief.keywords,
        briefAcceptances = brief.caution.acceptances,
        briefRisks = brief.caution.risks,
        selectedProposalSubtitle = selectedProposal?.subtitle?.cleanLine().orEmpty(),
        proposalAcceptances = proposalCaution.acceptances,
        proposalRisks = proposalCaution.risks,
        features = resolved.items,
        featureSource = mappedSource,
        uiDesignSection = buildUiDesignSection(
            project = project,
            projectName = projectName,
            briefKeywords = brief.keywords,
            origin = origin,
            visualStyle = visualStyle,
            features = resolved.items,
            notes = notes,
            desktop = desktop,
        ),
        platformName = if (desktop != null) {
            "桌面端（${desktop.os.ifBlank { "跨平台" }}）"
        } else {
            platformLabel(project.platform)
        },
        platformUiHint = platformUiGuidance(project.platform, project.pageSkill, desktop),
        platformTechHint = platformTechGuidance(project.platform, desktop, notes.tech),
        durationName = durationLabel(project.durationTag),
        durationHint = durationScopeHint(project.durationTag),
        durationPhases = durationPhaseSuggestions(project.durationTag),
        visualStyleId = visualStyle?.id.orEmpty(),
    )
}

