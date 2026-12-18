package com.linggou.app.feature.project

internal data class RequirementMerge(
    val draft: IdeaDraft,
    val notices: List<String> = emptyList(),
)

internal fun PlanNotes.hasImportedText(): Boolean =
    background.isNotBlank() || audience.isNotBlank() || flow.isNotBlank() ||
        acceptance.isNotBlank() || tech.isNotBlank() || schedule.isNotBlank() || risk.isNotBlank()

internal fun parseCreationDraft(draft: IdeaDraft): ParsedIdeaInput {
    val parsed = parseIdeaInput(draft.idea, draft.customName)
    val imported = draft.imported
    val mergedFeatures = resolveCreationFeatures(draft, parsed.extractedFeatures)
    val serializedFeatures = serializeFeatures(mergedFeatures)
    val finalFeatures = if (serializedFeatures.isBlank()) emptyList() else serializedFeatures.lines()
    val notes = parsed.notes.copy(
        background = imported.background.trim().ifEmpty { parsed.notes.background },
        audience = imported.audience.trim().ifEmpty { parsed.notes.audience },
        flow = imported.flow.trim().ifEmpty { parsed.notes.flow },
        acceptance = imported.acceptance.trim().ifEmpty { parsed.notes.acceptance },
        tech = imported.tech.trim().ifEmpty { parsed.notes.tech },
        schedule = imported.schedule.trim().ifEmpty { parsed.notes.schedule },
        risk = imported.risk.trim().ifEmpty { parsed.notes.risk },
        features = serializedFeatures,
    )
    return parsed.copy(notes = notes, extractedFeatures = finalFeatures)
}

private data class ManualFeatureEntry(val text: String, val lineIndex: Int)

private fun resolveCreationFeatures(draft: IdeaDraft, manualFeatures: List<String>): List<String> {
    val ideaLines = draft.idea.replace("\r\n", "\n").replace('\r', '\n')
        .lines().map { it.trim() }.filter { it.isNotEmpty() }
    val markerKeys = markerFeatureKeys(draft.imported.features)
    if (markerKeys.isEmpty()) return manualFeatures
    val restoredByLine = mutableMapOf<Int, String>()
    if (markerKeys.isNotEmpty()) {
        ideaLines.forEachIndexed { index, line ->
            val key = ideaLineFeatureKey(line)
            if (key.length >= MIN_FEATURE_ITEM_LENGTH && key in markerKeys) {
                cleanRestoredFeature(line)?.let { restoredByLine[index] = it }
            }
        }
    }

    val lineKeys = ideaLines.map(::ideaLineFeatureKey)
    val lineCompare = ideaLines.map(::normalizeTextForCompare)
    var lastIndex = 0
    val manualEntries = manualFeatures.map { raw ->
        val text = cleanFeatureCandidate(raw)
        val key = normalizeFeatureKey(text)
        val exactIndex = if (key.isNotEmpty()) lineKeys.indexOf(key) else -1
        val fallbackIndex = if (exactIndex >= 0) -1 else {
            val compareKey = normalizeTextForCompare(key)
            if (compareKey.isEmpty()) -1 else lineCompare.indexOfFirst { it.contains(compareKey) }
        }
        val index = when {
            exactIndex >= 0 -> exactIndex
            fallbackIndex >= 0 -> fallbackIndex
            ideaLines.isNotEmpty() -> lastIndex.coerceIn(0, ideaLines.lastIndex)
            else -> -1
        }
        if (index >= 0) lastIndex = index
        ManualFeatureEntry(text, index)
    }

    val ordered = mutableListOf<String>()
    val emitted = BooleanArray(manualEntries.size)
    ideaLines.indices.forEach { index ->
        val manualAtLine = manualEntries.indices.filter { manualEntries[it].lineIndex == index }
        if (manualAtLine.isNotEmpty()) {
            manualAtLine.forEach { i ->
                ordered += manualEntries[i].text
                emitted[i] = true
            }
        } else {
            restoredByLine[index]?.let { ordered += it }
        }
    }
    manualEntries.indices.forEach { i ->
        if (!emitted[i]) ordered += manualEntries[i].text
    }

    val result = mutableListOf<String>()
    val seenKeys = mutableSetOf<String>()
    var totalChars = 0
    for (raw in ordered) {
        if (result.size >= MAX_EXTRACTED_FEATURES) break
        val cleaned = cleanFeatureCandidate(raw).trim()
        if (cleaned.length < MIN_FEATURE_ITEM_LENGTH) continue
        val limited = if (cleaned.length > MAX_FEATURE_ITEM_LENGTH) {
            clipUtf16Safe(cleaned, MAX_FEATURE_ITEM_LENGTH).trim()
        } else {
            cleaned
        }
        if (limited.length < MIN_FEATURE_ITEM_LENGTH) continue
        val key = normalizeFeatureKey(limited)
        if (key.length < MIN_FEATURE_ITEM_LENGTH || key in seenKeys) continue
        val nextTotal = if (result.isEmpty()) limited.length else totalChars + 1 + limited.length
        if (nextTotal > MAX_PLAN_NOTE_CHARS) break
        seenKeys += key
        result += limited
        totalChars = nextTotal
    }
    return result
}

private fun markerFeatureKeys(raw: String): Set<String> =
    raw.replace("\r\n", "\n").replace('\r', '\n').lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { normalizeFeatureKey(cleanImportedFeatureCandidate(it)?.text ?: it) }
        .filter { it.length >= MIN_FEATURE_ITEM_LENGTH }
        .toSet()

private fun ideaLineFeatureKey(line: String): String =
    normalizeFeatureKey(cleanImportedFeatureCandidate(line)?.text ?: line.trim())

private fun cleanRestoredFeature(line: String): String? {
    val candidate = cleanImportedFeatureCandidate(line) ?: return null
    val cleaned = cleanFeatureCandidate(candidate.text).trim()
    if (cleaned.length < MIN_FEATURE_ITEM_LENGTH) return null
    return if (cleaned.length > MAX_FEATURE_ITEM_LENGTH) {
        clipUtf16Safe(cleaned, MAX_FEATURE_ITEM_LENGTH).trim()
    } else {
        cleaned
    }
}

private fun mergeFeatureMarkers(existing: String, added: List<String>): String {
    if (added.isEmpty()) return existing
    val lines = mutableListOf<String>()
    val keys = mutableSetOf<String>()
    fun append(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val cleaned = cleanImportedFeatureCandidate(trimmed)?.text ?: trimmed
        val key = normalizeFeatureKey(cleaned)
        if (key.length < MIN_FEATURE_ITEM_LENGTH || !keys.add(key)) return
        lines += cleaned
    }
    existing.replace("\r\n", "\n").replace('\r', '\n').lines().forEach(::append)
    added.forEach(::append)
    return lines.joinToString("\n")
}

internal fun mergeRequirementDocument(current: IdeaDraft, document: String): RequirementMerge {
    if (document.isBlank()) return RequirementMerge(current, emptyList())
    val parsed = parseRequirementDocument(document)
    if (parsed.isEmpty()) {
        return RequirementMerge(current, listOf("未识别到可导入的需求内容"))
    }

    val notices = parsed.notices.toMutableList()
    val ideaResult = mergeFeaturesIntoIdea(current, parsed, notices)
    var imported = current.imported
    val mergedMarkers = mergeFeatureMarkers(imported.features, ideaResult.addedFeatures)
    if (mergedMarkers != imported.features) {
        imported = imported.copy(features = mergedMarkers)
    }
    val unstructuredAlreadyInIdea = parsed.unstructured.isNotBlank() &&
        isTextAlreadyInIdea(current.idea, parsed.unstructured)
    val backgroundText = parsed.background.ifBlank {
        if (current.idea.isNotBlank() && !unstructuredAlreadyInIdea) parsed.unstructured else ""
    }
    clippedImportValue(current.imported.background, backgroundText, "项目背景", notices)
        ?.let { imported = imported.copy(background = it) }
    clippedImportValue(current.imported.audience, parsed.audience, "目标用户", notices)
        ?.let { imported = imported.copy(audience = it) }
    clippedImportValue(current.imported.flow, parsed.flow, "核心流程", notices)
        ?.let { imported = imported.copy(flow = it) }
    clippedImportValue(current.imported.acceptance, parsed.acceptance, "验收标准", notices)
        ?.let { imported = imported.copy(acceptance = it) }
    clippedImportValue(current.imported.tech, parsed.tech, "技术要求", notices)
        ?.let { imported = imported.copy(tech = it) }
    clippedImportValue(current.imported.schedule, parsed.schedule, "进度安排", notices)
        ?.let { imported = imported.copy(schedule = it) }
    clippedImportValue(current.imported.risk, parsed.risk, "风险分析", notices)
        ?.let { imported = imported.copy(risk = it) }

    val newName = if (current.customName.isBlank() && parsed.name.isNotBlank()) {
        clipUtf16Safe(parsed.name, MAX_PROJECT_NAME_CHARS)
    } else {
        current.customName
    }
    val defaultAndroid = current.platform.equals("ANDROID", ignoreCase = true)
    val isBlankDraft = current.idea.isBlank() && current.customName.isBlank() &&
        !current.imported.hasImportedText()
    val newPlatform = if (parsed.platform.isNotBlank() &&
        (current.platform.isBlank() || (defaultAndroid && isBlankDraft))
    ) {
        parsed.platform
    } else {
        current.platform
    }
    val updated = current.copy(
        idea = ideaResult.idea,
        customName = newName,
        platform = newPlatform,
        imported = imported,
    )
    return if (updated == current) {
        RequirementMerge(current, notices.distinct())
    } else {
        RequirementMerge(updated, notices.distinct())
    }
}

private fun normalizeTextForCompare(text: String): String =
    text.lowercase().filter { it.isLetterOrDigit() }

private fun isTextAlreadyInIdea(idea: String, incoming: String): Boolean {
    val incomingKey = normalizeTextForCompare(incoming)
    if (incomingKey.isEmpty()) return true
    val keyLines = idea.lines().map(::normalizeTextForCompare).filter { it.isNotEmpty() }
    if (incomingKey in keyLines) return true
    if (keyLines.joinToString("") == incomingKey) return true
    return keyLines.any { it.length >= MAX_IDEA_INPUT_CHARS && incomingKey.startsWith(it) }
}

private fun clippedImportValue(
    existing: String,
    incoming: String,
    label: String,
    notices: MutableList<String>,
): String? {
    val trimmed = incoming.trim()
    if (trimmed.isEmpty()) return null
    val clipped = clipUtf16Safe(trimmed, MAX_PLAN_NOTE_CHARS)
    if (existing.isNotBlank()) {
        val existingTrimmed = existing.trim()
        if (existingTrimmed != trimmed && existingTrimmed != clipped) {
            notices += "「$label」已有内容，已保留现有内容"
        }
        return null
    }
    if (clipped.length < trimmed.length) {
        notices += "「$label」超过 $MAX_PLAN_NOTE_CHARS 字，已截取前 $MAX_PLAN_NOTE_CHARS 字，请核对"
    }
    return clipped
}

private data class FeatureMergeResult(
    val idea: String,
    val addedFeatures: List<String>,
)

private fun mergeFeaturesIntoIdea(
    current: IdeaDraft,
    parsed: ParsedDocument,
    notices: MutableList<String>,
): FeatureMergeResult {
    var idea = current.idea
    val existingKeys = featureKeysFromText(current.idea)
    val markedKeys = markerFeatureKeys(current.imported.features)
    val existingFeatureCount = resolveCreationFeatures(
        current,
        extractInitialFeatures(current.idea),
    ).size
    val pending = mutableListOf<String>()
    var overflow = false
    parsed.features.forEach { feature ->
        val key = normalizeFeatureKey(feature)
        if (key.length < 2) return@forEach
        if (key in existingKeys || key in markedKeys) return@forEach
        if (existingFeatureCount + pending.size >= MAX_EXTRACTED_FEATURES) {
            overflow = true
            return@forEach
        }
        existingKeys += key
        pending += feature
    }
    if (overflow) {
        notices += "功能点较多，超出 $MAX_EXTRACTED_FEATURES 项上限的部分未导入，请核对"
    }

    var addedFeatures = emptyList<String>()
    val canUseUnstructured = !parsed.isStructured && parsed.unstructured.isNotBlank()
    if (idea.isBlank()) {
        when {
            pending.isNotEmpty() -> {
                val (text, added) = appendPendingFeatures("", pending)
                idea = text
                addedFeatures = pending.take(added)
                val skipped = pending.size - added
                if (skipped > 0) {
                    notices += "功能点超出 $MAX_IDEA_INPUT_CHARS 字上限，有 $skipped 项未写入首版需求，请手动补充"
                }
            }
            canUseUnstructured -> {
                val raw = parsed.unstructured
                val clipped = clipUtf16Safe(raw, MAX_IDEA_INPUT_CHARS)
                idea = clipped
                if (clipped.length < raw.length) {
                    notices += "文档共 ${raw.length} 字，已截取前 $MAX_IDEA_INPUT_CHARS 字写入首版需求，请核对遗漏内容"
                }
            }
        }
    } else if (pending.isNotEmpty()) {
        val (text, added) = appendPendingFeatures(idea, pending)
        idea = text
        addedFeatures = pending.take(added)
        val skipped = pending.size - added
        if (skipped > 0) {
            notices += "首版需求接近 $MAX_IDEA_INPUT_CHARS 字上限，有 $skipped 项功能未追加，请精简后重试"
        }
    }
    return FeatureMergeResult(idea, addedFeatures)
}

private fun appendPendingFeatures(base: String, pending: List<String>): Pair<String, Int> {
    var text = base
    var added = 0
    for (item in pending) {
        val chunk = if (text.isBlank()) item else "\n$item"
        if (text.length + chunk.length > MAX_IDEA_INPUT_CHARS) break
        text += chunk
        added++
    }
    return text to added
}

private enum class ImportField {
    NAME, PLATFORM, BACKGROUND, AUDIENCE, FEATURES, FLOW,
    ACCEPTANCE, TECH, SCHEDULE, RISK, IGNORE,
}

private data class HeadingMatch(val field: ImportField, val inline: String)

private data class ParsedDocument(
    val name: String = "",
    val platform: String = "",
    val background: String = "",
    val audience: String = "",
    val flow: String = "",
    val acceptance: String = "",
    val tech: String = "",
    val schedule: String = "",
    val risk: String = "",
    val features: List<String> = emptyList(),
    val unstructured: String = "",
    val isStructured: Boolean = false,
    val notices: List<String> = emptyList(),
) {
    fun isEmpty(): Boolean =
        name.isBlank() && platform.isBlank() && background.isBlank() && audience.isBlank() &&
            flow.isBlank() && acceptance.isBlank() && tech.isBlank() && schedule.isBlank() &&
            risk.isBlank() && features.isEmpty() && unstructured.isBlank()
}

private const val MAX_DOCUMENT_PARSE_CHARS = 20_000
private const val SECTION_SUFFIX_CHARS = "分析设计说明概述规划要求方案内容与及和报告"
private val SECTION_KEYWORDS: List<Pair<ImportField, List<String>>> = listOf(
    ImportField.NAME to listOf("项目名称", "作品名称", "课题名称", "应用名称", "系统名称", "项目名", "作品名"),
    ImportField.PLATFORM to listOf(
        "开发平台", "技术平台", "目标平台", "运行平台", "目标系统", "操作系统", "运行系统", "平台",
    ),
    ImportField.BACKGROUND to listOf(
        "项目背景", "选题背景", "需求背景", "开发背景", "设计背景", "项目简介", "项目概述", "研究背景", "背景",
    ),
    ImportField.AUDIENCE to listOf(
        "目标用户", "目标群体", "用户群体", "用户对象", "适用对象", "面向人群", "使用人群",
        "目标人群", "用户定位", "用户分析",
    ),
    ImportField.FEATURES to listOf(
        "首版功能及产品结构树", "产品结构树", "功能结构树", "功能需求", "功能模块", "功能设计",
        "核心功能", "主要功能", "首版功能", "功能清单", "功能列表", "系统功能", "功能说明", "功能点",
    ),
    ImportField.FLOW to listOf(
        "核心流程", "业务流程", "操作流程", "使用流程", "流程设计", "主要流程",
        "交互流程", "用户流程", "系统流程", "流程说明",
    ),
    ImportField.ACCEPTANCE to listOf("验收标准", "验收要求", "验收指标", "测试标准", "功能验收"),
    ImportField.TECH to listOf(
        "技术要求", "技术方案", "技术选型", "技术栈", "技术约束", "技术实现", "技术路线", "技术框架",
        "开发环境", "开发技术", "开发技术栈", "开发语言", "开发工具", "编程语言", "编程环境", "软件环境",
        "运行环境", "实现技术", "语言与框架", "框架与工具", "系统环境",
    ),
    ImportField.SCHEDULE to listOf(
        "进度安排", "进度计划", "时间安排", "计划进度", "开发计划", "项目进度", "实施计划", "工作进度", "里程碑",
    ),
    ImportField.RISK to listOf(
        "风险分析", "风险与对策", "风险及对策", "风险评估", "风险控制", "潜在风险", "风险",
    ),
    ImportField.IGNORE to listOf(
        "目录", "参考文献", "附录", "致谢", "摘要", "非功能需求", "非功能性需求", "原创性声明",
        "诚信声明", "教师评语", "评分标准", "成绩评定",
    ),
)
private val SECTION_KEYWORDS_FLAT: List<Pair<ImportField, String>> =
    SECTION_KEYWORDS.flatMap { (field, words) -> words.map { field to it } }
        .sortedByDescending { it.second.length }

private val TREE_CHARS_RE = Regex("""[├└│─━┣┫┳┻┿╋┠┨┯┷┏┓┗┛┃]+""")
private val ENUM_PREFIX_RE = Regex(
    """^(?:第?[一二三四五六七八九十]+[章节部分]?[、.．:：\s]+|[（(](?:[一二三四五六七八九十]+|\d+)[)）]\s*|[①②③④⑤⑥⑦⑧⑨⑩]\s*|\d+(?:\.\d+)*[、.．)）:：\s]+)\s*""",
)
private val LIST_PREFIX_RE = Regex(
    """^(?:[-*•·▪▫◦①②③④⑤⑥⑦⑧⑨⑩]|\[[ xX]]|(?:\d{1,2}|[一二三四五六七八九十]+)[.、)）]|[（(]\d{1,2}[)）])\s*""",
)
private val FEATURE_ID_PREFIX_RE = Regex(
    """^(?:[Ff]\s*[-_]?\s*\d{1,3}|功能\s*\d{1,3}|模块\s*\d{1,3}|需求\s*\d{1,3})\s*[:：、.\-）)]?\s*""",
)
private val FEATURE_ID_FULL_RE = Regex("""^(?:[Ff]\s*[-_]?\s*\d{1,3}|功能\s*\d{1,3}|模块\s*\d{1,3}|\d{1,2})$""")
private val PAGE_NUMBER_RE = Regex(
    """^(?:[-—–\s]*\d{1,4}[-—–\s]*|第\s*\d+\s*页(?:\s*[/／共]\s*\d+\s*页?)?|\d+\s*[/／]\s*\d+|共\s*\d+\s*页)$""",
)
private val PERSONAL_INFO_RE = Regex(
    """^(?:姓\s*名|学\s*号|班\s*级|专\s*业|学\s*院|系\s*别|指导教师|指导老师|任课教师|课程名称|作者|完成日期|提交日期|日\s*期|成\s*绩|评分)\s*[:：]""",
)
private val TOC_LEADER_RE = Regex("""[.…·]{3,}\s*\d*\s*$""")
private val REFERENCE_ITEM_RE = Regex("""^\[\d{1,3}]\s*""")
private val TABLE_SEPARATOR_CELL_RE = Regex("""^:?-{2,}:?$""")
private val TRAILING_PUNCT_RE = Regex("""[：:，,。、\-—~·!！?？;；.．]+$""")
private val KEY_NOISE_CHAR_RE = Regex("""[^\p{L}\p{N}]+""")
private val PLACEHOLDER_RE = Regex(
    """^(无|暂无|待定|未知|未定|随便|随意|都行|都可以|默认|正常|不知道|还没想好|暂定|略|无所谓|tbd|todo|none|n/a|na)$""",
    RegexOption.IGNORE_CASE,
)
private val VAGUE_FEATURE_RE = Regex(
    """等等|之类|什么的|(?<![高相平中初优同])等[。！!？?]?$|\betc\.?|\band so on\b""",
    RegexOption.IGNORE_CASE,
)
private val REPORT_TITLE_WORDS = listOf("任务书", "课程设计", "设计报告", "实验报告", "说明书", "参考文献", "目录", "摘要", "学院", "大学")
private val TABLE_HEADER_WORDS = setOf(
    "序号", "功能名称", "功能点", "功能模块", "功能描述", "模块名称", "模块", "说明", "描述",
    "备注", "优先级", "是否实现", "子功能", "功能项", "需求项", "任务", "功能", "项目",
)
private val KEY_STRIP_PREFIXES = listOf(
    "用户可以", "用户能够", "用户可", "用户能", "用户", "支持", "可以", "能够", "实现", "提供",
    "具备", "包含", "包括", "允许", "方便", "便于", "用于", "功能", "模块", "需求", "可",
)

private fun normalizeFeatureKey(raw: String): String {
    var text = raw.lowercase().replace(KEY_NOISE_CHAR_RE, "")
    repeat(3) {
        val before = text
        val matched = KEY_STRIP_PREFIXES.firstOrNull { text.startsWith(it) && text.length > it.length }
        if (matched != null) text = text.substring(matched.length)
        if (text == before) return@repeat
    }
    return text
}

private fun featureKeysFromText(text: String): MutableSet<String> {
    val keys = mutableSetOf<String>()
    text.lines().forEach { line ->
        val lineCleaned = cleanImportedFeatureCandidate(line)?.text ?: line
        val lineKey = normalizeFeatureKey(lineCleaned)
        if (lineKey.isNotEmpty()) keys += lineKey
        line.split(Regex("""[,，;；。、!！?？]+""")).forEach { part ->
            val cleaned = cleanImportedFeatureCandidate(part)?.text ?: part
            val key = normalizeFeatureKey(cleaned)
            if (key.isNotEmpty()) keys += key
        }
    }
    return keys
}

private class ParseAccumulator {
    var current: ImportField? = null
    var hasStructuredSection = false
    var featureTruncated = false
    val sectionLines = mutableMapOf<ImportField, MutableList<String>>()
    val freeLines = mutableListOf<String>()
    val features = mutableListOf<String>()
    val featureKeys = mutableSetOf<String>()

    fun addSectionLine(field: ImportField, value: String) {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return
        sectionLines.getOrPut(field) { mutableListOf() } += trimmed
    }

    fun addFeature(raw: String) {
        val candidate = cleanImportedFeatureCandidate(raw) ?: return
        if (candidate.truncated) featureTruncated = true
        val key = normalizeFeatureKey(candidate.text)
        if (key.length < 2 || key in featureKeys) return
        featureKeys += key
        features += candidate.text
    }

    fun addFeatureLine(rawLine: String) {
        val cleaned = rawLine.replace(TREE_CHARS_RE, " ").trim()
        if (cleaned.isEmpty()) return
        cleaned.split(Regex("""[;；]+""")).forEach { part ->
            if (part.isNotBlank()) addFeature(part)
        }
    }

    fun addFeatureCells(cells: List<String>) {
        val cleanedCells = cells.map { it.trim() }
            .filter { it.isNotEmpty() && !isTableSeparatorCell(it) }
        if (cleanedCells.isEmpty()) return
        val first = cleanedCells.first()
        if (first in TABLE_HEADER_WORDS) return
        val idLike = FEATURE_ID_FULL_RE.matches(first) || first.all { it.isDigit() }
        val start = if (idLike && cleanedCells.size > 1) 1 else 0
        val source = cleanedCells.drop(start).firstOrNull { it !in TABLE_HEADER_WORDS } ?: return
        addFeature(source)
    }
}

private data class CleanFeature(val text: String, val truncated: Boolean)

private fun cleanImportedFeatureCandidate(raw: String): CleanFeature? {
    var text = raw.replace(TREE_CHARS_RE, " ")
        .replace("**", "").replace("__", "").replace("`", "").trim()
    repeat(2) {
        val before = text
        text = text.replaceFirst(LIST_PREFIX_RE, "").trim()
        text = text.replaceFirst(FEATURE_ID_PREFIX_RE, "").trim()
        if (text == before) return@repeat
    }
    if (text.isEmpty()) return null
    val colonIndex = text.indexOfFirst { it == '：' || it == ':' }
    if (colonIndex >= 2) {
        val head = text.substring(0, colonIndex).trim()
        if (head.length in 2..MAX_FEATURE_ITEM_LENGTH && head !in TABLE_HEADER_WORDS) text = head
    }
    text = text.replace(TRAILING_PUNCT_RE, "").trim()
    if (text.isEmpty() || Regex("""[。！？!?]""").containsMatchIn(text)) return null
    var truncated = false
    if (text.length > MAX_FEATURE_ITEM_LENGTH) {
        text = clipUtf16Safe(text, MAX_FEATURE_ITEM_LENGTH).trim()
        truncated = true
    }
    if (!isValidFeatureText(text)) return null
    return CleanFeature(text, truncated)
}

private fun isValidFeatureText(text: String): Boolean {
    if (text.length < 2 || text in TABLE_HEADER_WORDS) return false
    if (text.all { it.isDigit() || it in ".-_、 " }) return false
    if (PLACEHOLDER_RE.matches(text)) return false
    if (VAGUE_FEATURE_RE.containsMatchIn(text)) return false
    if (isNoiseLine(text)) return false
    if (matchSectionKeyword(text) != null) return false
    return true
}

private fun parseRequirementDocument(document: String): ParsedDocument {
    val notices = mutableListOf<String>()
    val normalized = document.replace("\r\n", "\n").replace('\r', '\n').replace("\uFEFF", "").trim()
    val body = if (normalized.length > MAX_DOCUMENT_PARSE_CHARS) {
        notices += "文档较长，仅解析前 $MAX_DOCUMENT_PARSE_CHARS 字，请分段导入并核对"
        clipUtf16Safe(normalized, MAX_DOCUMENT_PARSE_CHARS)
    } else {
        normalized
    }
    val acc = ParseAccumulator()
    body.split('\n').forEach { processDocumentLine(acc, it) }
    if (acc.featureTruncated) {
        notices += "部分功能点超过 $MAX_FEATURE_ITEM_LENGTH 字，已截取，请核对"
    }
    val sectionText: (ImportField) -> String = { field ->
        dedupeSectionLines(acc.sectionLines[field].orEmpty())
    }
    val name = cleanProjectName(sectionText(ImportField.NAME))
        .ifBlank { extractTitleFromFreeLines(acc.freeLines) }
    val rawPlatform = sectionText(ImportField.PLATFORM)
    val platform = normalizePlatform(rawPlatform)
    val rawTech = sectionText(ImportField.TECH)
    val tech = if (platform == "DESKTOP") combineDesktopTech(rawPlatform, rawTech) else rawTech
    val unstructured = if (acc.hasStructuredSection) {
        ""
    } else {
        acc.freeLines.joinToString("\n") { it.replace(Regex("""^#{1,6}\s*"""), "").trim() }.trim()
    }
    if (!acc.hasStructuredSection && acc.freeLines.size > 1) {
        acc.freeLines.forEach { acc.addFeatureLine(it) }
    }
    val features = acc.features.toList()
    val finalUnstructured = if (!acc.hasStructuredSection && features.isNotEmpty()) "" else unstructured
    return ParsedDocument(
        name = name,
        platform = platform,
        background = sectionText(ImportField.BACKGROUND),
        audience = sectionText(ImportField.AUDIENCE),
        flow = sectionText(ImportField.FLOW),
        acceptance = sectionText(ImportField.ACCEPTANCE),
        tech = tech,
        schedule = sectionText(ImportField.SCHEDULE),
        risk = sectionText(ImportField.RISK),
        features = features,
        unstructured = finalUnstructured,
        isStructured = acc.hasStructuredSection,
        notices = notices,
    )
}

private fun dedupeSectionLines(lines: List<String>): String {
    val seen = mutableSetOf<String>()
    val kept = mutableListOf<String>()
    for (line in lines) {
        val key = normalizeTextForCompare(line)
        if (key.isEmpty()) continue
        if (seen.add(key)) kept += line
    }
    return kept.joinToString("\n").trim()
}

private fun processDocumentLine(acc: ParseAccumulator, rawLine: String) {
    val line = rawLine.trim()
    if (line.isEmpty() || isNoiseLine(line)) return
    val cells = splitTableRow(line)
    if (cells.isNotEmpty() && cells.all { it.isEmpty() || isTableSeparatorCell(it) }) return
    val heading = detectHeading(line, cells)
    if (heading != null) {
        acc.current = heading.field
        if (heading.field != ImportField.IGNORE) {
            acc.hasStructuredSection = true
            if (heading.inline.isNotBlank()) {
                if (heading.field == ImportField.FEATURES) {
                    acc.addFeatureLine(heading.inline)
                } else {
                    acc.addSectionLine(heading.field, heading.inline)
                }
            }
        }
        return
    }
    val field = acc.current
    if (field == ImportField.IGNORE) return
    if (field == null) {
        if (!isNoiseLine(line)) acc.freeLines += line
        return
    }
    if (field == ImportField.FEATURES) {
        if (cells.isNotEmpty()) acc.addFeatureCells(cells) else acc.addFeatureLine(line)
    } else {
        val value = if (cells.isNotEmpty()) {
            cells.filter { it.isNotEmpty() && !isTableSeparatorCell(it) }.joinToString(" ")
        } else {
            line
        }
        acc.addSectionLine(field, value)
    }
}

private fun detectHeading(rawLine: String, cells: List<String>): HeadingMatch? {
    if (cells.isNotEmpty()) {
        val first = stripDecorations(cells.first())
        val match = matchSectionKeyword(first) ?: return null
        val valueCells = cells.drop(1).map { it.trim() }
            .filter { it.isNotEmpty() && !isTableSeparatorCell(it) }
        if (match.first == ImportField.FEATURES && valueCells.isNotEmpty() && valueCells.first() in TABLE_HEADER_WORDS) {
            return HeadingMatch(ImportField.FEATURES, "")
        }
        val inline = if (match.first == ImportField.FEATURES) {
            valueCells.joinToString("；")
        } else {
            valueCells.joinToString(" ")
        }
        return HeadingMatch(match.first, inline)
    }
    val cleaned = stripDecorations(rawLine)
    if (cleaned.isEmpty()) return null
    val match = matchSectionKeyword(cleaned) ?: return null
    return HeadingMatch(match.first, match.second)
}

private fun stripDecorations(raw: String): String {
    var text = raw.replace(TREE_CHARS_RE, " ").trim()
    text = text.replace(Regex("""^#{1,6}\s*"""), "")
    text = text.trim('*', '_', ' ', '\t', '　')
    text = text.replace("【", "").replace("】", "").replace("「", "").replace("」", "").trim()
    text = text.replaceFirst(ENUM_PREFIX_RE, "").trim()
    return text
}

private fun matchSectionKeyword(text: String): Pair<ImportField, String>? {
    val normalized = text.trim()
    if (normalized.isEmpty()) return null
    for ((field, keyword) in SECTION_KEYWORDS_FLAT) {
        if (!normalized.startsWith(keyword)) continue
        val rest = normalized.substring(keyword.length)
        val inline: String? = when {
            rest.isEmpty() -> ""
            rest.first() in "：:" -> rest.drop(1).trim()
            rest.first().isWhitespace() -> rest.trim()
            rest.length <= 6 && rest.all { it in SECTION_SUFFIX_CHARS } -> ""
            else -> null
        }
        if (inline != null) return field to inline
    }
    return null
}

private fun splitTableRow(line: String): List<String> {
    val trimmed = line.trim()
    return when {
        '\t' in trimmed -> trimmed.split('\t').map { it.trim() }
        trimmed.startsWith("|") && trimmed.count { it == '|' } >= 2 -> {
            trimmed.trim('|').split('|').map { it.trim() }
        }
        else -> emptyList()
    }
}

private fun isTableSeparatorCell(cell: String): Boolean = TABLE_SEPARATOR_CELL_RE.matches(cell.trim())

private fun isNoiseLine(line: String): Boolean {
    val text = line.trim()
    if (text.isEmpty()) return true
    if (PAGE_NUMBER_RE.matches(text)) return true
    if (PERSONAL_INFO_RE.containsMatchIn(text)) return true
    if (TOC_LEADER_RE.containsMatchIn(text)) return true
    if (REFERENCE_ITEM_RE.containsMatchIn(text)) return true
    return false
}

private fun cleanProjectName(raw: String): String {
    val firstLine = raw.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
    if (firstLine.isEmpty()) return ""
    var text = firstLine.replace(TREE_CHARS_RE, " ")
        .replace("《", "").replace("》", "")
        .replace(Regex("""^[\s：:]+|[\s：:]+$"""), "")
        .trim()
    if (text.length < 2 || isNoiseLine(text) || matchSectionKeyword(text) != null) return ""
    text = clipUtf16Safe(text, MAX_PROJECT_NAME_CHARS).trim()
    return if (text.length >= 2) text else ""
}

private fun extractTitleFromFreeLines(lines: List<String>): String {
    for (raw in lines.take(8)) {
        val trimmed = raw.trim()
        val looksLikeTitle = trimmed.startsWith("#") || trimmed.contains("《")
        if (!looksLikeTitle) continue
        val cleaned = stripDecorations(trimmed)
        if (cleaned.length < 2) continue
        if (REPORT_TITLE_WORDS.any { cleaned.contains(it) }) continue
        val inner = Regex("""《([^》]{2,24})》""").find(cleaned)?.groupValues?.get(1) ?: cleaned
        if (inner.length !in 2..MAX_PROJECT_NAME_CHARS) continue
        if (isNoiseLine(inner) || matchSectionKeyword(inner) != null) continue
        return cleanProjectName(inner)
    }
    return ""
}

private val JAVA_PLATFORM_RE = Regex("""(?<![a-z])java(?!script)""")
private val DESKTOP_PLATFORM_RE = Regex(
    """桌面|desktop|javafx|wpf|winforms|windows\s+forms|winui|avalonia|pyside|pyqt|electron|tauri|swiftui|""" +
        """(?<![a-z])gtk|(?<![a-z])mfc|(?<![a-z])win32|qt\s+for\s+python|compose\s+desktop|""" +
        """windows\s*(?:桌面|客户端|client|应用|程序|软件)|macos?\s*(?:桌面|客户端|应用|程序)|linux\s*(?:桌面|客户端|应用|程序)|""" +
        """(?:pc|电脑)\s*(?:桌面|客户端)""",
    RegexOption.IGNORE_CASE,
)
private val BROWSER_PLATFORM_RE = Regex("""浏览器|browser""", RegexOption.IGNORE_CASE)
private val WEB_PLATFORM_RE = Regex("""web|网页|网站|h5|前端|javascript|html""", RegexOption.IGNORE_CASE)
private val BARE_DESKTOP_OS_RE = Regex(
    """windows(?!phone|mobile)|win10|win11|win7|windows系统|macos|osx|macosx|(?<![a-z])mac(?![a-z])|linux|ubuntu|deepin|pc端|电脑端""",
    RegexOption.IGNORE_CASE,
)

private fun normalizePlatform(raw: String): String {
    val text = raw.lowercase()
    if (text.isBlank()) return ""
    val compact = text.replace(Regex("""\s+"""), "")
    return when {
        "android" in text || "安卓" in text -> "ANDROID"
        DESKTOP_PLATFORM_RE.containsMatchIn(text) -> "DESKTOP"
        JAVA_PLATFORM_RE.containsMatchIn(text) -> "JAVA"
        BROWSER_PLATFORM_RE.containsMatchIn(compact) || WEB_PLATFORM_RE.containsMatchIn(compact) -> "WEB"
        BARE_DESKTOP_OS_RE.containsMatchIn(compact) -> "DESKTOP"
        else -> ""
    }
}

/**
 * 桌面端的“系统原文 + 技术原文”统一落到 PlanNotes.tech：
 * 平台/系统原文置前，技术要求正文在后；若正文已包含同一原文则不重复追加。
 */
private fun combineDesktopTech(platformRaw: String, tech: String): String {
    val systemText = platformRaw.trim()
    val techText = tech.trim()
    if (systemText.isEmpty()) return techText
    if (techText.isEmpty()) return systemText
    val systemKey = normalizeTextForCompare(systemText)
    val techKey = normalizeTextForCompare(techText)
    if (systemKey.isNotEmpty() && techKey.contains(systemKey)) return techText
    if (techKey.length >= 4 && systemKey.contains(techKey)) return systemText
    return "$systemText\n$techText"
}
