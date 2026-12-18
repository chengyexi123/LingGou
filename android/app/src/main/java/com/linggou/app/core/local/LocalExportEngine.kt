package com.linggou.app.core.local

import com.linggou.app.core.network.ExportResponseDto
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.ProjectTaskDto
import com.linggou.app.feature.project.agentWorkInfo
import com.linggou.app.feature.project.workBriefText

object LocalExportEngine {
    private fun taskCode(index: Int): String = "T" + index.toString().padStart(2, '0')

    private val secretPattern = Regex("(?i)(api[_-]?key|secret|password|access[_-]?token|bearer)\\s*[:=]\\s*\\S+")
    private val copyEnvPattern = Regex("(?i)\\b(cp|copy|copy-item)\\b.*\\.env\\b")

    /** 仅保留人类可读内容，剔除任何 LGWORK1 元数据行、复制 .env 指令与疑似密钥赋值。 */
    private fun sanitizeAgentText(text: String?): String {
        if (text.isNullOrBlank()) return ""
        return text.lines()
            .map { it.trimEnd() }
            .filterNot { line ->
                val trimmed = line.trim()
                trimmed.contains("LGWORK1") || copyEnvPattern.containsMatchIn(trimmed)
            }
            .map { line -> secretPattern.replace(line, "[已省略敏感信息]") }
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    private fun buildAgentsMarkdown(project: ProjectDetailDto): String {
        val isSoloAgents = project.collabMode == "SOLO_AGENTS"
        val orderedTasks = project.tasks
            .filter { !isSoloAgents || it.assigneeType == "AGENT" }
            .sortedWith(
                compareBy<ProjectTaskDto> { it.sortOrder }.thenBy { it.id },
            )
        val codeByTaskId = orderedTasks.mapIndexed { idx, task -> task.id to taskCode(idx + 1) }.toMap()
        val infoByTask = orderedTasks.associateWith { agentWorkInfo(it) }
        val codeByKey = LinkedHashMap<String, String>()
        orderedTasks.forEach { task ->
            val code = codeByTaskId.getValue(task.id)
            infoByTask[task]?.key?.takeIf { it.isNotBlank() }?.let { key -> codeByKey.putIfAbsent(key, code) }
        }
        val roles = (if (isSoloAgents) {
            emptyList()
        } else {
            project.agentRoles.map { it.trim() }
        } + orderedTasks.map { it.assigneeLabel.trim() })
            .filter { it.isNotEmpty() }
            .distinct()
            .ifEmpty { listOf("Agent") }
        val roleLines = roles.joinToString("\n") { role ->
            val assigned = orderedTasks
                .filter { it.assigneeLabel.trim() == role }
                .map { codeByTaskId.getValue(it.id) }
            if (assigned.isEmpty()) {
                "- **$role**：暂无分配任务"
            } else {
                "- **$role**：负责 ${assigned.joinToString("、")}"
            }
        }
        val taskSections = orderedTasks.mapIndexed { idx, task ->
            val code = taskCode(idx + 1)
            val info = infoByTask[task]
            val status = if (task.isDone) "已完成" else "待办"
            val depCodes = buildList {
                info?.dependencies?.forEach { depKey -> add(codeByKey[depKey] ?: depKey) }
                task.dependsOnTaskId?.let { depId -> codeByTaskId[depId]?.let { add(it) } }
            }.distinct()
            val depsText = depCodes.joinToString("、").ifBlank { "无" }
            val humanBrief = sanitizeAgentText(workBriefText(task)).ifBlank {
                sanitizeAgentText(info?.instruction.orEmpty())
            }
            val briefBlock = if (humanBrief.isNotBlank()) {
                "\n" + humanBrief.lines().joinToString("\n") { "  > $it" }
            } else {
                ""
            }
            val metaLines = buildList {
                info?.features?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }?.let { features ->
                    add("- 覆盖功能：${features.joinToString("、") { sanitizeAgentText(it) }}")
                }
                info?.scope?.takeIf { it.isNotBlank() }?.let { add("- 负责范围：${sanitizeAgentText(it)}") }
                info?.acceptance?.takeIf { it.isNotBlank() }?.let { add("- 验收标准：${sanitizeAgentText(it)}") }
            }.joinToString("\n").let { if (it.isBlank()) "" else "\n$it" }
            buildString {
                append("### $code · ${task.title}\n")
                append("- 状态：$status · 角色：`${task.assigneeLabel.ifBlank { "Agent" }}` · 优先级：`${task.priority}`\n")
                append("- 前置依赖：$depsText\n")
                if (metaLines.isNotBlank()) append(metaLines).append("\n")
                append("- 执行要求：$briefBlock")
            }
        }.joinToString("\n\n").ifBlank { "暂无任务。" }
        val modeText = if (isSoloAgents) "单人多 Agent 协作" else "真人小组协作"
        return buildString {
            append("# AGENTS.md — ${project.name} 多 Agent 协作手册\n\n")
            append("> 由「灵构 (LingGou)」根据项目真实任务与 Agent 元数据离线生成\n")
            append("> 协作模式：$modeText · 目标平台：${project.platform} · 工期：${project.durationTag}\n\n")
            append("## 1. 项目简介\n\n")
            append("${project.description.ifBlank { "暂无项目简介" }}\n\n")
            append("## 2. 角色与分工\n\n")
            append("$roleLines\n\n")
            append("## 3. 任务队列与执行说明\n\n")
            append("$taskSections")
        }
    }

    fun generate(project: ProjectDetailDto, type: String): ExportResponseDto {
        val palette = when {
            project.palette.size >= 4 -> project.palette.take(4)
            project.moodboard.firstOrNull()?.palette?.size?.let { it >= 4 } == true ->
                project.moodboard.first().palette.take(4)
            else -> listOf("#2ED39A", "#0E1013", "#F3F5F8", "#20242C")
        }
        val (accent, bg, ink, surfaceAlt) = palette
        val paletteSource = project.paletteName ?: "暗夜曜石 · 默认"
        val layoutText = project.layoutTemplate?.let { "${it.name} (${it.structureCode})" } ?: "默认双层卡片流"
        val layoutComponents = project.layoutTemplate?.recommendedComponents?.joinToString(" · ").orEmpty()

        return when (type) {
            "color_kt" -> ExportResponseDto(
                type = type,
                filename = "Color.kt",
                content = """
                    |package com.linggou.app.ui.theme
                    |
                    |import androidx.compose.ui.graphics.Color
                    |
                    |// Generated offline by 灵构 (LingGou) for: ${project.name}
                    |// 配色灵感来源: $paletteSource
                    |// 布局骨架: $layoutText
                    |val BrandAccent = Color(0xFF${accent.removePrefix("#")})
                    |val CanvasBackground = Color(0xFF${bg.removePrefix("#")})
                    |val PrimaryInk = Color(0xFF${ink.removePrefix("#")})
                    |val RecessedTile = Color(0xFF${surfaceAlt.removePrefix("#")})
                    |val CardSurface = Color(0xEB171A20)
                    |val TitaniumSecondary = Color(0xFF969CA8)
                """.trimMargin(),
            )

            "css" -> ExportResponseDto(
                type = type,
                filename = "tokens.css",
                content = """
                    |/* Generated offline by 灵构 (LingGou) for: ${project.name}
                    | * 配色灵感来源: $paletteSource
                    | * 布局骨架: $layoutText
                    | */
                    |:root {
                    |  --lg-accent: $accent;
                    |  --lg-bg: $bg;
                    |  --lg-ink: $ink;
                    |  --lg-tile: $surfaceAlt;
                    |  --lg-card: rgba(23, 26, 32, 0.92);
                    |  --lg-muted: #969CA8;
                    |  --lg-radius-card: 26px;
                    |  --lg-radius-tile: 12px;
                    |}
                """.trimMargin(),
            )

            "design_md" -> {
                val explicitPalette = when {
                    project.palette.size >= 4 -> project.palette.take(4)
                    project.moodboard.firstOrNull()?.palette?.size?.let { it >= 4 } == true ->
                        project.moodboard.first().palette.take(4)
                    else -> emptyList()
                }
                val moodboardLines = project.moodboard.mapIndexed { idx, m ->
                    "${idx + 1}. **${m.title}** (${m.techStack}) — ${m.note.ifBlank { "核心参考" }}"
                }
                ExportResponseDto(
                    type = type,
                    filename = "DESIGN.md",
                    content = buildDesignMarkdown(
                        projectName = project.name,
                        platform = project.platform,
                        pageSkill = project.pageSkill,
                        palette = explicitPalette,
                        paletteName = project.paletteName,
                        layoutName = project.layoutTemplate?.name,
                        layoutStructureCode = project.layoutTemplate?.structureCode,
                        layoutComponents = project.layoutTemplate?.recommendedComponents.orEmpty(),
                        moodboardLines = moodboardLines,
                    ),
                )
            }

            "skill_md" -> {
                val skillSlug = project.pageSkill?.slug ?: "linggou-${project.platform.lowercase()}-ui"
                val skillName = project.pageSkill?.name ?: "${project.name} 专属页面规范"
                val skillRules = project.pageSkill?.rules?.takeIf { it.isNotEmpty() } ?: listOf(
                    "每个视口只允许 1 个视觉主角与 1 个高对比主行动按钮",
                    "严格遵循同心圆角公式与明确留白层级",
                )
                val antiPatterns = project.pageSkill?.antiPatterns?.takeIf { it.isNotEmpty() } ?: listOf(
                    "禁止使用廉价彩虹渐变与重阴影嵌套",
                    "禁止硬编码与底色冲突的文字颜色",
                )
                val refs = if (project.moodboard.isNotEmpty()) {
                    project.moodboard.joinToString("\n") { "- **${it.title}** (${it.techStack})" }
                } else {
                    "- 暂未添加情绪板参考"
                }
                ExportResponseDto(
                    type = type,
                    filename = "SKILL.md",
                    content = """
                        |---
                        |name: $skillSlug
                        |description: Compiled UI & layout page skill for "${project.name}" (${project.platform}). Load before implementing or reviewing any frontend/mobile screen.
                        |---
                        |
                        |# $skillName — ${project.name}
                        |
                        |> 由「灵构 (LingGou)」手机端离线编译生成 · 目标平台：${project.platform}
                        |> 推荐放置路径：`.agents/skills/$skillSlug/SKILL.md` 或 `.claude/skills/$skillSlug/SKILL.md`
                        |
                        |## 1. 绑定设计输入
                        |- **页面 Skill 基底**：$skillName${project.pageSkill?.let { " (${it.sourceRef})" }.orEmpty()}
                        |- **配色来源**：$paletteSource（Accent `$accent` / Canvas `$bg` / Ink `$ink` / Tile `$surfaceAlt`）
                        |- **布局骨架**：$layoutText${if (layoutComponents.isNotBlank()) "（组件：$layoutComponents）" else ""}
                        |
                        |## 2. 强制执行规范 (Must Follow)
                        |${skillRules.joinToString("\n") { "- $it" }}
                        |
                        |## 3. 严禁踩坑红线 (Anti-Patterns)
                        |${antiPatterns.joinToString("\n") { "- $it" }}
                        |
                        |## 4. 情绪板视觉锚点
                        |$refs
                    """.trimMargin(),
                )
            }

            "agents_md" -> ExportResponseDto(
                type = type,
                filename = "AGENTS.md",
                content = buildAgentsMarkdown(project),
            )

            else -> {
                val teamTasks = project.tasks.filter { it.assigneeType == "HUMAN" }.ifEmpty { project.tasks }
                val doneCount = teamTasks.count { it.isDone }
                val pct = if (teamTasks.isEmpty()) 0 else (doneCount * 100 / teamTasks.size)
                ExportResponseDto(
                    type = "readme_md",
                    filename = "README.md",
                    content = """
                        |# ${project.name}
                        |
                        |${project.description.ifBlank { "基于灵构离线工作流规划的学生课程项目。" }}
                        |
                        |- **目标平台**：${project.platform}
                        |- **当前进度**：$doneCount/${teamTasks.size} ($pct%)
                        |- **协作编号**：`${project.inviteCode}`
                        |- **成员**：${project.members.joinToString("、") { it.nickname }}
                        |
                        |## 视觉参考情绪板
                        |
                        |${project.moodboard.joinToString("\n") { "- ${it.title} (${it.techStack})" }.ifBlank { "- 暂无" }}
                        |
                        |## 任务分工清单
                        |
                        |${teamTasks.joinToString("\n") { "- [${if (it.isDone) "x" else " "}] ${it.title} (@${it.assigneeLabel})" }.ifBlank { "- 暂无" }}
                    """.trimMargin(),
                )
            }
        }
    }

    internal fun buildDesignMarkdown(
        projectName: String,
        platform: String,
        pageSkill: PageSkillDto?,
        palette: List<String>,
        paletteName: String?,
        layoutName: String?,
        layoutStructureCode: String?,
        layoutComponents: List<String> = emptyList(),
        moodboardLines: List<String> = emptyList(),
    ): String {
        val activeSkill = pageSkill ?: DesignSkillCatalog.materialDesign3Skill()
        val isMaterial3 = DesignSkillCatalog.isDefaultDesignSkill(activeSkill)
        val isStringersIos = !activeSkill.isCustom &&
            activeSkill.slug.trim().equals(DesignSkillCatalog.STRINGERS_IOS_SLUG, ignoreCase = true)

        val selectionTag = when {
            pageSkill == null -> "未单独指定，默认采用内置 Material Design 3"
            isMaterial3 -> "当前已选 · 内置默认"
            isStringersIos -> "当前已选 · 内置规范"
            activeSkill.isCustom -> "当前已选 · 自定义 Skill"
            else -> "当前已选 · 预置规范"
        }

        val hasExplicitPalette = palette.size >= 4
        val resolvedPalette = when {
            hasExplicitPalette -> palette.take(4)
            isMaterial3 -> listOf("#6750A4", "#FEF7FF", "#1D1B20", "#F3EDF7")
            else -> listOf("#2ED39A", "#0E1013", "#F3F5F8", "#20242C")
        }
        val (accent, bg, ink, surfaceAlt) = resolvedPalette

        val resolvedPaletteSource = paletteName?.takeIf { it.isNotBlank() } ?: when {
            hasExplicitPalette -> "项目已选色板（优先应用）"
            isMaterial3 -> "Material Design 3 语义色基线（支持动态色与静态回退）"
            isStringersIos -> "Stringers · 暗色液态玻璃基线"
            else -> "${activeSkill.name} · 默认色板"
        }

        val hasExplicitLayout = !layoutName.isNullOrBlank()
        val resolvedLayoutText = if (hasExplicitLayout) {
            val codeSuffix = layoutStructureCode?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            "$layoutName$codeSuffix"
        } else {
            when {
                isMaterial3 -> "Material 3 自适应窗口布局（Compact / Medium / Expanded）"
                isStringersIos -> "悬浮胶囊导航 + 实体暗色高留白卡片流"
                else -> "遵循 ${activeSkill.name} 规范布局"
            }
        }
        val layoutComponentsText = layoutComponents.filter { it.isNotBlank() }.joinToString(" · ")

        val refs = if (moodboardLines.isNotEmpty()) {
            moodboardLines.joinToString("\n")
        } else {
            "- 暂未收藏参考图（当前沿用 **${activeSkill.name}** 设计规范基线）"
        }

        val tokenRows = buildDesignTokenRows(
            isMaterial3 = isMaterial3,
            isStringersIos = isStringersIos,
            accent = accent,
            bg = bg,
            ink = ink,
            surfaceAlt = surfaceAlt,
        )

        val ruleItems = buildList {
            if (hasExplicitLayout) {
                add("**布局优先约定**：页面骨架优先遵循已选「$resolvedLayoutText」，交互与视觉细节按「${activeSkill.name}」执行。")
            }
            val skillRules = activeSkill.rules.filter { it.isNotBlank() }
            if (skillRules.isNotEmpty()) {
                addAll(skillRules)
            } else {
                add("严格遵循「${activeSkill.name}」的色彩、排版与组件状态约束，并优先兼容项目已选色板与布局骨架。")
            }
        }
        val rulesBlock = ruleItems.joinToString("\n") { "- $it" }

        val antiPatternsBlock = activeSkill.antiPatterns
            .filter { it.isNotBlank() }
            .takeIf { it.isNotEmpty() }
            ?.let { items ->
                "\n\n## 4. 避坑红线 (Anti-Patterns)\n\n" + items.joinToString("\n") { "- $it" }
            }
            .orEmpty()

        val sourceRefSuffix = activeSkill.sourceRef.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
        val summaryLine = activeSkill.summary.takeIf { it.isNotBlank() }?.let { "\n\n$it" }.orEmpty()

        return buildString {
            append("# DESIGN.md — $projectName\n\n")
            append("> 由「灵构 (LingGou)」手机端离线生成 · 目标平台：$platform\n")
            append("> **设计规范基线**：${activeSkill.name} (`${activeSkill.slug}` · $selectionTag$sourceRefSuffix)\n")
            append("> **配色灵感来源**：$resolvedPaletteSource\n")
            append("> **选定布局骨架**：$resolvedLayoutText")
            if (layoutComponentsText.isNotBlank()) {
                append("（推荐组件：$layoutComponentsText）")
            }
            append(summaryLine)
            append("\n\n## 1. 色彩体系 (Design Tokens)\n\n")
            append("| 角色 | HEX / Token | 使用约定 |\n")
            append("| :--- | :--- | :--- |\n")
            append(tokenRows)
            append("\n\n## 2. 情绪板参考 UI 案例\n\n")
            append(refs)
            append("\n\n## 3. 设计规范与布局约束 (${activeSkill.name})\n\n")
            append(rulesBlock)
            append(antiPatternsBlock)
        }
    }

    private fun buildDesignTokenRows(
        isMaterial3: Boolean,
        isStringersIos: Boolean,
        accent: String,
        bg: String,
        ink: String,
        surfaceAlt: String,
    ): String = when {
        isMaterial3 -> listOf(
            "| `surface` (画布底色) | `$bg` | 页面主表面，通过 `surfaceContainerLow`~`Highest` 区分层级 |",
            "| `surfaceContainer` (内容容器) | `$surfaceAlt` | 卡片与分组表面（`large` 16dp 圆角 + `outlineVariant` 细边框） |",
            "| `onSurface` (主文字色) | `$ink` | 主标题、正文与核心图标（正文对比度 >= 4.5:1） |",
            "| `primary` (品牌主色) | `$accent` | 主行动按钮与重点高亮，配套 `onPrimary` / `secondaryContainer` |",
            "| `error` / 动态色回退 | `MaterialTheme.colorScheme` | 异常态统一用 `error`/`errorContainer`；Android 12+ 动态色保留静态明暗回退 |",
        )

        isStringersIos -> listOf(
            "| 画布底色 (Background) | `$bg` | 暗色沉浸全屏底色 |",
            "| 实体卡片 (Solid Card) | `$surfaceAlt` | `24–26dp` 大圆角实体深底与细分隔线，正文区不叠加毛玻璃 |",
            "| 悬浮玻璃层 (Floating Glass) | 仅限悬浮导航 / 胶囊控件 | 降低透明度或不支持模糊时回退高不透明度实体深底 + 1dp 细描边 |",
            "| 主文字色 (Ink) | `$ink` | 主标题、核心数字与关键图标 |",
            "| 视觉高光 (Accent) | `$accent` | 唯一突出的主行动按钮与激活态信号 |",
        )

        else -> listOf(
            "| 画布底色 (Background) | `$bg` | 页面主背景底色 |",
            "| 容器表面 (Surface) | `$surfaceAlt` | 内容卡片与分组容器 |",
            "| 主文字色 (Ink) | `$ink` | 主标题、正文与关键图标 |",
            "| 强调色 (Accent) | `$accent` | 主行动按钮、激活态与重点状态提示 |",
        )
    }.joinToString("\n")
}
