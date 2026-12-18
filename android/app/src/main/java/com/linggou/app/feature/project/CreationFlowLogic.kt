package com.linggou.app.feature.project

import com.linggou.app.core.network.ProjectDetailDto
import kotlinx.serialization.Serializable

internal const val MAX_IDEA_INPUT_CHARS = 400
internal const val MAX_PROJECT_NAME_CHARS = 24
internal const val MAX_PROJECT_DESC_CHARS = 280
internal const val MAX_PLAN_NOTE_CHARS = 400
internal const val MAX_FEATURE_ITEM_LENGTH = 50
internal const val MIN_FEATURE_ITEM_LENGTH = 2
internal const val MAX_EXTRACTED_FEATURES = 12

@Serializable
internal data class IdeaDraft(
    val idea: String = "",
    val customName: String = "",
    val platform: String = "ANDROID",
    val imported: PlanNotes = PlanNotes(),
) {
    val hasContent: Boolean
        get() = idea.isNotBlank() || customName.isNotBlank() || imported.hasImportedText()
}

internal data class ParsedIdeaInput(
    val projectName: String,
    val description: String,
    val notes: PlanNotes,
    val extractedFeatures: List<String>,
)

internal enum class CreationNextAction {
    EDIT_FEATURES,
    FILL_GAPS,
    OPEN_VISUAL_DESIGN,
    EXPORT_AGENT_PACK,
}

internal data class CreationProgressState(
    val projectName: String,
    val features: List<String>,
    val featureSource: AgentPackFeatureSource,
    val gaps: List<InterviewGap>,
    val moodboardCount: Int,
    val hasLayoutTemplate: Boolean,
    val visualStyleName: String? = null,
    val nextAction: CreationNextAction,
    val nextStepTitle: String,
    val nextStepActionLabel: String,
    val statusSummary: String,
)

internal sealed interface IdeaValidationResult {
    data object Valid : IdeaValidationResult
    data class Invalid(val message: String) : IdeaValidationResult
}

internal data class DirectIdeaCreationOutcome(
    val shouldClearDraft: Boolean,
    val shouldNavigateImmediately: Boolean,
    val message: String,
)

internal sealed interface FeatureEditResult {
    data class Success(val items: List<String>) : FeatureEditResult
    data class Invalid(val message: String) : FeatureEditResult
}

private val LIST_ITEM_PREFIX_RE = Regex("""^(?:[-*•·▪▫◦]|(?:\d{1,2}|[一二三四五六七八九十])[.、)）]|\[[ xX]\]|[（(]\d{1,2}[)）])\s*""")
private val FEATURE_SECTION_PREFIX_RE = Regex("""^(?:首版功能|核心功能|主要功能|功能清单|功能列表|功能|支持功能|features?)\s*[：:　]\s*""", RegexOption.IGNORE_CASE)
private val FEATURE_VERB_WRAPPER_RE = Regex("""^(?:可|可以|能够|支持|提供|包含|包括|实现|具备|用户可|用户可以|用户能)\s*""")
private val PROJECT_NAME_LEAD_IN_RE = Regex(
    """^(?:我想做一个|我要做一个|想做一个|要做一个|打算做一个|准备做一个|计划做一个|帮我做一个|做一个关于|做一个|做个|我想做|我要做|想做|要做|开发一个|设计一个|打造一个|构建一个|一款|一个)\s*""",
)
private val NARRATIVE_INTRO_RE = Regex(
    """^(?:我想|我要|我打算|我准备|想做|要做|做一个|做个|开发一个|设计一个|打造一个|面向|针对|因为|由于|目前|现在|为了|希望|计划做|打算做|准备做|项目背景|背景|痛点|简介|描述|场景)""",
)
private val NARRATIVE_CLAUSE_HINT_RE = Regex("""因为|由于|平时|总是|希望能|我觉得|大家平时|改善.*气氛|提升.*效率|体验更好""")
private val NAME_CLAUSE_SPLIT_RE = Regex("""[。！？!?；;，,\n\r]+""")
private val CLAUSE_BREAK_RE = Regex("""[\n\r;；。！？!?]+""")
private val COMMA_BREAK_RE = Regex("""[,，]+""")
private val WHITESPACE_RE = Regex("""\s+""")
private val TRAILING_PUNCT_RE = Regex("""[：:，,。、\-—~·!！?？;；]+$""")
private val PLACEHOLDER_RE = Regex(
    """^(无|暂无|待定|未知|未定|随便|随意|都行|都可以|默认|正常|不知道|还没想好|暂定|略|无所谓|tbd|todo|none|n/a|na|anything|whatever|something|stuff|things?)$""",
    RegexOption.IGNORE_CASE,
)
private val VAGUE_FEATURE_RE = Regex(
    """等等|之类|什么的|(?<![高相平中初优同])等[。！!？?]?$|优化体验|提升体验|改善体验|\b(etc\.?|and more|and so on|tbd|todo|(improve|optimize)\s+(the\s+)?(user\s+)?(experience|ux))\b""",
    RegexOption.IGNORE_CASE,
)
private val CONCRETE_FEATURE_ACTION_RE = Regex(
    """点击|点按|按下|长按|滑动|输入|填写|发布|录入|登记|借阅|选择|切换|显示|展示|保存|提交|创建|新建|添加|新增|编辑|修改|删除|移除|搜索|筛选|过滤|排序|导出|导入|上传|下载|同步|分享|发送|支付|下单|退款|登录|注册|审核|审批|点赞|收藏|评论|打卡|提醒|计算|生成|扫描|扫码|播放|暂停|复制|拖拽|跳转|打开|关闭|记录|查看|浏览|回顾|统计|汇总|分析|查询|预览|计时|\b(tap|click|press|swipe|input|enter|type|select|toggle|switch|show|display|save|store|submit|create|add|edit|update|delete|remove|search|filter|sort|export|import|upload|download|sync|share|send|pay|checkout|refund|login|sign\s?in|sign\s?up|register|approve|reject|like|comment|scan|play|pause|copy|drag|open|close|notify|calculate|generate|record|track|view|list|browse|review|summary|summarize|stats|statistics|analyze|query|preview)\b""",
    RegexOption.IGNORE_CASE,
)

internal fun clipUtf16Safe(text: String, maxChars: Int): String {
    if (maxChars <= 0 || text.isEmpty()) return ""
    if (text.length <= maxChars) return text
    var end = maxChars
    if (end > 0 && text[end - 1].isHighSurrogate()) {
        end--
    }
    return text.substring(0, end)
}

internal fun draftScopeKey(offlineMode: Boolean, baseUrl: String, userId: Int): String {
    if (offlineMode) return "offline"
    val normalized = baseUrl.trim().trimEnd('/').lowercase()
    val safeHash = normalized.fold(0L) { acc, ch -> acc * 131L + ch.code.toLong() }.toULong().toString(16)
    return "online_${safeHash}_$userId"
}

internal fun extractSafeProjectName(ideaText: String, customName: String = ""): String {
    val explicit = cleanSingleLine(customName)
    if (explicit.isNotEmpty()) {
        return clipUtf16Safe(explicit, MAX_PROJECT_NAME_CHARS)
    }

    val firstLine = ideaText.replace("\r\n", "\n").replace('\r', '\n')
        .lines()
        .map { cleanSingleLine(it).replaceFirst(LIST_ITEM_PREFIX_RE, "").trim() }
        .firstOrNull { it.isNotEmpty() }
        .orEmpty()
    if (firstLine.isEmpty()) return "未命名作品"

    var candidate = firstLine
        .replaceFirst(FEATURE_SECTION_PREFIX_RE, "")
        .trim()
    repeat(2) {
        val stripped = candidate.replaceFirst(PROJECT_NAME_LEAD_IN_RE, "").trim()
        if (stripped.length >= 2) {
            candidate = stripped
        }
    }
    val firstClause = candidate.split(NAME_CLAUSE_SPLIT_RE)
        .map { it.trim().replace(TRAILING_PUNCT_RE, "").trim() }
        .firstOrNull { it.isNotEmpty() }
        .orEmpty()

    val cleaned = firstClause.replace(Regex("""^[《「【"'(\[]+|[》」】"')\]：:，,。、]+$"""), "").trim()
    val hasWordChar = cleaned.any { it.isLetterOrDigit() }
    if (!hasWordChar || cleaned.length < 2) return "未命名作品"
    return clipUtf16Safe(cleaned, MAX_PROJECT_NAME_CHARS)
}

internal fun extractInitialFeatures(ideaText: String): List<String> {
    val normalized = ideaText.replace("\r\n", "\n").replace('\r', '\n').trim()
    if (normalized.isEmpty()) return emptyList()

    val nonBlankLines = normalized.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (nonBlankLines.isEmpty()) return emptyList()

    val rawCandidates = mutableListOf<String>()
    if (nonBlankLines.size >= 2) {
        nonBlankLines.forEach { rawLine ->
            val strippedPrefix = rawLine
                .replaceFirst(LIST_ITEM_PREFIX_RE, "")
                .replaceFirst(FEATURE_SECTION_PREFIX_RE, "")
                .trim()
            if (strippedPrefix.isEmpty()) return@forEach
            val subClauses = strippedPrefix.split(Regex("""[;；]+"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (subClauses.size >= 2) {
                rawCandidates += subClauses
            } else {
                rawCandidates += strippedPrefix
            }
        }
    } else {
        val single = nonBlankLines.first()
            .replaceFirst(LIST_ITEM_PREFIX_RE, "")
            .replaceFirst(FEATURE_SECTION_PREFIX_RE, "")
            .trim()
        if (single.isEmpty()) return emptyList()

        val sentenceParts = single.split(CLAUSE_BREAK_RE)
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (sentenceParts.size == 1 && single.length <= MAX_FEATURE_ITEM_LENGTH && !COMMA_BREAK_RE.containsMatchIn(single)) {
            rawCandidates += single
        } else {
            sentenceParts.forEach { sentence ->
                val commaParts = sentence.split(COMMA_BREAK_RE)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                if (commaParts.size >= 2) {
                    rawCandidates += commaParts
                } else {
                    rawCandidates += sentence
                }
            }
        }
    }

    val result = mutableListOf<String>()
    val seen = mutableSetOf<String>()
    var totalChars = 0

    for (raw in rawCandidates) {
        val candidate = normalizeExtractedFeature(raw) ?: continue
        val key = candidate.lowercase()
        if (key in seen) continue
        val nextTotal = if (result.isEmpty()) candidate.length else totalChars + 1 + candidate.length
        if (nextTotal > MAX_PLAN_NOTE_CHARS) break
        seen += key
        result += candidate
        totalChars = nextTotal
        if (result.size >= MAX_EXTRACTED_FEATURES) break
    }
    return result
}

private fun normalizeExtractedFeature(raw: String): String? {
    var text = cleanSingleLine(raw)
        .replaceFirst(LIST_ITEM_PREFIX_RE, "")
        .replace(TRAILING_PUNCT_RE, "")
        .trim()
    if (text.isEmpty()) return null
    if (NARRATIVE_INTRO_RE.containsMatchIn(text)) return null
    if (NARRATIVE_CLAUSE_HINT_RE.containsMatchIn(text)) return null
    if (Regex("""[。！？!?]""").containsMatchIn(text)) return null

    text = text.replaceFirst(FEATURE_VERB_WRAPPER_RE, "").trim()
    if (text.length < 3 || text.length > MAX_FEATURE_ITEM_LENGTH) return null
    if (PLACEHOLDER_RE.matches(text)) return null
    if (VAGUE_FEATURE_RE.containsMatchIn(text)) return null
    if (!CONCRETE_FEATURE_ACTION_RE.containsMatchIn(text)) return null
    return text
}

internal fun validateIdeaInput(ideaText: String): IdeaValidationResult {
    if (ideaText.trim().isEmpty()) {
        return IdeaValidationResult.Invalid("请先写下想做的产品或核心功能")
    }
    if (ideaText.length > MAX_IDEA_INPUT_CHARS) {
        return IdeaValidationResult.Invalid(
            "产品描述超出 $MAX_IDEA_INPUT_CHARS 字上限（当前 ${ideaText.length} 字），请精简后再开始规划",
        )
    }
    return IdeaValidationResult.Valid
}

internal fun resolveDirectIdeaCreationOutcome(
    projectName: String,
    notesSaved: Boolean,
): DirectIdeaCreationOutcome {
    val safeName = projectName.trim().ifEmpty { "未命名作品" }
    return if (notesSaved) {
        DirectIdeaCreationOutcome(
            shouldClearDraft = true,
            shouldNavigateImmediately = true,
            message = "已创建「$safeName」",
        )
    } else {
        DirectIdeaCreationOutcome(
            shouldClearDraft = false,
            shouldNavigateImmediately = false,
            message = "作品「$safeName」已创建，但规划草稿未能写入；原想法草稿已保留，可重试写入或前往「作品」页手动补充。",
        )
    }
}

internal fun applyUpdatedFeaturesToNotes(notes: PlanNotes, items: List<String>): PlanNotes =
    notes.copy(features = serializeFeatures(items))

internal fun parseIdeaInput(ideaText: String, customName: String = ""): ParsedIdeaInput {
    val normalizedBody = ideaText.replace("\r\n", "\n").replace('\r', '\n').trim()
    val name = extractSafeProjectName(normalizedBody, customName)
    val features = extractInitialFeatures(normalizedBody)
    val background = clipUtf16Safe(normalizedBody, MAX_PLAN_NOTE_CHARS)
    val description = clipUtf16Safe(normalizedBody, MAX_PROJECT_DESC_CHARS)
    val notes = PlanNotes(
        background = background,
        features = serializeFeatures(features),
    )
    return ParsedIdeaInput(
        projectName = name,
        description = description,
        notes = notes,
        extractedFeatures = features,
    )
}

internal fun cleanFeatureCandidate(rawText: String): String =
    cleanSingleLine(rawText).replaceFirst(LIST_ITEM_PREFIX_RE, "").trim()

internal fun serializeFeatures(items: List<String>): String =
    items.map(::cleanFeatureCandidate).filter { it.isNotEmpty() }.joinToString("\n")

internal fun hasFeatureChanges(initial: List<String>, current: List<String>): Boolean =
    initial.map(::cleanFeatureCandidate) != current.map(::cleanFeatureCandidate)

internal fun addFeatureItem(items: List<String>, rawText: String): FeatureEditResult {
    val cleaned = cleanFeatureCandidate(rawText)
    validateFeatureText(cleaned, items, replacingIndex = null)?.let { return FeatureEditResult.Invalid(it) }
    val next = items + cleaned
    if (serializeFeatures(next).length > MAX_PLAN_NOTE_CHARS) {
        return FeatureEditResult.Invalid("功能列表总字数不能超过 $MAX_PLAN_NOTE_CHARS 字")
    }
    return FeatureEditResult.Success(next)
}

internal fun renameFeatureItem(items: List<String>, index: Int, rawText: String): FeatureEditResult {
    if (index !in items.indices) return FeatureEditResult.Invalid("未找到要修改的功能项")
    val cleaned = cleanFeatureCandidate(rawText)
    validateFeatureText(cleaned, items, replacingIndex = index)?.let { return FeatureEditResult.Invalid(it) }
    val next = items.mapIndexed { idx, old -> if (idx == index) cleaned else old }
    if (serializeFeatures(next).length > MAX_PLAN_NOTE_CHARS) {
        return FeatureEditResult.Invalid("功能列表总字数不能超过 $MAX_PLAN_NOTE_CHARS 字")
    }
    return FeatureEditResult.Success(next)
}

internal fun removeFeatureItem(items: List<String>, index: Int): List<String> {
    if (index !in items.indices) return items
    return items.filterIndexed { idx, _ -> idx != index }
}

internal fun moveFeatureItem(items: List<String>, fromIndex: Int, toIndex: Int): List<String> {
    if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) return items
    val mutable = items.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    return mutable.toList()
}

private fun validateFeatureText(
    cleaned: String,
    existing: List<String>,
    replacingIndex: Int?,
): String? {
    if (cleaned.isEmpty()) return "请输入功能名称"
    if (cleaned.length < MIN_FEATURE_ITEM_LENGTH) return "功能名称至少 $MIN_FEATURE_ITEM_LENGTH 个字"
    if (cleaned.length > MAX_FEATURE_ITEM_LENGTH) return "单条功能不超过 $MAX_FEATURE_ITEM_LENGTH 字"
    val duplicated = existing.withIndex().any { (idx, item) ->
        idx != replacingIndex && cleanFeatureCandidate(item).equals(cleaned, ignoreCase = true)
    }
    if (duplicated) return "已存在相同名称的功能"
    return null
}

internal fun collectInterviewGaps(
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    notes: PlanNotes,
): List<InterviewGap> {
    val gaps = mutableListOf<InterviewGap>()
    val skipped = mutableSetOf<String>()
    repeat(interviewFields.size) {
        val gap = nextInterviewGap(project, origin, notes, skipped) ?: return gaps
        gaps += gap
        skipped += gap.field
    }
    return gaps
}

internal fun gapFieldDisplayName(field: String): String = when (field) {
    "audience" -> "目标用户"
    "features" -> "首版功能"
    "flow" -> "核心流程"
    "tech" -> "技术约束"
    "acceptance" -> "验收标准"
    else -> field
}

internal fun buildCreationProgress(
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    notes: PlanNotes,
): CreationProgressState {
    val ctx = resolveAgentPackPlanContext(project, origin, notes)
    val gaps = collectInterviewGaps(project, origin, notes)
    val firstGap = gaps.firstOrNull()
    val moodboardCount = project.moodboard.size
    val hasLayout = project.layoutTemplate != null
    val selectedVisualStyle = findVisualStyle(notes.visualStyleId)
    val hasDesignDirection = selectedVisualStyle != null || moodboardCount > 0

    val (nextAction, nextStepTitle, nextStepActionLabel) = when {
        firstGap?.field == "features" -> Triple(
            CreationNextAction.EDIT_FEATURES,
            if (ctx.features.isEmpty()) "梳理首版功能" else "细化首版功能描述",
            "编辑功能",
        )

        firstGap != null -> Triple(
            CreationNextAction.FILL_GAPS,
            "补充${gapFieldDisplayName(firstGap.field)}",
            "立即补充",
        )

        !hasDesignDirection -> Triple(
            CreationNextAction.OPEN_VISUAL_DESIGN,
            "预览并确定界面设计",
            "预览设计",
        )

        else -> Triple(
            CreationNextAction.EXPORT_AGENT_PACK,
            "生成可直接交给编程 Agent 的开发包",
            "导出开发包",
        )
    }

    val readinessText = if (gaps.isEmpty()) "需求已明确" else "${gaps.size} 项待补充"
    val designText = when {
        selectedVisualStyle != null -> selectedVisualStyle.name
        moodboardCount > 0 -> "$moodboardCount 张参考"
        else -> "待选设计"
    }
    val statusSummary = "${ctx.features.size} 项功能 · $readinessText · $designText"

    return CreationProgressState(
        projectName = ctx.projectName,
        features = ctx.features,
        featureSource = ctx.featureSource,
        gaps = gaps,
        moodboardCount = moodboardCount,
        hasLayoutTemplate = hasLayout,
        visualStyleName = selectedVisualStyle?.name,
        nextAction = nextAction,
        nextStepTitle = nextStepTitle,
        nextStepActionLabel = nextStepActionLabel,
        statusSummary = statusSummary,
    )
}

private fun cleanSingleLine(raw: String): String =
    raw.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ')
        .replace(WHITESPACE_RE, " ")
        .trim()
