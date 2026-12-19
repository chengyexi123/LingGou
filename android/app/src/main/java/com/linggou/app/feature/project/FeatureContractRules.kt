package com.linggou.app.feature.project

internal enum class FeatureContractIntent {
    DATA_EXPORT,
    DATA_IMPORT,
    SEARCH_QUERY,
    STATISTICS,
    DELETE_UNDO,
    QUERY_LIST,
    UPDATE_EDIT,
    CREATE_RECORD,
    FALLBACK,
}

internal data class FeatureContractHints(
    val databaseGuidance: String,
    val apiGuidance: String,
    val acceptanceMainFlow: String,
    val acceptanceBoundary: String,
    val acceptancePersistence: String,
)

private enum class ExportFormat(val label: String) {
    CSV("CSV"),
    JSON("JSON"),
    PDF("PDF"),
    EXCEL("Excel"),
    TEXT("TXT"),
}

private enum class ExportScope {
    FULL,
    FILTERED,
    SELECTED,
}

private enum class OperationKind {
    EXPORT,
    IMPORT,
}

private val EXPORT_EN_REGEX = Regex("""(?<![a-z])export(?:s|es|d|ed|ing|ation)?(?![a-z])""")
private val IMPORT_EN_REGEX = Regex("""(?<![a-z])import(?:s|es|d|ed|ing|ation)?(?![a-z])""")
private val ASCII_WORD_REGEX = Regex("""[a-z0-9]{2,}""")
private val CJK_RUN_REGEX = Regex("""[\u4e00-\u9fff]{2,}""")
private val SENTENCE_SPLIT_REGEX = Regex("""[\r\n。；;！!？?]+""")
private val FORMAT_CSV_REGEX = Regex("""(?<![a-z])csvs?(?![a-z])""")
private val FORMAT_JSON_REGEX = Regex("""(?<![a-z])jsons?(?![a-z])""")
private val FORMAT_PDF_REGEX = Regex("""(?<![a-z])pdfs?(?![a-z])""")
private val FORMAT_EXCEL_REGEX = Regex("""(?<![a-z])(?:xlsx?|excel)(?![a-z])""")
private val FORMAT_TEXT_REGEX = Regex("""(?<![a-z])(?:txt|text)(?![a-z])""")
private val NEGATION_REGEX = Regex("""不|非|无|勿|别|未|禁止|无需|不要|不用|不得|(?<![a-z])(?:not|no|without|non)(?![a-z])""")
private val SCOPE_SPLIT_REGEX = Regex(
    """[\r\n。；;！!？?，,、/]+|\s+(?:and|or)\s+|(?<=[\u4e00-\u9fff0-9a-z])[和与及或](?=[\u4e00-\u9fff0-9a-z])""",
    RegexOption.IGNORE_CASE,
)
private val FULL_EN_REGEX = Regex("""(?<![a-z])(?:all|full|entire|complete|whole|everything)(?![a-z])""")
private val FILTERED_EN_REGEX = Regex(
    """(?<![a-z])(?:filter|filters|filtered|filtering|condition|conditions|criteria|query|queries|search|searches|matching|matched|current\s+(?:view|list|results?))(?![a-z])""",
)
private val SELECTED_EN_REGEX = Regex(
    """(?<![a-z])(?:selected|selection|chosen|checked|ticked|picked|marked|specific\s+(?:items?|records?))(?![a-z])""",
)
private val SUBSET_FOLLOW_REGEX = Regex(
    """^(?:的)?(?:筛选|过滤|搜索|查询|选中|勾选|已选|选择|匹配|filtered|filter|filtering|selected|selection|checked|ticked|chosen|search|query|matching|matched)""",
    RegexOption.IGNORE_CASE,
)

private val STATISTICS_KEYWORDS = listOf(
    "统计", "汇总", "报表", "趋势", "占比", "分析", "概览", "看板",
    "stat", "statistic", "summary", "report", "chart", "metric", "analytics",
)
private val DELETE_KEYWORDS = listOf(
    "删除", "移除", "清空", "撤销", "撤回", "取消", "作废",
    "delete", "remove", "clear", "undo", "cancel", "revoke",
)
private val SEARCH_KEYWORDS = listOf("搜索", "检索", "查找", "关键词", "search", "lookup", "find")
private val QUERY_KEYWORDS = listOf(
    "回顾", "历史", "列表", "查询", "筛选", "过滤", "浏览", "查看", "详情", "日历", "时间线",
    "review", "history", "list", "query", "filter", "browse", "view", "detail", "timeline", "calendar",
)
private val UPDATE_KEYWORDS = listOf(
    "编辑", "修改", "更新", "设置", "配置", "切换", "标记", "完成", "状态",
    "edit", "update", "modify", "setting", "config", "toggle",
)
private val CREATE_KEYWORDS = listOf(
    "记录", "添加", "新增", "新建", "创建", "保存", "录入", "提交", "打卡", "签到", "发布", "写入",
    "record", "add", "create", "save", "log", "checkin", "check-in", "submit",
)

private val FULL_ZH_KEYWORDS = listOf("全量", "全部", "所有", "完整", "整表", "全表", "全库", "整份", "整个")
private val FILTERED_ZH_KEYWORDS = listOf(
    "筛选", "过滤", "按条件", "条件导出", "条件筛选", "筛选条件", "过滤条件",
    "当前筛选", "当前条件", "当前查询", "当前结果", "当前列表", "当前视图",
    "查询结果", "搜索结果", "筛选结果", "过滤结果", "匹配结果", "匹配项",
    "符合条件", "自定义条件", "指定条件", "日期范围", "时间范围",
)
private val SELECTED_ZH_KEYWORDS = listOf(
    "选中", "勾选", "已选", "所选", "选择项", "指定的记录", "指定记录",
    "指定条目", "指定项", "指定数据", "指定清单",
)

private val TITLE_STOP_TOKENS = listOf(
    "导出为", "导出成", "另存为", "保存为", "按关键词", "按条件", "导出", "导入",
    "数据", "记录", "清单", "列表", "文件", "格式", "功能", "支持", "全部", "全量",
    "所有", "筛选", "过滤", "选中", "勾选", "结果", "当前", "用户", "指定", "批量",
    "一键", "单个", "条件", "关键词",
)

private val GENERIC_FEATURE_TOKENS = setOf(
    "功能", "支持", "数据", "记录", "清单", "列表", "文件", "格式", "管理", "系统", "信息",
    "查看", "编辑", "删除", "新增", "添加", "修改", "查询", "搜索", "筛选", "过滤", "设置",
    "配置", "页面", "界面", "模块", "工具", "应用", "项目", "用户", "内容", "时间", "日期",
    "显示", "操作", "处理", "生成", "下载", "上传", "保存", "本地", "在线", "通过", "进行",
    "可以", "需要", "能够", "以及", "相关", "常用", "基础", "核心", "详情", "完整", "中文",
    "文本", "字段", "列头", "引号", "换行", "公式", "防护", "电子", "表格", "范围", "约定",
    "校验", "回滚", "去重", "失败", "取消", "覆盖", "产物", "条数", "全部", "全量", "所有",
    "选中", "勾选", "结果", "当前", "指定", "批量", "一键", "导入", "导出", "另存", "一个",
    "export", "exports", "import", "imports", "csv", "json", "pdf", "excel", "xlsx", "xls",
    "txt", "text", "all", "full", "entire", "complete", "whole", "data", "record", "records",
    "list", "file", "files", "format", "scope", "support", "selected", "filtered", "filter",
    "selection", "current", "view", "result", "results", "item", "items", "and", "the", "for",
)

internal object FeatureContractRules {

    fun detectIntent(title: String): FeatureContractIntent {
        val normalized = title.trim().lowercase()
        return when {
            mentionsExport(normalized) -> FeatureContractIntent.DATA_EXPORT
            mentionsImport(normalized) -> FeatureContractIntent.DATA_IMPORT
            containsAnyKeyword(normalized, STATISTICS_KEYWORDS) -> FeatureContractIntent.STATISTICS
            containsAnyKeyword(normalized, DELETE_KEYWORDS) -> FeatureContractIntent.DELETE_UNDO
            containsAnyKeyword(normalized, SEARCH_KEYWORDS) -> FeatureContractIntent.SEARCH_QUERY
            containsAnyKeyword(normalized, QUERY_KEYWORDS) -> FeatureContractIntent.QUERY_LIST
            containsAnyKeyword(normalized, UPDATE_KEYWORDS) -> FeatureContractIntent.UPDATE_EDIT
            containsAnyKeyword(normalized, CREATE_KEYWORDS) -> FeatureContractIntent.CREATE_RECORD
            else -> FeatureContractIntent.FALLBACK
        }
    }

    fun buildHints(
        title: String,
        notes: PlanNotes,
        allFeatureTitles: List<String>,
    ): FeatureContractHints =
        when (detectIntent(title)) {
            FeatureContractIntent.DATA_EXPORT -> {
                val exportHints = buildExportHints(title, notes, allFeatureTitles)
                if (!mentionsImport(title)) {
                    exportHints
                } else {
                    val importHints = buildImportHints(title, notes, allFeatureTitles)
                    FeatureContractHints(
                        databaseGuidance = "${exportHints.databaseGuidance}；此外，${importHints.databaseGuidance}",
                        apiGuidance = "${exportHints.apiGuidance}；此外，${importHints.apiGuidance}",
                        acceptanceMainFlow = "${exportHints.acceptanceMainFlow}；此外，${importHints.acceptanceMainFlow}",
                        acceptanceBoundary = "${exportHints.acceptanceBoundary}；此外，${importHints.acceptanceBoundary}",
                        acceptancePersistence = "${exportHints.acceptancePersistence}；此外，${importHints.acceptancePersistence}",
                    )
                }
            }
            FeatureContractIntent.DATA_IMPORT -> buildImportHints(title, notes, allFeatureTitles)
            FeatureContractIntent.SEARCH_QUERY -> searchHints()
            FeatureContractIntent.STATISTICS -> statisticsHints()
            FeatureContractIntent.DELETE_UNDO -> deleteHints()
            FeatureContractIntent.QUERY_LIST -> queryListHints()
            FeatureContractIntent.UPDATE_EDIT -> updateHints()
            FeatureContractIntent.CREATE_RECORD -> createHints()
            FeatureContractIntent.FALLBACK -> fallbackHints()
        }

    private fun buildExportHints(
        title: String,
        notes: PlanNotes,
        allFeatureTitles: List<String>,
    ): FeatureContractHints {
        val clauses = selectRelevantClauses(title, allFeatureTitles, notes, OperationKind.EXPORT)
        val formats = resolveFormats(title, clauses)
        val scopes = resolveScopes(title, clauses)
        val scopeDb = exportScopeDb(scopes)
        val formatShort = formatShort(formats)
        val databaseGuidance = "导出类功能（只读原记录，不改写原数据；复用核心业务实体同一字段约定，不凭空新增字段、独立导出表或演示种子数据）：" +
            "$scopeDb；$formatShort；产物由平台适配写入用户选定位置或应用可写目录，先写临时内容成功后再替换目标文件，失败/取消不覆盖旧文件"
        val apiGuidance = "导出契约（如 `export(scope, format)`）：只读原记录并复用同一实体字段约定，不改写原数据，不凭空新增字段、独立导出表或演示种子数据；" +
            "${exportScopeApi(scopes)}；${exportFormatApi(formats)}；产物经平台适配写入用户选定位置或应用可写目录，" +
            "先写临时内容成功后再替换目标，失败/取消不覆盖旧文件；成功后返回实际产物位置/文件流与导出条数，失败或取消返回可读错误或取消状态"
        val acceptanceMainFlow = "执行导出后校验实际产物文件可打开且内容完整：${exportScopeAcceptance(scopes)}；核对导出条数与逐项/抽查内容同原记录一致；" +
            "导出过程只读原记录，导出前后原数据不变；${exportFormatAcceptance(formats)}"
        val acceptanceBoundary = "导出失败、取消或写入中断时提示清晰且不覆盖旧文件、不留下半成品；空数据时给出明确的空表/空文档或空态提示；" +
            "超长文本与特殊字符输入不崩溃；范围或格式未明确时按约定（可调整推断）确认后再实现，不臆造约束"
        val acceptancePersistence = "导出为只读操作，不修改原记录与数据库；重启后原数据保持一致；成功产物可再次打开且内容完整，失败或取消后旧文件内容保持不变"
        return FeatureContractHints(
            databaseGuidance = databaseGuidance,
            apiGuidance = apiGuidance,
            acceptanceMainFlow = acceptanceMainFlow,
            acceptanceBoundary = acceptanceBoundary,
            acceptancePersistence = acceptancePersistence,
        )
    }

    private fun buildImportHints(
        title: String,
        notes: PlanNotes,
        allFeatureTitles: List<String>,
    ): FeatureContractHints {
        val clauses = selectRelevantClauses(title, allFeatureTitles, notes, OperationKind.IMPORT)
        val formats = resolveFormats(title, clauses)
        val databaseGuidance = "导入类功能（${formatShort(formats)}）：解析外部文件并校验格式、编码、结构与必填字段；" +
            "按业务唯一键去重（重复项跳过或更新策略按明确要求，不明确按约定可调整推断）；全部校验通过后在事务/批量中写入核心实体，" +
            "任一项失败整体回滚、不留半成品；复用同一实体字段约定，不凭空新增字段、独立导入表或演示种子数据"
        val apiGuidance = "导入契约（如 `import(file)`）：${importFormatApi(formats)}；先校验文件类型、大小、编码/结构与必填字段，" +
            "逐项收集错误并拦截非法数据；按业务唯一键去重（重复项策略按明确要求，不明确按约定可调整推断）；" +
            "全部校验通过后在事务/批量中写入核心实体，任一失败整体回滚，不产生部分写入；成功返回导入条数、跳过/重复条数与失败条数，" +
            "失败或取消返回可读错误且原有数据不变；复用同一实体字段约定，不凭空新增字段或独立表"
        val acceptanceMainFlow = "选择合法文件执行导入后，校验实际写入核心记录条数与文件有效记录一致，字段内容与界面显示一致并复用同一实体字段约定，不凭空新增字段；" +
            importFormatAcceptance(formats)
        val acceptanceBoundary = "非法格式、缺列、乱码、空文件、重复记录、超长或特殊字符输入时提示清晰并拦截或去重；" +
            "写入中途失败或取消时整体回滚，原有数据与文件保持不变且无脏数据"
        val acceptancePersistence = "成功导入的数据重启后完整存在；失败或取消后原有数据不丢失、不出现半成品；重复导入同一文件按约定去重不产生重复记录"
        return FeatureContractHints(
            databaseGuidance = databaseGuidance,
            apiGuidance = apiGuidance,
            acceptanceMainFlow = acceptanceMainFlow,
            acceptanceBoundary = acceptanceBoundary,
            acceptancePersistence = acceptancePersistence,
        )
    }

    private fun selectRelevantClauses(
        title: String,
        allFeatureTitles: List<String>,
        notes: PlanNotes,
        kind: OperationKind,
    ): List<String> {
        val clauses = collectNoteClauses(notes).filter { clause ->
            val operationMentioned = when (kind) {
                OperationKind.EXPORT -> mentionsExport(clause)
                OperationKind.IMPORT -> mentionsImport(clause)
            }
            if (operationMentioned) {
                true
            } else {
                val otherOperationMentioned = when (kind) {
                    OperationKind.EXPORT -> mentionsImport(clause)
                    OperationKind.IMPORT -> mentionsExport(clause)
                }
                !otherOperationMentioned && detectFormats(clause).isNotEmpty()
            }
        }
        val currentTitle = title.trim()
        val currentTokens = featureTokens(currentTitle)
        val otherTokenSets = allFeatureTitles
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != currentTitle }
            .map { featureTokens(it) - currentTokens }
            .filter { it.isNotEmpty() }
        val titleFormats = detectFormats(currentTitle).toSet()
        return clauses.filter { clause ->
            val lower = clause.lowercase()
            val clauseFormats = detectFormats(lower).toSet()
            if (titleFormats.isNotEmpty() && clauseFormats.isNotEmpty() && clauseFormats.intersect(titleFormats).isEmpty()) {
                return@filter false
            }
            if (currentTokens.any { token -> clauseHasToken(lower, token) }) {
                return@filter true
            }
            val hitsOtherFeature = otherTokenSets.any { tokens ->
                tokens.any { token -> clauseHasToken(lower, token) }
            }
            !hitsOtherFeature
        }
    }

    private fun collectNoteClauses(notes: PlanNotes): List<String> =
        listOf(
            notes.flow,
            notes.acceptance,
            notes.tech,
            notes.risk,
            notes.background,
            notes.reason,
            notes.innovation,
            notes.audience,
            notes.schedule,
            notes.features,
        ).flatMap(::splitClauses)

    private fun splitClauses(text: String): List<String> =
        text.split(SENTENCE_SPLIT_REGEX).map { it.trim() }.filter { it.isNotEmpty() }

    private fun mentionsExport(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("导出") || EXPORT_EN_REGEX.containsMatchIn(lower)
    }

    private fun mentionsImport(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("导入") || IMPORT_EN_REGEX.containsMatchIn(lower)
    }

    private fun containsAnyKeyword(normalized: String, keywords: List<String>): Boolean =
        keywords.any { keyword ->
            if (keyword.all { it.code in 0..127 }) {
                Regex("(?<![a-z])${Regex.escape(keyword)}(?:s|es|d|ed|ing)?(?![a-z])").containsMatchIn(normalized)
            } else {
                normalized.contains(keyword)
            }
        }

    private fun featureTokens(title: String): Set<String> {
        var working = title.trim().lowercase()
        TITLE_STOP_TOKENS.sortedByDescending { it.length }.forEach { token ->
            working = working.replace(token, " ")
        }
        val tokens = linkedSetOf<String>()
        ASCII_WORD_REGEX.findAll(working).forEach { match ->
            val word = match.value
            if (word !in GENERIC_FEATURE_TOKENS) tokens.add(word)
        }
        CJK_RUN_REGEX.findAll(working).forEach { match ->
            val run = match.value
            val maxSize = minOf(4, run.length)
            for (size in 2..maxSize) {
                for (start in 0..(run.length - size)) {
                    val gram = run.substring(start, start + size)
                    if (gram !in GENERIC_FEATURE_TOKENS) tokens.add(gram)
                }
            }
        }
        return tokens
    }

    private fun clauseHasToken(clauseLower: String, token: String): Boolean =
        if (token.all { it.code in 0..127 }) {
            Regex("(?<![a-z0-9])${Regex.escape(token)}(?![a-z0-9])").containsMatchIn(clauseLower)
        } else {
            clauseLower.contains(token)
        }

    private fun detectFormats(text: String): List<ExportFormat> {
        val lower = text.lowercase()
        return ExportFormat.values().filter { format ->
            val matches = when (format) {
                ExportFormat.CSV -> FORMAT_CSV_REGEX.findAll(lower)
                ExportFormat.JSON -> FORMAT_JSON_REGEX.findAll(lower)
                ExportFormat.PDF -> FORMAT_PDF_REGEX.findAll(lower)
                ExportFormat.EXCEL -> FORMAT_EXCEL_REGEX.findAll(lower)
                ExportFormat.TEXT -> FORMAT_TEXT_REGEX.findAll(lower)
            }
            matches.any { match -> !isNegatedAt(lower, match.range.first) } ||
                (format == ExportFormat.TEXT && lower.contains("纯文本") && !isNegatedAt(lower, lower.indexOf("纯文本")))
        }
    }

    private fun isNegatedAt(text: String, index: Int): Boolean {
        if (index <= 0) return false
        val start = maxOf(0, index - 14)
        var prefix = text.substring(start, index)
        val lastCut = prefix.indexOfLast { it in "，,。；;：:！!？?\n\r" }
        if (lastCut >= 0) prefix = prefix.substring(lastCut + 1)
        return NEGATION_REGEX.containsMatchIn(prefix)
    }

    private fun resolveFormats(title: String, clauses: List<String>): List<ExportFormat> {
        val titleFormats = detectFormats(title).toSet()
        if (titleFormats.isEmpty()) {
            val merged = clauses.flatMap { detectFormats(it) }.toSet()
            return ExportFormat.values().filter { it in merged }
        }
        val merged = linkedSetOf<ExportFormat>()
        merged.addAll(titleFormats)
        clauses.forEach { clause ->
            val intersection = detectFormats(clause).toSet().intersect(titleFormats)
            merged.addAll(intersection)
        }
        return ExportFormat.values().filter { it in merged }
    }

    private fun resolveScopes(title: String, clauses: List<String>): List<ExportScope> {
        val titleScopes = detectScopes(title).toSet()
        if (titleScopes.isEmpty()) {
            val merged = clauses.flatMap { detectScopes(it) }.toSet()
            return ExportScope.values().filter { it in merged }
        }
        val merged = linkedSetOf<ExportScope>()
        merged.addAll(titleScopes)
        clauses.forEach { clause ->
            val intersection = detectScopes(clause).toSet().intersect(titleScopes)
            merged.addAll(intersection)
        }
        return ExportScope.values().filter { it in merged }
    }

    private fun detectScopes(text: String): List<ExportScope> {
        val found = linkedSetOf<ExportScope>()
        text.split(SCOPE_SPLIT_REGEX).forEach { rawSegment ->
            val segment = rawSegment.trim().lowercase()
            if (segment.isEmpty()) return@forEach
            val filtered = hasActiveLiteral(segment, FILTERED_ZH_KEYWORDS, guardSubsetModifier = false) ||
                hasActiveRegex(segment, FILTERED_EN_REGEX, guardSubsetModifier = false)
            val selected = hasActiveLiteral(segment, SELECTED_ZH_KEYWORDS, guardSubsetModifier = false) ||
                hasActiveRegex(segment, SELECTED_EN_REGEX, guardSubsetModifier = false)
            val full = hasActiveLiteral(segment, FULL_ZH_KEYWORDS, guardSubsetModifier = true) ||
                hasActiveRegex(segment, FULL_EN_REGEX, guardSubsetModifier = true)
            if (full) found.add(ExportScope.FULL)
            if (filtered) found.add(ExportScope.FILTERED)
            if (selected) found.add(ExportScope.SELECTED)
        }
        return ExportScope.values().filter { it in found }
    }

    private fun hasActiveLiteral(text: String, keywords: List<String>, guardSubsetModifier: Boolean): Boolean =
        keywords.any { keyword ->
            findLiteralMatches(text, keyword).any { match ->
                val active = !isNegatedAt(text, match.first)
                active && (!guardSubsetModifier || !isSubsetModifier(text, match.last + 1))
            }
        }

    private fun hasActiveRegex(text: String, regex: Regex, guardSubsetModifier: Boolean): Boolean =
        regex.findAll(text).any { match ->
            val active = !isNegatedAt(text, match.range.first)
            active && (!guardSubsetModifier || !isSubsetModifier(text, match.range.last + 1))
        }

    private fun findLiteralMatches(text: String, keyword: String): List<IntRange> {
        val matches = mutableListOf<IntRange>()
        var from = 0
        while (true) {
            val index = text.indexOf(keyword, from)
            if (index < 0) break
            matches.add(index until index + keyword.length)
            from = index + keyword.length
        }
        return matches
    }

    private fun isSubsetModifier(text: String, endIndex: Int): Boolean {
        if (endIndex >= text.length) return false
        val rest = text.substring(endIndex).trimStart(' ', '的')
        return SUBSET_FOLLOW_REGEX.containsMatchIn(rest)
    }

    private fun formatShort(formats: List<ExportFormat>): String =
        if (formats.isEmpty()) {
            "格式按约定（可调整推断），不臆造格式"
        } else {
            formats.joinToString("；") { format ->
                when (format) {
                    ExportFormat.CSV -> "格式：CSV（UTF-8 编码保证中文，首行列头，含逗号/引号/换行的字段加引号转义，并对公式起首字符做电子表格公式注入防护）"
                    ExportFormat.JSON -> "格式：JSON（结构合法可解析，字段名与实体一致，保留中文）"
                    ExportFormat.PDF -> "格式：PDF（按版式渲染的真实文档，含标题、分页与中文，不套用电子表格的单元格转义规则）"
                    ExportFormat.EXCEL -> "格式：Excel/XLSX（工作表首行列头、保留中文与内容类型、公式注入防护）"
                    ExportFormat.TEXT -> "格式：TXT（UTF-8 纯文本，保留中文与原始换行）"
                }
            }
        }

    private fun exportScopeDb(scopes: List<ExportScope>): String =
        if (scopes.isEmpty()) {
            "范围按约定（可调整推断），不臆造范围"
        } else {
            "范围：" + scopes.joinToString("、") { scope ->
                when (scope) {
                    ExportScope.FULL -> "全量（全部原记录）"
                    ExportScope.FILTERED -> "筛选命中记录"
                    ExportScope.SELECTED -> "选中记录"
                }
            }
        }

    private fun exportScopeApi(scopes: List<ExportScope>): String =
        if (scopes.isEmpty()) {
            "导出范围按约定（可调整推断），实现前确认，不臆造范围"
        } else {
            scopes.joinToString("；") { scope ->
                when (scope) {
                    ExportScope.FULL -> "导出范围为全量：读取全部原记录，条数与原记录总数一致"
                    ExportScope.FILTERED -> "导出范围为筛选：按当前筛选/查询条件读取匹配记录，与界面筛选结果一致"
                    ExportScope.SELECTED -> "导出范围为选中：仅按用户选中的记录 id 集合读取，不混入未选中项"
                }
            }
        }

    private fun exportFormatApi(formats: List<ExportFormat>): String =
        if (formats.isEmpty()) {
            "导出格式按约定（可调整推断），实现前确认，不臆造文件格式"
        } else {
            formats.joinToString("；") { format ->
                when (format) {
                    ExportFormat.CSV ->
                        "格式 CSV：输出 UTF-8 编码并保证中文正常显示（电子表格直接打开可带 BOM），首行为列头；" +
                            "字段含逗号、引号或换行时按 CSV 规范加引号并将引号双写转义；" +
                            "对以 `=`、`+`、`-`、`@` 开头的单元格做电子表格公式注入防护（如前置单引号），不改写原始展示内容"
                    ExportFormat.JSON ->
                        "格式 JSON：输出 UTF-8、结构合法且可解析的 JSON，字段名与核心实体字段一致，正确转义字符串中的控制字符与中文，返回内容/文件与实际记录条数"
                    ExportFormat.PDF ->
                        "格式 PDF：按版式渲染生成真实 PDF 文档（标题、表格、分页与中文可读），按 PDF 文档规则核验，不套用电子表格的单元格转义规则"
                    ExportFormat.EXCEL ->
                        "格式 Excel（XLSX）：生成工作表，首行列头并保留中文与单元格内容类型，对以 `=`、`+`、`-`、`@` 开头的单元格做电子表格公式注入防护"
                    ExportFormat.TEXT ->
                        "格式 TXT：输出 UTF-8 纯文本，保留中文与原始换行，按纯文本规则核验"
                }
            }
        }

    private fun exportScopeAcceptance(scopes: List<ExportScope>): String =
        if (scopes.isEmpty()) {
            "按确认后的范围核对导出条数与内容"
        } else {
            scopes.joinToString("；") { scope ->
                when (scope) {
                    ExportScope.FULL -> "核对全量导出条数等于全部原记录条数且无遗漏"
                    ExportScope.FILTERED -> "核对筛选导出条数与内容等于当前筛选条件命中的记录"
                    ExportScope.SELECTED -> "核对仅导出选中记录且条数等于选中项数"
                }
            }
        }

    private fun exportFormatAcceptance(formats: List<ExportFormat>): String =
        if (formats.isEmpty()) {
            "按确认后的格式核验实际产物可打开、字段与条数完整，不臆造格式约束"
        } else {
            formats.joinToString("；") { format ->
                when (format) {
                    ExportFormat.CSV -> "CSV 核验列头、中文、含逗号/引号/换行的字段还原一致，公式起首字符已做安全防护且原文可还原"
                    ExportFormat.JSON -> "JSON 可解析、字段名与核心实体一致且记录条数正确"
                    ExportFormat.PDF -> "PDF 为真实可打开的 PDF 文档，中文与分页版式正常，按 PDF 文档规则而非电子表格规则核验"
                    ExportFormat.EXCEL -> "Excel 工作表列头、中文与单元格内容正确，公式起首字符已做安全防护"
                    ExportFormat.TEXT -> "TXT 中文与换行保留正确，按纯文本规则核验"
                }
            }
        }

    private fun importFormatApi(formats: List<ExportFormat>): String =
        if (formats.isEmpty()) {
            "导入格式按约定（可调整推断），实现前确认，不臆造文件格式"
        } else {
            formats.joinToString("；") { format ->
                when (format) {
                    ExportFormat.CSV -> "CSV 导入按首行列头映射字段，正确解析带引号的逗号/换行转义、UTF-8 中文与空值，公式起首字符按纯文本处理不执行"
                    ExportFormat.JSON -> "JSON 导入先校验结构与字段类型，正确解析中文与转义字符"
                    ExportFormat.PDF -> "PDF 导入按文档解析约定提取内容，不套用电子表格列头解析规则"
                    ExportFormat.EXCEL -> "Excel 导入按工作表列头映射字段并校验单元格内容，公式内容按纯文本处理"
                    ExportFormat.TEXT -> "TXT 导入按 UTF-8 文本与行结构解析，不套用电子表格列头解析规则"
                }
            }
        }

    private fun importFormatAcceptance(formats: List<ExportFormat>): String =
        if (formats.isEmpty()) {
            "格式按约定（可调整推断）确认后核对解析结果与写入内容，不臆造格式约束"
        } else {
            formats.joinToString("；") { format ->
                when (format) {
                    ExportFormat.CSV -> "CSV 列头映射、中文及含逗号/引号/换行的字段还原正确，公式起首字符按纯文本保留"
                    ExportFormat.JSON -> "JSON 结构、字段类型与中文内容解析正确"
                    ExportFormat.PDF -> "PDF 提取内容与有效记录一致，按 PDF 文档规则核验"
                    ExportFormat.EXCEL -> "Excel 工作表列头映射与单元格内容正确，公式内容按纯文本保留"
                    ExportFormat.TEXT -> "TXT 行结构与中文内容解析正确"
                }
            }
        }

    private fun searchHints(): FeatureContractHints = FeatureContractHints(
        databaseGuidance = "只读检索，不新建写表，不改动原数据；复用核心业务实体同一字段约定与排序/筛选字段，按需补充索引，不凭空新增字段、独立表或演示种子数据",
        apiGuidance = "只读检索契约（如 `search(keyword, filter, page)`）：关键词按字面匹配，`%`、`_`、`\\`、`*`、`?`、`[`、`]`、`'` 等特殊符号不作通配符或正则解释（如 SQL LIKE 需转义通配符后按字面查询）；空关键词/纯空白按约定返回全部或空态，无匹配返回空列表而非报错；参数化查询、不修改原数据；实现须明确返回类型，测试按同一返回类型断言，比较 ID 时须从实体中提取 ID",
        acceptanceMainFlow = "输入普通关键词及含 `%`、`_`、`\\`、`*`、`?`、`[`、`]`、`'` 等特殊符号的关键词均按字面匹配：特殊符号确实是记录内容一部分时命中（正例），仅含通配含义而不含该字面符号的记录不误命中（反例）；结果字段回显完整并复用同一实体字段约定",
        acceptanceBoundary = "空搜索/纯空白、无匹配结果、超长或特殊符号输入、越界分页时展示友好空态或按约定返回全部且无崩溃，搜索/无匹配前后不修改原数据",
        acceptancePersistence = "检索为只读操作不修改原数据；新增、编辑或重启后搜索结果与最新持久化数据一致",
    )

    private fun statisticsHints(): FeatureContractHints = FeatureContractHints(
        databaseGuidance = "只读聚合，不强制新增独立写表，不凭空新增字段或演示种子数据；基于已有记录的 `createdAt`/业务时间及状态、分类字段按需计算，可按需建时间或状态索引",
        apiGuidance = "只读聚合契约（如 `getSummary(range/filter)`）；校验时间区间与筛选参数合法性，无写入副作用，无数据时返回零值结果而非报错",
        acceptanceMainFlow = "按设定维度汇总并展示与底层记录一致的统计结果",
        acceptanceBoundary = "无数据或单条数据时展示零值/空态且无除零异常，非法区间提示明确",
        acceptancePersistence = "只读操作不篡改原数据；底层记录变化或重启后统计值同步更新",
    )

    private fun deleteHints(): FeatureContractHints = FeatureContractHints(
        databaseGuidance = "按主键 `id` 定位目标记录执行物理删除或软删除标记（如 `deletedAt`/`status`）；若需撤销可保留有限时效的状态快照或撤销标记",
        apiGuidance = "变更契约（如 `deleteById(id)` / `undo(id)`）；校验目标 `id` 存在且状态允许变更，具备重复触发保护，返回变更结果或可读错误",
        acceptanceMainFlow = "执行删除/撤销后目标条目立即生效，界面列表与关联状态同步刷新",
        acceptanceBoundary = "目标不存在、无可撤销项或重复触发时提示清晰且无崩溃，高风险删除有防误触或撤销提示",
        acceptancePersistence = "重启或刷新后已删除项不再误现，撤销恢复的记录字段完整无丢失",
    )

    private fun queryListHints(): FeatureContractHints = FeatureContractHints(
        databaseGuidance = "只读检索，不强制新建写表，不改动原数据；复用核心业务实体同一字段约定与排序时间（`createdAt`/`updatedAt`）、常用筛选字段，按需补充索引与分页游标，不凭空新增字段、独立表或演示种子数据",
        apiGuidance = "只读查询契约（如 `list/search(keyword, filter, page)` 或 `getById(id)`）；校验关键词空白、分页边界并使用参数化查询，不产生写入副作用、不修改原数据",
        acceptanceMainFlow = "可按预期顺序浏览列表或详情，检索与筛选条件命中准确且字段回显完整并复用同一实体字段约定",
        acceptanceBoundary = "空数据、无匹配结果、超长/特殊字符输入或越界分页时展示友好空态且无崩溃，查询前后不修改原数据",
        acceptancePersistence = "只读操作不修改原数据；记录变更并重启后查询结果与最新持久化数据一致",
    )

    private fun updateHints(): FeatureContractHints = FeatureContractHints(
        databaseGuidance = "按主键 `id` 更新目标实体的可变业务字段、状态值及 `updatedAt` 时间戳，复用同一实体字段约定，保持 `id` 与 `createdAt` 不变，避免误覆写无关字段，不凭空新增字段",
        apiGuidance = "更新契约（如 `update(id, patch)`）；校验记录存在性、必填字段与合法状态迁移，返回更新后实体或明确错误原因",
        acceptanceMainFlow = "修改并确认后新值即时生效，未修改字段与原有标识保持不变",
        acceptanceBoundary = "清空必填项、输入非法值或编辑不存在的条目时被拦截提示，取消编辑不污染原数据",
        acceptancePersistence = "重启或刷新后保留修改后的最新内容与更新时间，不回退到旧值",
    )

    private fun createHints(): FeatureContractHints = FeatureContractHints(
        databaseGuidance = "写入核心记录表/集合，复用同一实体字段约定并按实际业务持久化 `id`、主体输入内容或数值、必要分类/状态及 `createdAt`/`updatedAt` 时间戳，不凭空新增字段、独立表或演示种子数据",
        apiGuidance = "写入契约（如 `create(input)`）；入口校验必填项、长度或数值范围并防范重复提交，落盘成功后返回带 `id` 的实体或可读错误",
        acceptanceMainFlow = "填写合法输入并提交后立即生成新记录，界面反馈清晰并可见新增结果",
        acceptanceBoundary = "空输入、超长/越界数值或快速连点提交时拦截并提示，不产生脏数据或崩溃",
        acceptancePersistence = "重启或刷新后新增记录仍完整存在，字段内容与时间值回显一致",
    )

    private fun fallbackHints(): FeatureContractHints = FeatureContractHints(
        databaseGuidance = "按实际交互判断读写需求：仅需留存数据时复用核心实体同一字段约定与时间戳，不凭空新增字段、独立表或演示种子数据；非持久化小工具、纯计算/视图/交互功能不强制建库或建表",
        apiGuidance = "按功能职责定义服务/用例契约，区分只读与写入语义；边界校验输入与前置状态，返回明确结果或可读错误对象",
        acceptanceMainFlow = "主交互流程可端到端完成，界面状态变化与预期反馈一致",
        acceptanceBoundary = "空输入、非法参数或前置条件不足时提示清晰且无异常中断",
        acceptancePersistence = "涉及持久化的数据在重启后正确恢复，纯界面状态切换后表现稳定一致",
    )
}
