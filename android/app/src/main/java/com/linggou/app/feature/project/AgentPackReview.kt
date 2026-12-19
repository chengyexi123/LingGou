package com.linggou.app.feature.project

import com.linggou.app.core.network.PACK_REVIEW_FIELD
import com.linggou.app.core.network.PlanAssistRequest
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.parseDynamicDraft

internal enum class PackReviewCategory {
    PACK_INTEGRITY,
    CONTRADICTION,
    PLAN_GAP,
}

internal data class PackReviewFinding(
    val code: String,
    val category: PackReviewCategory,
    val title: String,
    val detail: String,
)

internal data class AgentPackReviewReport(
    val featureCount: Int,
    val visualStyleLabel: String,
    val hasVisualPreset: Boolean,
    val findings: List<PackReviewFinding>,
) {
    val gapCount: Int get() = findings.size
}

private val CORE_PACK_FILES = listOf(
    "AGENTS.md",
    "CLAUDE.md",
    "PRD.md",
    "DESIGN.md",
    "ARCHITECTURE.md",
    "DATABASE.md",
    "API.md",
    "TASKS.md",
    "ACCEPTANCE.md",
)

private val TRACEABLE_PACK_FILES = listOf(
    "PRD.md",
    "TASKS.md",
    "ACCEPTANCE.md",
)

private val FEATURE_TABLE_PACK_FILES = listOf(
    "PRD.md",
    "API.md",
    "DATABASE.md",
    "ACCEPTANCE.md",
)

private val FEATURE_TABLE_ID_RE = Regex("""^[Ff](\d{1,3})$""")
private val FEATURE_TABLE_MARKER_RE = Regex("""[*`~]+|__""")
private val FEATURE_TABLE_BACKSLASH_ESCAPE_RE = Regex("""\\([\\`*_{}\[\]()#+\-.!|~>])""")
private val FEATURE_TABLE_WS_RE = Regex("""[\s\u00A0\u3000]+""")

private data class PackMarkdownTable(
    val header: List<String>,
    val rows: List<List<String>>,
)

private val VISUAL_DESIGN_PACK_FILES = listOf(
    PATH_DESIGN_TOKENS,
    PATH_DESIGN_PAGES,
    PATH_DESIGN_UI_REVIEW,
    PATH_DESIGN_PREVIEW_SVG,
)

private val REVIEW_CONTROL_RE = Regex("""[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]""")
private val REVIEW_MD_LINK_RE = Regex("""\[([^\]\n]+)]\(https?://[^)\s]+\)""", RegexOption.IGNORE_CASE)
private val REVIEW_URL_RE = Regex("""(?:https?://\S+|www\.\S+)""", RegexOption.IGNORE_CASE)
private val REVIEW_PATH_RE = Regex(
    """(?:file://\S+|[A-Za-z]:\\[^\s"'`]+|(?<![A-Za-z0-9])/(?:data|storage|sdcard|Users|home|etc|var|tmp|opt|mnt)/[^\s"'`]+)""",
    RegexOption.IGNORE_CASE,
)
private val REVIEW_SECRET_RE = Regex(
    """(?i)\b(?:sk-[A-Za-z0-9_-]{8,}|ghp_[A-Za-z0-9]{10,}|AIza[0-9A-Za-z_-]{10,}|Bearer\s+[A-Za-z0-9._-]{8,})\b""",
)
private val REVIEW_WS_RE = Regex("""\s+""")

private val NEGATED_OFFLINE_RE = Regex(
    """(?:(?:不|不要|并非|不是|不再|不做|不限|不限于|不局限|不局限于|避免|拒绝)\s*(?:仅|纯|只做|只支持|完全|限于|局限于)?\s*(?:单机|离线|本地|纯单机|纯离线|纯本地|单机离线|本地单机)|(?i)\b(?:not|no\s+longer|never)\s+(?:offline[- ]only|local[- ]only|standalone\s+offline)\b)""",
)

private val STRICT_OFFLINE_RE = Regex(
    """(?:仅单机|纯单机|只做单机|单机版|单机离线|本地单机|仅离线|纯离线|只支持离线|完全离线|全离线|纯本地|仅本地|仅限本地|完全本地|仅存(?:在|于)?本机|仅保存(?:在|于)?本机|只在本地|无需联网|不需要联网|不用联网|不联网|不依赖网络|无网络|无需后端|不需要后端|不用后端|无后端|无服务器|不接后端|不上云|不走云端|无云端|无需同步|不需要同步|不用同步|不做同步|不支持同步|不提供同步|不跨设备|(?<![a-z])(?:offline[- ]only|local[- ]only|standalone\s+offline|no\s+(?:backend|server|cloud|network|sync)|without\s+(?:backend|server|cloud|network|sync))(?![a-z]))""",
    RegexOption.IGNORE_CASE,
)

private val EXTRA_NEGATION_CLAUSE_RE = Regex(
    """(?:(?:暂|先|首版|目前)?(?:不需要|无需|无须|不用|不必|不要|不做|不支持|不提供|不实现|不开启|不接入|不启用|不包含|不含|不涉及|禁止|禁用|取消|去掉|拒绝|未支持|未提供|未启用)\s*(?:提供|实现|支持|接入|启用|开启|做|使用)?|不(?=(?:联网|同步|实时|跨设备|跨端|多端|云端|协作|协同))|无(?=(?:后端|服务器|云端|网络|联网|同步|协作|协同))|非(?=(?:实时|联网|在线|多人|云端))|(?i)\b(?:do\s+not|don't|does\s+not|doesn't|without|no|never|not\s+(?:need|require|support|provide|implement|include|sync))\b)[^,，;；。！？!?\n\r（）()【】\[\]]*?(?=(?:[,，;；。！？!?\n\r（）()【】\[\]]|但|但是|不过|却|同时|而是|而要|\b(?:but|however|while|yet|whereas)\b|$))""",
    RegexOption.IGNORE_CASE,
)

private val POSITIVE_REMOTE_SYNC_RE = Regex(
    """(?:跨设备[^\n,，;；。！？!?]{0,6}(?:实时)?同步|跨端[^\n,，;；。！？!?]{0,6}同步|多端[^\n,，;；。！？!?]{0,6}(?:实时)?同步|多设备[^\n,，;；。！？!?]{0,6}(?:实时)?同步|云端[^\n,，;；。！？!?]{0,6}(?:实时)?同步|实时[^\n,，;；。！？!?]{0,6}同步|双向同步|自动同步|同步到云端|同步至云端|数据同步|多端实时|多人实时|实时协作|实时协同|在线协同|云端协作|多端共享|(?<![a-z])(?:real[- ]?time\s+sync\w*|cross[- ]?device\s+sync\w*|multi[- ]?device\s+sync\w*|cloud\s+sync\w*|sync\w*\s+across\s+devices|real[- ]?time\s+collaborat\w*)(?![a-z]))""",
    RegexOption.IGNORE_CASE,
)

internal fun reviewAgentPack(
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    notes: PlanNotes,
    files: Map<String, String>,
): AgentPackReviewReport {
    val ctx = resolveAgentPackPlanContext(project, origin, notes)
    val featureTitles = resolveNormalizedFeatures(ctx)
    val expectedFeatureIds = featureTitles.indices.map { idx ->
        "F${(idx + 1).toString().padStart(2, '0')}"
    }
    val visualStyle = findVisualStyle(notes.visualStyleId)
    val dynamicDesign = if (visualStyle != null) {
        resolveDynamicPackDesign(
            project = project,
            features = ctx.features,
            notes = notes,
            keywords = origin?.keywords.orEmpty().ifBlank { ctx.briefKeywords },
        )
    } else {
        null
    }
    val findings = mutableListOf<PackReviewFinding>()

    checkCoreFiles(files)?.let { findings += it }
    checkFeatureTraceability(expectedFeatureIds, featureTitles, files)?.let { findings += it }
    if (visualStyle != null) {
        findings += checkVisualDesignFiles(visualStyle, expectedFeatureIds, files, dynamicDesign)
    }
    checkOfflineSyncContradiction(ctx, notes, featureTitles)?.let { findings += it }

    val interviewGaps = collectInterviewGaps(project, origin, notes)
    interviewGaps.forEach { gap ->
        findings += PackReviewFinding(
            code = "GAP_${gap.field.uppercase()}",
            category = PackReviewCategory.PLAN_GAP,
            title = "可补充：${gapFieldDisplayName(gap.field)}",
            detail = gap.question,
        )
    }

    return AgentPackReviewReport(
        featureCount = featureTitles.size,
        visualStyleLabel = visualStyle?.name ?: "默认方案",
        hasVisualPreset = visualStyle != null,
        findings = findings.toList(),
    )
}

internal fun buildPackReviewRequest(
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    notes: PlanNotes,
    report: AgentPackReviewReport,
    allowAi: Boolean,
): PlanAssistRequest {
    val ctx = resolveAgentPackPlanContext(project, origin, notes)
    val features = resolveNormalizedFeatures(ctx)
        .asSequence()
        .map { sanitizeRemoteSegment(it, 50) }
        .filter(String::isNotEmpty)
        .take(6)
        .toList()

    val summaryParts = buildList {
        sanitizeRemoteSegment(notes.flow, 72).takeIf { it.isNotEmpty() }?.let { add("流程：$it") }
        sanitizeRemoteSegment(notes.tech, 72).takeIf { it.isNotEmpty() }?.let { add("技术：$it") }
        sanitizeRemoteSegment(notes.acceptance, 72).takeIf { it.isNotEmpty() }?.let { add("验收：$it") }
        add("风格：${sanitizeRemoteSegment(report.visualStyleLabel, 24).ifEmpty { "默认方案" }}")
    }

    val findingSummary = report.findings
        .asSequence()
        .map { sanitizeRemoteSegment(it.title, 28) }
        .filter(String::isNotEmpty)
        .distinct()
        .take(4)
        .joinToString("；")

    return PlanAssistRequest(
        field = PACK_REVIEW_FIELD,
        name = sanitizeRemoteSegment(ctx.projectName, 60).ifEmpty { "未命名项目" },
        summary = summaryParts.joinToString("；").take(260),
        platform = sanitizeRemoteSegment(project.platform, 32),
        durationTag = sanitizeRemoteSegment(project.durationTag, 32),
        features = features,
        alternatives = emptyList(),
        current = findingSummary.take(180),
        variant = 0,
        allowAi = allowAi,
    )
}

private fun resolveNormalizedFeatures(ctx: AgentPackPlanContext): List<String> =
    ctx.features
        .map { sanitizeInlineForReview(it) }
        .filter(String::isNotBlank)
        .distinct()

private fun checkCoreFiles(files: Map<String, String>): PackReviewFinding? {
    val missing = CORE_PACK_FILES.filter { path -> files[path].isNullOrBlank() }
    if (missing.isEmpty()) return null
    val shown = missing.take(4).joinToString("、")
    val suffix = if (missing.size > 4) " 等 ${missing.size} 个文件" else ""
    return PackReviewFinding(
        code = "MISSING_CORE_FILES",
        category = PackReviewCategory.PACK_INTEGRITY,
        title = "核心交付文件缺失",
        detail = "开发包缺少或为空：$shown$suffix。",
    )
}

private fun checkFeatureTraceability(
    expectedIds: List<String>,
    featureTitles: List<String>,
    files: Map<String, String>,
): PackReviewFinding? {
    if (expectedIds.isEmpty()) {
        return PackReviewFinding(
            code = "MISSING_FEATURES",
            category = PackReviewCategory.PACK_INTEGRITY,
            title = "未确认首版功能",
            detail = "规划书中还没有可执行的首版功能条目。",
        )
    }

    val missingByDoc = TRACEABLE_PACK_FILES.mapNotNull { docPath ->
        val content = files[docPath]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val missingIds = expectedIds.filterNot { id -> containsFeatureId(content, id) }
        if (missingIds.isEmpty()) null else "$docPath 缺少 ${missingIds.joinToString("、")}"
    }
    val tableIssues = collectFeatureTableIssues(expectedIds, featureTitles, files)
    if (missingByDoc.isEmpty() && tableIssues.isEmpty()) return null

    return PackReviewFinding(
        code = "MISSING_FEATURE_IDS",
        category = PackReviewCategory.PACK_INTEGRITY,
        title = "功能编号未完全对齐",
        detail = "${(missingByDoc + tableIssues).joinToString("；")}。",
    )
}

private fun collectFeatureTableIssues(
    expectedIds: List<String>,
    expectedTitles: List<String>,
    files: Map<String, String>,
): List<String> {
    val docs = FEATURE_TABLE_PACK_FILES.mapNotNull { path ->
        val content = files[path]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val table = parsePackMarkdownTables(content)
            .filter(::isFeatureTableHeader)
            .maxByOrNull(::featureTableScore)
        path to table
    }
    if (docs.none { it.second != null }) return emptyList()

    val issues = mutableListOf<String>()
    docs.forEach { (docPath, table) ->
        if (table == null) {
            issues += "$docPath 缺少功能清单表格行（${expectedIds.joinToString("、")}）"
            return@forEach
        }
        val rowsById = LinkedHashMap<String, MutableList<String>>()
        table.rows.forEach { cells ->
            val id = normalizeFeatureTableId(cells.firstOrNull().orEmpty()) ?: return@forEach
            rowsById.getOrPut(id) { mutableListOf() }.add(cells.getOrNull(1).orEmpty())
        }
        val expectedIdSet = expectedIds.toSet()
        expectedIds.forEachIndexed { index, id ->
            val rows = rowsById[id].orEmpty()
            if (rows.isEmpty()) {
                issues += "$docPath 缺少功能表格行 $id"
                return@forEachIndexed
            }
            if (rows.size > 1) {
                issues += "$docPath 的 $id 存在重复功能表格行"
            }
            val expectedTitle = canonicalFeatureTitle(expectedTitles.getOrElse(index) { "" })
            if (rows.any { rowTitle -> canonicalFeatureTitle(rowTitle) != expectedTitle }) {
                issues += "$docPath 的 $id 功能名称与首版清单不一致"
            }
        }
        rowsById.keys.filterNot { it in expectedIdSet }.forEach { extraId ->
            issues += "$docPath 多出首版清单外的功能表格行 $extraId"
        }
    }
    return issues
}

private fun parsePackMarkdownTables(content: String): List<PackMarkdownTable> {
    val lines = content.lines()
    val tables = mutableListOf<PackMarkdownTable>()
    var inFence = false
    var lineIndex = 0
    while (lineIndex < lines.size) {
        val trimmed = lines[lineIndex].trimStart()
        if (trimmed.startsWith(">")) {
            lineIndex++
            continue
        }
        if (isPackFenceLine(trimmed)) {
            inFence = !inFence
            lineIndex++
            continue
        }
        if (inFence || !trimmed.startsWith("|")) {
            lineIndex++
            continue
        }
        val separatorIndex = lineIndex + 1
        if (separatorIndex >= lines.size) break
        val separatorTrimmed = lines[separatorIndex].trimStart()
        if (separatorTrimmed.startsWith(">") || isPackFenceLine(separatorTrimmed) || !separatorTrimmed.startsWith("|")) {
            lineIndex++
            continue
        }
        val headerCells = splitPackTableRow(trimmed)
        val separatorCells = splitPackTableRow(separatorTrimmed)
        if (headerCells == null || separatorCells == null || !isPackTableSeparator(separatorCells)) {
            lineIndex++
            continue
        }
        val rows = mutableListOf<List<String>>()
        var rowIndex = separatorIndex + 1
        while (rowIndex < lines.size) {
            val rowTrimmed = lines[rowIndex].trimStart()
            if (rowTrimmed.startsWith(">") || isPackFenceLine(rowTrimmed) || !rowTrimmed.startsWith("|")) break
            val cells = splitPackTableRow(rowTrimmed) ?: break
            if (!isPackTableSeparator(cells)) rows += cells
            rowIndex++
        }
        tables += PackMarkdownTable(headerCells, rows)
        lineIndex = rowIndex
    }
    return tables
}

private fun isPackFenceLine(trimmed: String): Boolean =
    trimmed.startsWith("```") || trimmed.startsWith("~~~")

private fun splitPackTableRow(line: String): List<String>? {
    val trimmed = line.trim()
    if (!trimmed.startsWith("|")) return null
    val cells = mutableListOf<String>()
    val current = StringBuilder()
    var backslashRun = 0
    var index = 1
    while (index < trimmed.length) {
        val ch = trimmed[index]
        if (ch == '\\') {
            current.append(ch)
            backslashRun++
        } else if (ch == '|') {
            if (backslashRun == 0) {
                cells += current.toString()
                current.setLength(0)
            } else {
                current.append(ch)
            }
            backslashRun = 0
        } else {
            current.append(ch)
            backslashRun = 0
        }
        index++
    }
    val tail = current.toString()
    if (tail.isNotBlank() || cells.isEmpty()) cells += tail
    return cells
}

private fun isPackTableSeparator(cells: List<String>): Boolean =
    cells.isNotEmpty() && cells.all { cell ->
        val trimmed = cell.trim()
        trimmed.isNotEmpty() && trimmed.any { it == '-' } && trimmed.all { it == '-' || it == ':' }
    }

private fun isFeatureTableHeader(table: PackMarkdownTable): Boolean {
    if (table.header.size < 2) return false
    val idHeader = normalizeHeaderCell(table.header[0])
    val titleHeader = normalizeHeaderCell(table.header[1])
    val idMatches = idHeader.contains("编号") || idHeader.contains("id")
    val titleMatches = titleHeader.contains("功能名称") ||
        titleHeader.contains("功能名") ||
        titleHeader.contains("功能标题") ||
        titleHeader == "名称" ||
        titleHeader == "标题" ||
        titleHeader == "功能" ||
        titleHeader == "name" ||
        titleHeader == "title" ||
        titleHeader.contains("feature")
    return idMatches && titleMatches
}

private fun featureTableScore(table: PackMarkdownTable): Int {
    val idHeader = normalizeHeaderCell(table.header[0])
    val titleHeader = normalizeHeaderCell(table.header[1])
    val featureRows = table.rows.count { cells ->
        normalizeFeatureTableId(cells.firstOrNull().orEmpty()) != null
    }
    var score = featureRows * 10
    if (idHeader.contains("功能编号")) score += 100
    if (titleHeader.contains("功能名称")) score += 100
    return score
}

private fun normalizeHeaderCell(raw: String): String =
    decodePackTableCell(raw)
        .replace(FEATURE_TABLE_MARKER_RE, "")
        .replace(FEATURE_TABLE_WS_RE, "")
        .lowercase()

private fun normalizeFeatureTableId(raw: String): String? {
    val cleaned = decodePackTableCell(raw)
        .replace(FEATURE_TABLE_MARKER_RE, "")
        .replace(FEATURE_TABLE_WS_RE, "")
    val match = FEATURE_TABLE_ID_RE.matchEntire(cleaned) ?: return null
    val number = match.groupValues[1].toIntOrNull() ?: return null
    return "F" + number.toString().padStart(2, '0')
}

private fun decodePackTableCell(raw: String): String =
    raw.replace("\\|", "|").trim()

private fun canonicalFeatureTitle(raw: String): String {
    var text = raw.replace("\r\n", "\n").replace('\r', '\n')
    text = REVIEW_MD_LINK_RE.replace(text) { match -> match.groupValues[1] }
    text = REVIEW_URL_RE.replace(text, "[链接已省略]")
    text = text.replace("\\|", "|")
    text = FEATURE_TABLE_BACKSLASH_ESCAPE_RE.replace(text) { match -> match.groupValues[1] }
    text = FEATURE_TABLE_MARKER_RE.replace(text, "")
    return FEATURE_TABLE_WS_RE.replace(text, " ").trim()
}

private fun checkVisualDesignFiles(
    visualStyle: VisualStylePreset,
    expectedIds: List<String>,
    files: Map<String, String>,
    dynamicDesign: DynamicPackDesign? = null,
): List<PackReviewFinding> {
    val findings = mutableListOf<PackReviewFinding>()
    val requiredDesignFiles = if (dynamicDesign != null) {
        dynamicPackDesignPaths(dynamicDesign.draft.pages.size)
    } else {
        VISUAL_DESIGN_PACK_FILES
    }
    val missingDesignFiles = requiredDesignFiles.filter { path -> files[path].isNullOrBlank() }
    if (missingDesignFiles.isNotEmpty()) {
        val modeLabel = if (dynamicDesign != null) "动态设计稿" else "视觉方案"
        findings += PackReviewFinding(
            code = "MISSING_DESIGN_FILES",
            category = PackReviewCategory.PACK_INTEGRITY,
            title = "视觉设计文件不完整",
            detail = "已选${modeLabel}「${visualStyle.name}」，但缺少 ${missingDesignFiles.joinToString("、")}。",
        )
    }

    val designDocChecks = listOf(PATH_DESIGN_PAGES, PATH_DESIGN_UI_REVIEW).mapNotNull { docPath ->
        val content = files[docPath]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val missingIds = expectedIds.filterNot { id -> containsFeatureId(content, id) }
        if (missingIds.isEmpty()) null else "$docPath 缺少 ${missingIds.joinToString("、")}"
    }
    if (designDocChecks.isNotEmpty()) {
        findings += PackReviewFinding(
            code = "MISSING_DESIGN_FEATURE_IDS",
            category = PackReviewCategory.PACK_INTEGRITY,
            title = "视觉文档功能编号不全",
            detail = "${designDocChecks.joinToString("；")}。",
        )
    }

    val assetIssues = mutableListOf<String>()
    val tokensContent = files[PATH_DESIGN_TOKENS]
    if (!tokensContent.isNullOrBlank()) {
        val validTokens = tokensContent.contains("{") &&
            tokensContent.contains("}") &&
            tokensContent.contains(visualStyle.id)
        if (!validTokens) {
            assetIssues += "$PATH_DESIGN_TOKENS 与已选预设「${visualStyle.name}」不一致"
        } else if (dynamicDesign != null) {
            val missingPalette = dynamicPackPaletteColors(dynamicDesign)
                .filterNot { color -> tokensContent.contains(color) }
            if (missingPalette.isNotEmpty()) {
                assetIssues += "$PATH_DESIGN_TOKENS 缺少动态稿实际配色 ${missingPalette.joinToString("、")}"
            }
        }
    }

    if (dynamicDesign != null) {
        val pages = dynamicDesign.draft.pages
        val allowedPaths = dynamicPackDesignPaths(pages.size).toSet()
        val unexpectedDesignPaths = files.keys.filter { it.startsWith("design/") && it !in allowedPaths }
        if (unexpectedDesignPaths.isNotEmpty()) {
            assetIssues += "存在白名单外的 design 路径：${unexpectedDesignPaths.sorted().joinToString("、")}"
        }
        val invalidSvgs = dynamicPackDesignPaths(pages.size)
            .filter { it.endsWith(".svg") }
            .filter { path ->
                val content = files[path]?.takeIf { it.isNotBlank() } ?: return@filter false
                !content.contains("<svg", ignoreCase = true) || !content.contains("</svg>", ignoreCase = true)
            }
        invalidSvgs.forEach { path -> assetIssues += "$path 内容不完整" }
        val draftRaw = files[PATH_DESIGN_DRAFT_JSON]
        if (!draftRaw.isNullOrBlank()) {
            val parsedDraft = parseDynamicDraft(draftRaw, expectedIds.size)
            if (parsedDraft == null) {
                assetIssues += "$PATH_DESIGN_DRAFT_JSON 不是有效的结构化动态设计稿"
            } else if (parsedDraft != dynamicDesign.draft) {
                assetIssues += "$PATH_DESIGN_DRAFT_JSON 与当前有效动态设计稿不一致"
            }
        }
    } else {
        val svgContent = files[PATH_DESIGN_PREVIEW_SVG]
        if (!svgContent.isNullOrBlank()) {
            val validSvg = svgContent.contains("<svg", ignoreCase = true) &&
                svgContent.contains("</svg>", ignoreCase = true)
            if (!validSvg) {
                assetIssues += "$PATH_DESIGN_PREVIEW_SVG 内容不完整"
            }
        }
    }
    if (assetIssues.isNotEmpty()) {
        findings += PackReviewFinding(
            code = "INVALID_DESIGN_ASSET",
            category = PackReviewCategory.PACK_INTEGRITY,
            title = "视觉参考文件异常",
            detail = "${assetIssues.joinToString("；")}。",
        )
    }

    return findings
}

private fun checkOfflineSyncContradiction(
    ctx: AgentPackPlanContext,
    notes: PlanNotes,
    featureTitles: List<String>,
): PackReviewFinding? {
    val corpus = listOf(
        ctx.briefSummary,
        notes.background,
        notes.audience,
        notes.features,
        notes.flow,
        notes.tech,
        notes.acceptance,
        featureTitles.joinToString("\n"),
    ).filter(String::isNotBlank).joinToString("\n")
    if (corpus.isBlank()) return null

    val offlineCandidateText = NEGATED_OFFLINE_RE.replace(corpus, " ")
    val claimsStrictOffline = STRICT_OFFLINE_RE.containsMatchIn(offlineCandidateText)
    if (!claimsStrictOffline) return null

    val positiveText = stripNegatedConstraints(EXTRA_NEGATION_CLAUSE_RE.replace(corpus, " "))
    val claimsRemoteSync = POSITIVE_REMOTE_SYNC_RE.containsMatchIn(positiveText)
    if (!claimsRemoteSync) return null

    return PackReviewFinding(
        code = "CONFLICT_OFFLINE_SYNC",
        category = PackReviewCategory.CONTRADICTION,
        title = "离线与同步要求矛盾",
        detail = "同一需求内同时声明了仅单机离线/无后端与跨设备或云端实时同步，建议在规划书中统一取舍。",
    )
}

private fun containsFeatureId(content: String, id: String): Boolean =
    Regex("(?<![A-Za-z0-9])${Regex.escape(id)}(?![A-Za-z0-9])").containsMatchIn(content)

private fun sanitizeInlineForReview(raw: String): String {
    if (raw.isBlank()) return ""
    return raw
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace(REVIEW_CONTROL_RE, "")
        .replace(REVIEW_MD_LINK_RE) { match -> match.groupValues[1] }
        .replace(REVIEW_URL_RE, "[链接已省略]")
        .replace(REVIEW_WS_RE, " ")
        .trim()
}

private fun sanitizeRemoteSegment(raw: String, maxChars: Int): String {
    if (raw.isBlank() || maxChars <= 0) return ""
    val cleaned = raw
        .replace(REVIEW_CONTROL_RE, " ")
        .replace(REVIEW_MD_LINK_RE) { match -> match.groupValues[1] }
        .replace(REVIEW_URL_RE, "")
        .replace(REVIEW_PATH_RE, "")
        .replace(REVIEW_SECRET_RE, "")
        .replace(REVIEW_WS_RE, " ")
        .trim()
    if (cleaned.length <= maxChars) return cleaned
    val end = if (cleaned[maxChars - 1].isHighSurrogate()) maxChars - 1 else maxChars
    return cleaned.substring(0, end).trimEnd()
}
