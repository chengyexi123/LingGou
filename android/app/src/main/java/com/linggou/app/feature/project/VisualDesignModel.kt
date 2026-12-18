package com.linggou.app.feature.project

import com.linggou.app.core.network.PageSkillDto

internal const val VISUAL_STYLE_ORIGINAL = ""
internal const val VISUAL_STYLE_EDITORIAL_PAPER = "editorial-paper"
internal const val VISUAL_STYLE_CALM_UTILITY = "calm-utility"
internal const val VISUAL_STYLE_OBSIDIAN_FOCUS = "obsidian-focus"

internal enum class VisualFontKind {
    SERIF,
    SANS,
}

internal enum class VisualDomain(val label: String) {
    BOOKSHELF("书架藏书"),
    FINANCE("记账财务"),
    STUDY("学习工具"),
    GENERAL("通用应用"),
}

internal enum class VisualResultMode {
    SEARCH,
    STATS,
    RECORDS,
}

internal data class VisualColorTokens(
    val background: String,
    val surface: String,
    val surfaceAlt: String,
    val textPrimary: String,
    val textSecondary: String,
    val textMuted: String,
    val accent: String,
    val onAccent: String,
    val border: String,
    val success: String,
    val warning: String,
    val error: String,
    val spinePalette: List<String>,
)

internal data class VisualTypographyTokens(
    val fontFamily: String,
    val fontKind: VisualFontKind,
    val displaySp: Int,
    val headlineSp: Int,
    val titleSp: Int,
    val bodySp: Int,
    val captionSp: Int,
    val lineHeightRatio: Double,
)

internal data class VisualSpacingTokens(
    val pageHorizontalDp: Int,
    val sectionGapDp: Int,
    val itemGapDp: Int,
    val cardPaddingDp: Int,
    val minTouchTargetDp: Int = 48,
)

internal data class VisualRadiusTokens(
    val cardDp: Int,
    val buttonDp: Int,
    val chipDp: Int,
    val inputDp: Int,
)

internal data class VisualStylePreset(
    val id: String,
    val name: String,
    val summary: String,
    val layoutName: String,
    val composition: String,
    val typographyDesc: String,
    val rhythmDesc: String,
    val actionPlacement: String,
    val navigationStyle: String,
    val density: String,
    val isDarkCanvas: Boolean,
    val colors: VisualColorTokens,
    val typography: VisualTypographyTokens,
    val spacing: VisualSpacingTokens,
    val radius: VisualRadiusTokens,
)

internal data class VisualRecommendation(
    val styleId: String,
    val domain: VisualDomain,
    val reason: String,
)

internal data class VisualFeatureRef(
    val id: String,
    val title: String,
)

internal data class VisualPageSpec(
    val index: Int,
    val id: String,
    val tabLabel: String,
    val title: String,
    val purpose: String,
    val layoutPattern: String,
    val featureRefs: List<VisualFeatureRef>,
    val primaryAction: String,
    val interactionFeedback: String,
    val emptyState: String,
    val errorState: String,
)

internal data class VisualPreviewBookItem(
    val title: String,
    val author: String? = null,
    val progressPercent: Int? = null,
    val tag: String? = null,
    val spineColorIndex: Int,
    val heightFactor: Float,
    val isDemo: Boolean = true,
)

internal data class VisualPreviewSearchDemo(
    val queryPlaceholder: String,
    val sampleQuery: String,
    val matchedTitles: List<String>,
    val emptyQueryHint: String,
    val noMatchMessage: String,
)

internal data class VisualPreviewEntry(
    val title: String,
    val meta: String,
    val value: String,
    val status: String,
)

internal data class VisualPreviewContent(
    val homeHeader: String,
    val homeSubline: String,
    val demoDisclaimer: String,
    val actionPrompt: String,
    val actionInputLabel: String,
    val actionInputPlaceholder: String,
    val actionSubmitLabel: String,
    val actionFeedbackText: String,
    val showQuickTags: Boolean,
    val quickTags: List<String>,
    val resultMode: VisualResultMode,
    val resultHeadline: String,
    val resultSummary: String,
    val searchDemo: VisualPreviewSearchDemo?,
    val books: List<VisualPreviewBookItem>,
    val showBookExcerpt: Boolean,
    val entries: List<VisualPreviewEntry>,
    val metricBars: List<Pair<String, Float>>,
)

internal data class VisualDesignBlueprint(
    val projectName: String,
    val platform: String,
    val style: VisualStylePreset,
    val domain: VisualDomain,
    val recommendation: VisualRecommendation,
    val features: List<VisualFeatureRef>,
    val pages: List<VisualPageSpec>,
    val preview: VisualPreviewContent,
    val reviewChecklist: List<String>,
    val skill: VisualSkillProfile = resolveVisualSkillProfile(null),
    val effectiveSpacing: VisualSpacingTokens = resolveEffectiveSpacing(style, skill),
    val effectiveRadius: VisualRadiusTokens = resolveEffectiveRadius(style, skill),
    val effectiveNavigationStyle: String = resolveEffectiveNavigationStyle(style, skill),
    val effectiveActionPlacement: String = resolveEffectiveActionPlacement(style, skill),
)

private data class CueGroup(
    val zh: List<String> = emptyList(),
    val en: List<String> = emptyList(),
) {
    private val enRegexes: List<Regex> = en.map { word ->
        Regex("""(?<![a-z0-9])${Regex.escape(word.lowercase())}(?![a-z0-9])""")
    }

    fun matches(lowerText: String): Boolean =
        zh.any { lowerText.contains(it) } || enRegexes.any { it.containsMatchIn(lowerText) }

    fun countHits(lowerText: String): Int =
        zh.count { lowerText.contains(it) } + enRegexes.count { it.containsMatchIn(lowerText) }
}

private data class VisualScopeProfile(
    val hasSearch: Boolean,
    val hasStats: Boolean,
    val hasProgress: Boolean,
    val hasExcerpt: Boolean,
    val hasAuthor: Boolean,
    val hasCategory: Boolean,
    val hasScanOrIsbn: Boolean,
    val hasBudget: Boolean,
    val hasAlert: Boolean,
    val hasPractice: Boolean,
    val hasMastery: Boolean,
    val hasRetry: Boolean,
    val hasTimer: Boolean,
    val isEnglishPrimary: Boolean,
)

private object VisualCueLexicon {
    val bookshelf = CueGroup(
        zh = listOf(
            "书架", "书籍", "书名", "书目", "阅读", "读书", "图书", "书单",
            "借阅", "借书", "教材", "书摘", "书评", "藏书", "电子书", "小说", "漫画", "看书",
        ),
        en = listOf(
            "book", "books", "bookshelf", "bookshelves", "library", "reading",
            "ebook", "ebooks", "novel", "novels", "isbn",
        ),
    )

    val finance = CueGroup(
        zh = listOf(
            "记账", "账本", "预算", "消费", "收支", "支出", "收入", "账单",
            "财务", "报销", "攒钱", "花销", "花费", "开支", "理财", "记一笔", "金额",
        ),
        en = listOf(
            "expense", "expenses", "budget", "budgets", "budgeting", "finance",
            "financial", "ledger", "accounting", "spending", "income", "bill",
            "bills", "receipt", "receipts", "transaction", "transactions", "wallet",
        ),
    )

    val study = CueGroup(
        zh = listOf(
            "学习", "复习", "错题", "单词", "词卡", "课程", "课表", "刷题",
            "题库", "背诵", "自习", "实验", "考研", "作业", "备考", "笔记", "背单词", "测验", "考试",
        ),
        en = listOf(
            "study", "studying", "review", "flashcard", "flashcards", "vocab",
            "vocabulary", "quiz", "quizzes", "exam", "exams", "course", "courses",
            "homework", "assignment", "assignments", "syllabus", "mistake", "mistakes", "revision",
        ),
    )

    val focusImmersion = CueGroup(
        zh = listOf(
            "专注", "番茄", "计时", "冥想", "夜间", "暗色", "音乐", "音频",
            "播客", "跑步", "运动", "健身", "创作", "画板", "摄影", "视频", "电竞", "游戏",
        ),
        en = listOf(
            "focus", "pomodoro", "timer", "meditation", "night", "dark",
            "music", "audio", "podcast", "workout", "fitness", "running", "game",
        ),
    )

    val editorial = CueGroup(
        zh = listOf("日记", "随笔", "写作", "摘录", "书摘", "手账", "菜谱", "游记", "专栏", "故事", "画廊", "诗", "文稿"),
        en = listOf("diary", "journal", "essay", "writing", "recipe", "recipes", "gallery", "story", "stories", "poem"),
    )

    val actionIntent = CueGroup(
        zh = listOf(
            "添加", "新增", "录入", "新建", "保存", "存入", "记录", "扫码", "记一笔", "记账",
            "借阅", "借书", "打卡", "发布", "编辑", "修改", "删除", "预约", "提交", "创建",
            "导入", "开始", "计时", "练习", "刷题", "背诵", "登记", "上架",
        ),
        en = listOf(
            "save", "add", "create", "new", "input", "enter", "insert", "record", "log",
            "write", "store", "edit", "update", "delete", "remove", "submit", "import",
            "scan", "start", "practice", "register",
        ),
    )

    val searchIntent = CueGroup(
        zh = listOf("搜索", "检索", "查找", "查询", "筛选", "过滤", "找书", "搜书"),
        en = listOf("search", "find", "lookup", "query", "filter", "locate"),
    )

    val resultStatsIntent = CueGroup(
        zh = listOf(
            "统计", "汇总", "报表", "趋势", "占比", "分析", "导出", "进度",
            "报告", "结余", "掌握", "复盘", "结果", "排行", "提醒", "预警", "书摘", "摘录", "读后", "书评",
        ),
        en = listOf(
            "stat", "stats", "statistics", "summary", "report", "trend", "analytics",
            "analyze", "export", "progress", "result", "results", "chart", "breakdown",
            "balance", "alert", "excerpt", "quote", "quotes",
        ),
    )

    val homeBrowseIntent = CueGroup(
        zh = listOf("浏览", "总览", "首页", "主页", "列表", "目录"),
        en = listOf("browse", "overview", "home", "catalog"),
    )

    val capProgress = CueGroup(
        zh = listOf("进度", "在读", "已读", "读完", "页码", "章节"),
        en = listOf("progress", "page", "pages", "chapter", "percent"),
    )

    val capExcerpt = CueGroup(
        zh = listOf("书摘", "摘录", "批注", "读后", "书评", "感悟"),
        en = listOf("excerpt", "excerpts", "quote", "quotes", "comment", "reflection", "annotation"),
    )

    val capAuthor = CueGroup(
        zh = listOf("作者", "译者", "著者"),
        en = listOf("author", "authors", "writer"),
    )

    val capCategory = CueGroup(
        zh = listOf("分类", "类别", "标签", "分组", "书单", "类型"),
        en = listOf("category", "categories", "tag", "tags", "genre", "group", "folder"),
    )

    val capScanOrIsbn = CueGroup(
        zh = listOf("扫码", "扫描", "条码", "isbn"),
        en = listOf("scan", "barcode", "isbn"),
    )

    val capBudget = CueGroup(
        zh = listOf("预算", "限额", "超支"),
        en = listOf("budget", "budgets", "limit"),
    )

    val capAlert = CueGroup(
        zh = listOf("提醒", "告警", "预警", "超支", "异常", "大额"),
        en = listOf("alert", "alerts", "warning", "notify", "remind", "reminder"),
    )

    val capPractice = CueGroup(
        zh = listOf("练习", "刷题", "测验", "背诵", "词卡", "卡片", "答题"),
        en = listOf("practice", "quiz", "quizzes", "flashcard", "flashcards", "drill"),
    )

    val capMastery = CueGroup(
        zh = listOf("掌握", "熟练", "正确率", "进度", "连续"),
        en = listOf("mastery", "accuracy", "progress", "streak"),
    )

    val capRetry = CueGroup(
        zh = listOf("重练", "重做", "复习", "回看"),
        en = listOf("retry", "redo", "review", "revision"),
    )

    val capTimer = CueGroup(
        zh = listOf("计时", "番茄", "专注", "倒计时"),
        en = listOf("timer", "pomodoro", "focus", "countdown"),
    )
}

internal object VisualDesignPresets {
    val EditorialPaper = VisualStylePreset(
        id = VISUAL_STYLE_EDITORIAL_PAPER,
        name = "暖纸墨迹",
        summary = "暖纸衬线排版，几何书封与克制留白",
        layoutName = "单栏留白 + 细线分隔",
        composition = "内容优先的单栏编辑版式，以细线和留白替代重边框卡片",
        typographyDesc = "衬线主标题配克制正文，字阶对比鲜明",
        rhythmDesc = "宽裕页边距（20dp）与舒缓段距（18dp），视觉清透",
        actionPlacement = "内容区右下胶囊按钮，不抢夺主视觉",
        navigationStyle = "顶部细线下划线页签，无厚重底栏",
        density = "airy",
        isDarkCanvas = false,
        colors = VisualColorTokens(
            background = "#F7F3EC",
            surface = "#EFE8DC",
            surfaceAlt = "#E5DBC9",
            textPrimary = "#1B1714",
            textSecondary = "#524940",
            textMuted = "#756B60",
            accent = "#A63D22",
            onAccent = "#FFFDF9",
            border = "#CFC2AF",
            success = "#2B6B4A",
            warning = "#A06218",
            error = "#B03636",
            spinePalette = listOf("#8C2F1E", "#1F4B3E", "#243A59", "#9A6222"),
        ),
        typography = VisualTypographyTokens(
            fontFamily = "serif",
            fontKind = VisualFontKind.SERIF,
            displaySp = 26,
            headlineSp = 20,
            titleSp = 16,
            bodySp = 14,
            captionSp = 12,
            lineHeightRatio = 1.6,
        ),
        spacing = VisualSpacingTokens(
            pageHorizontalDp = 20,
            sectionGapDp = 18,
            itemGapDp = 12,
            cardPaddingDp = 16,
        ),
        radius = VisualRadiusTokens(
            cardDp = 12,
            buttonDp = 24,
            chipDp = 8,
            inputDp = 10,
        ),
    )

    val CalmUtility = VisualStylePreset(
        id = VISUAL_STYLE_CALM_UTILITY,
        name = "清霜效率",
        summary = "浅灰工具列表，紧凑排版与快捷操作",
        layoutName = "分段切换 + 紧凑列表 + 底部主按钮",
        composition = "高扫描效率的紧凑行式布局，条目规整、层级分明",
        typographyDesc = "无衬线清晰字阶，条目与状态对齐易读",
        rhythmDesc = "紧凑均衡（16dp 页边距 / 10dp 间距），单屏信息高效",
        actionPlacement = "底部全宽主按钮，单手高频触达",
        navigationStyle = "顶部紧凑分段条配合底部主操作栏",
        density = "structured",
        isDarkCanvas = false,
        colors = VisualColorTokens(
            background = "#F2F5F9",
            surface = "#FFFFFF",
            surfaceAlt = "#E6ECF4",
            textPrimary = "#131D28",
            textSecondary = "#475569",
            textMuted = "#6B7B8F",
            accent = "#1A5EC4",
            onAccent = "#FFFFFF",
            border = "#CBD5E1",
            success = "#1A7D52",
            warning = "#BA7214",
            error = "#C43535",
            spinePalette = listOf("#1B56B5", "#1C6E5B", "#3A4E6C", "#7A4F2B"),
        ),
        typography = VisualTypographyTokens(
            fontFamily = "sans-serif",
            fontKind = VisualFontKind.SANS,
            displaySp = 24,
            headlineSp = 18,
            titleSp = 15,
            bodySp = 14,
            captionSp = 12,
            lineHeightRatio = 1.45,
        ),
        spacing = VisualSpacingTokens(
            pageHorizontalDp = 16,
            sectionGapDp = 14,
            itemGapDp = 10,
            cardPaddingDp = 14,
        ),
        radius = VisualRadiusTokens(
            cardDp = 14,
            buttonDp = 12,
            chipDp = 10,
            inputDp = 10,
        ),
    )

    val ObsidianFocus = VisualStylePreset(
        id = VISUAL_STYLE_OBSIDIAN_FOCUS,
        name = "夜曜沉浸",
        summary = "深色聚焦舞台，大视觉焦点与悬浮操作",
        layoutName = "大视觉聚焦舞台 + 悬浮胶囊操作",
        composition = "深底聚焦舞台构图，突出当前主对象，次要项沉降到底部",
        typographyDesc = "无衬线高对比大字阶，暗光下清晰耐看",
        rhythmDesc = "大圆角分层（20dp）与克制留白，聚焦单一核心流",
        actionPlacement = "右下高对比亮色悬浮胶囊，触达直接",
        navigationStyle = "深色圆角悬浮胶囊切换条",
        density = "focused",
        isDarkCanvas = true,
        colors = VisualColorTokens(
            background = "#0F1216",
            surface = "#181E27",
            surfaceAlt = "#232B37",
            textPrimary = "#F4F6FA",
            textSecondary = "#A6B0C0",
            textMuted = "#7D8799",
            accent = "#2ED39A",
            onAccent = "#0A1410",
            border = "#2C3545",
            success = "#2ED39A",
            warning = "#F2B84B",
            error = "#F87171",
            spinePalette = listOf("#1D6B5A", "#2C4D7E", "#8A4636", "#584478"),
        ),
        typography = VisualTypographyTokens(
            fontFamily = "sans-serif",
            fontKind = VisualFontKind.SANS,
            displaySp = 28,
            headlineSp = 20,
            titleSp = 16,
            bodySp = 14,
            captionSp = 12,
            lineHeightRatio = 1.5,
        ),
        spacing = VisualSpacingTokens(
            pageHorizontalDp = 18,
            sectionGapDp = 16,
            itemGapDp = 12,
            cardPaddingDp = 16,
        ),
        radius = VisualRadiusTokens(
            cardDp = 20,
            buttonDp = 26,
            chipDp = 18,
            inputDp = 14,
        ),
    )

    val all: List<VisualStylePreset> = listOf(
        EditorialPaper,
        CalmUtility,
        ObsidianFocus,
    )
}

internal fun findVisualStyle(rawId: String?): VisualStylePreset? {
    val clean = rawId?.trim().orEmpty()
    if (clean.isEmpty()) return null
    return VisualDesignPresets.all.firstOrNull { it.id == clean }
}

internal fun recommendVisualStyle(
    projectName: String,
    description: String,
    keywords: String,
    features: List<String>,
    platform: String,
): VisualRecommendation {
    val domain = detectVisualDomain(
        projectName = projectName,
        description = description,
        keywords = keywords,
        features = features,
    )
    val featureLower = features.joinToString(" ").lowercase()
    val primaryCueText = listOf(features.joinToString(" "), projectName, keywords)
        .joinToString(" ")
        .lowercase()
    val fallbackCueText = description.lowercase()

    val focusImmersionCues = VisualCueLexicon.focusImmersion.matches(primaryCueText) ||
        (featureLower.isBlank() && VisualCueLexicon.focusImmersion.matches(fallbackCueText))
    val editorialCues = VisualCueLexicon.editorial.matches(primaryCueText) ||
        (featureLower.isBlank() && VisualCueLexicon.editorial.matches(fallbackCueText))

    return when (domain) {
        VisualDomain.BOOKSHELF -> VisualRecommendation(
            styleId = VISUAL_STYLE_EDITORIAL_PAPER,
            domain = domain,
            reason = "适合书架陈列，书封层次与留白更耐看",
        )

        VisualDomain.FINANCE -> VisualRecommendation(
            styleId = VISUAL_STYLE_CALM_UTILITY,
            domain = domain,
            reason = "适合记账录入，列表清晰易核对",
        )

        VisualDomain.STUDY -> when {
            focusImmersionCues -> VisualRecommendation(
                styleId = VISUAL_STYLE_OBSIDIAN_FOCUS,
                domain = domain,
                reason = "适合夜间专注，深底高对比少干扰",
            )

            editorialCues -> VisualRecommendation(
                styleId = VISUAL_STYLE_EDITORIAL_PAPER,
                domain = domain,
                reason = "适合文字摘录，舒展版式更耐读",
            )

            else -> VisualRecommendation(
                styleId = VISUAL_STYLE_CALM_UTILITY,
                domain = domain,
                reason = "适合学习工具，结构清晰易切换",
            )
        }

        VisualDomain.GENERAL -> when {
            focusImmersionCues -> VisualRecommendation(
                styleId = VISUAL_STYLE_OBSIDIAN_FOCUS,
                domain = domain,
                reason = "偏沉浸交互，深底聚焦核心区域",
            )

            editorialCues -> VisualRecommendation(
                styleId = VISUAL_STYLE_EDITORIAL_PAPER,
                domain = domain,
                reason = "偏内容记录，舒展留白更柔和",
            )

            platform.trim().equals("WEB", ignoreCase = true) || features.size >= 4 -> VisualRecommendation(
                styleId = VISUAL_STYLE_CALM_UTILITY,
                domain = domain,
                reason = "功能偏多，规整层级更清晰",
            )

            else -> VisualRecommendation(
                styleId = VISUAL_STYLE_CALM_UTILITY,
                domain = domain,
                reason = "通用工具默认推荐，结构规整清晰",
            )
        }
    }
}

private fun detectVisualDomain(
    projectName: String,
    description: String,
    keywords: String,
    features: List<String>,
): VisualDomain {
    // Priority 1: concrete confirmed features always override background or generic project names.
    detectDomainInText(features.joinToString(" "))?.let { return it }
    // Priority 2: project name & explicit keywords.
    detectDomainInText("$projectName $keywords")?.let { return it }
    // Priority 3: background description.
    detectDomainInText(description)?.let { return it }
    return VisualDomain.GENERAL
}

private fun detectDomainInText(rawText: String): VisualDomain? {
    val lower = rawText.lowercase().trim()
    if (lower.isEmpty()) return null
    val bookHits = VisualCueLexicon.bookshelf.countHits(lower)
    val financeHits = VisualCueLexicon.finance.countHits(lower)
    val studyHits = VisualCueLexicon.study.countHits(lower)
    val maxHits = maxOf(bookHits, financeHits, studyHits)
    if (maxHits == 0) return null
    return when {
        bookHits == maxHits -> VisualDomain.BOOKSHELF
        financeHits == maxHits -> VisualDomain.FINANCE
        else -> VisualDomain.STUDY
    }
}

private fun resolveScopeProfile(features: List<VisualFeatureRef>): VisualScopeProfile {
    val joined = features.joinToString(" ") { it.title }
    val lower = joined.lowercase()
    val hasSearch = VisualCueLexicon.searchIntent.matches(lower)
    val hasStats = VisualCueLexicon.resultStatsIntent.matches(lower)
    val hasProgress = VisualCueLexicon.capProgress.matches(lower)
    val hasExcerpt = VisualCueLexicon.capExcerpt.matches(lower)
    val hasAuthor = VisualCueLexicon.capAuthor.matches(lower)
    val hasCategory = VisualCueLexicon.capCategory.matches(lower)
    val hasScanOrIsbn = VisualCueLexicon.capScanOrIsbn.matches(lower)
    val hasBudget = VisualCueLexicon.capBudget.matches(lower)
    val hasAlert = VisualCueLexicon.capAlert.matches(lower)
    val hasPractice = VisualCueLexicon.capPractice.matches(lower)
    val hasMastery = VisualCueLexicon.capMastery.matches(lower)
    val hasRetry = VisualCueLexicon.capRetry.matches(lower)
    val hasTimer = VisualCueLexicon.capTimer.matches(lower)

    val cjkCount = joined.count { ch -> ch in '一'..'鿿' }
    val latinCount = joined.count { ch -> ch in 'A'..'Z' || ch in 'a'..'z' }
    val isEnglishPrimary = latinCount > 0 && cjkCount == 0

    return VisualScopeProfile(
        hasSearch = hasSearch,
        hasStats = hasStats,
        hasProgress = hasProgress,
        hasExcerpt = hasExcerpt,
        hasAuthor = hasAuthor,
        hasCategory = hasCategory,
        hasScanOrIsbn = hasScanOrIsbn,
        hasBudget = hasBudget,
        hasAlert = hasAlert,
        hasPractice = hasPractice,
        hasMastery = hasMastery,
        hasRetry = hasRetry,
        hasTimer = hasTimer,
        isEnglishPrimary = isEnglishPrimary,
    )
}

internal fun buildVisualDesignBlueprint(
    projectName: String,
    platform: String,
    description: String,
    keywords: String,
    style: VisualStylePreset,
    features: List<VisualFeatureRef>,
    pageSkill: PageSkillDto? = null,
): VisualDesignBlueprint {
    val safeName = cleanDesignLine(projectName).ifBlank { "未命名项目" }
    val recommendation = recommendVisualStyle(
        projectName = safeName,
        description = description,
        keywords = keywords,
        features = features.map { it.title },
        platform = platform,
    )
    val domain = recommendation.domain
    val scope = resolveScopeProfile(features)
    val skill = resolveVisualSkillProfile(pageSkill)
    val effectiveStyle = resolveEffectiveVisualStyle(style, skill)
    val effectiveSpacing = resolveEffectiveSpacing(effectiveStyle, skill)
    val effectiveRadius = resolveEffectiveRadius(effectiveStyle, skill)
    val effectiveNavigationStyle = resolveEffectiveNavigationStyle(effectiveStyle, skill)
    val effectiveActionPlacement = resolveEffectiveActionPlacement(effectiveStyle, skill)
    val pages = buildVisualPages(
        projectName = safeName,
        style = effectiveStyle,
        skill = skill,
        effectiveNavigationStyle = effectiveNavigationStyle,
        effectiveActionPlacement = effectiveActionPlacement,
        domain = domain,
        scope = scope,
        features = features,
    )
    val preview = buildVisualPreviewContent(
        projectName = safeName,
        domain = domain,
        scope = scope,
        features = features,
        pages = pages,
    )
    val reviewChecklist = buildReviewChecklist(
        style = effectiveStyle,
        skill = skill,
        effectiveNavigationStyle = effectiveNavigationStyle,
        effectiveActionPlacement = effectiveActionPlacement,
        effectiveRadius = effectiveRadius,
        domain = domain,
    )

    return VisualDesignBlueprint(
        projectName = safeName,
        platform = platform.trim().ifBlank { "ANDROID" },
        style = effectiveStyle,
        domain = domain,
        recommendation = recommendation,
        features = features,
        pages = pages,
        preview = preview,
        reviewChecklist = reviewChecklist,
        skill = skill,
        effectiveSpacing = effectiveSpacing,
        effectiveRadius = effectiveRadius,
        effectiveNavigationStyle = effectiveNavigationStyle,
        effectiveActionPlacement = effectiveActionPlacement,
    )
}

private fun buildVisualPages(
    projectName: String,
    style: VisualStylePreset,
    skill: VisualSkillProfile,
    effectiveNavigationStyle: String,
    effectiveActionPlacement: String,
    domain: VisualDomain,
    scope: VisualScopeProfile,
    features: List<VisualFeatureRef>,
): List<VisualPageSpec> {
    val homeFeatures = mutableListOf<VisualFeatureRef>()
    val actionFeatures = mutableListOf<VisualFeatureRef>()
    val resultFeatures = mutableListOf<VisualFeatureRef>()

    if (features.size == 1) {
        val single = features.first()
        homeFeatures += single
        actionFeatures += single
        resultFeatures += single
    } else if (features.isNotEmpty()) {
        features.forEach { f ->
            val lower = f.title.lowercase()
            val isStats = VisualCueLexicon.resultStatsIntent.matches(lower)
            val isAction = VisualCueLexicon.actionIntent.matches(lower)
            val isSearch = VisualCueLexicon.searchIntent.matches(lower)
            val isBrowse = VisualCueLexicon.homeBrowseIntent.matches(lower)

            when {
                isStats -> resultFeatures += f
                isAction -> actionFeatures += f
                isSearch && !isBrowse -> resultFeatures += f
                else -> homeFeatures += f
            }
        }
        if (homeFeatures.isEmpty()) {
            homeFeatures += features
        }
        if (actionFeatures.isEmpty()) {
            actionFeatures += features.firstOrNull { it !in resultFeatures && it !in homeFeatures }
                ?: features.firstOrNull { it !in resultFeatures }
                ?: features.first()
        }
        if (resultFeatures.isEmpty()) {
            resultFeatures += features.lastOrNull { it !in actionFeatures } ?: features.last()
        }
    }

    val resultMode = resolveResultMode(domain, scope, resultFeatures)
    val (homeTab, actionTab, resultTab) = resolveTabLabels(domain, scope, resultMode)

    val homeTitle = when (domain) {
        VisualDomain.BOOKSHELF -> "$projectName · 书架主页"
        VisualDomain.FINANCE -> "$projectName · 账本总览"
        VisualDomain.STUDY -> "$projectName · 学习主页"
        VisualDomain.GENERAL -> "$projectName · 首页"
    }
    val actionFeature = actionFeatures.firstOrNull()
    val resultFeature = resultFeatures.firstOrNull()
    val actionTitle = actionFeature?.let { "$actionTab · ${it.title}" } ?: when (domain) {
        VisualDomain.BOOKSHELF -> "书目录入"
        VisualDomain.FINANCE -> "快速记录"
        VisualDomain.STUDY -> "核心录入"
        VisualDomain.GENERAL -> "关键操作"
    }
    val resultTitle = resultFeature?.let { "$resultTab · ${it.title}" } ?: when (resultMode) {
        VisualResultMode.SEARCH -> "检索结果"
        VisualResultMode.STATS -> "统计汇总"
        VisualResultMode.RECORDS -> "结果与记录"
    }

    val homePattern = buildHomeLayoutPattern(
        style = style,
        skill = skill,
        effectiveNavigationStyle = effectiveNavigationStyle,
        effectiveActionPlacement = effectiveActionPlacement,
        domain = domain,
        scope = scope,
        homeTab = homeTab,
        actionTab = actionTab,
        resultTab = resultTab,
    )
    val actionPattern = buildActionLayoutPattern(
        style = style,
        skill = skill,
        effectiveActionPlacement = effectiveActionPlacement,
        domain = domain,
        scope = scope,
        actionFeature = actionFeature,
    )
    val resultPattern = buildResultLayoutPattern(
        skill = skill,
        domain = domain,
        scope = scope,
        resultMode = resultMode,
        resultFeature = resultFeature,
    )

    val isMaterial = skill.kind == VisualSkillKind.MATERIAL_3
    val homePrimaryAction = when (domain) {
        VisualDomain.BOOKSHELF -> if (isMaterial) {
            when (style.id) {
                VISUAL_STYLE_EDITORIAL_PAPER ->
                    "点选暖色书封切换当前书名，或点击右下 Material 3 大圆角按钮进入「$actionTab」"

                VISUAL_STYLE_CALM_UTILITY ->
                    "点选列表行高亮当前书目，或点击底部 Material 3 大圆角按钮进入「$actionTab」"

                else ->
                    "点选底部小封面切换聚焦大封面，或点击右下 Material 3 大圆角按钮进入「$actionTab」"
            }
        } else {
            when (style.id) {
                VISUAL_STYLE_EDITORIAL_PAPER -> "点选书封切换当前书名，或点击右下胶囊进入「$actionTab」"
                VISUAL_STYLE_CALM_UTILITY -> "点选列表行高亮当前书目，或点击底部按钮进入「$actionTab」"
                else -> "点选底部小封面切换聚焦大封面，或点击悬浮胶囊进入「$actionTab」"
            }
        }

        VisualDomain.FINANCE -> "点击主操作进入「$actionTab」"
        VisualDomain.STUDY -> "点击条目查看或进入「$actionTab」"
        VisualDomain.GENERAL -> actionFeature?.title?.let { "进入「$actionTab」（$it）" } ?: "进入主操作"
    }
    val actionPrimary = actionFeature?.let { "提交并保存（${it.id} ${it.title}）" } ?: "确认保存"
    val resultPrimary = when (resultMode) {
        VisualResultMode.SEARCH -> resultFeature?.let { "输入关键词执行检索（${it.id} ${it.title}）" } ?: "输入关键词检索"
        VisualResultMode.STATS -> resultFeature?.let { "查看并刷新汇总（${it.id} ${it.title}）" } ?: "查看汇总结果"
        VisualResultMode.RECORDS -> resultFeature?.let { "核对记录状态（${it.id} ${it.title}）" } ?: "核对本地记录"
    }

    val homeInteraction = when (domain) {
        VisualDomain.BOOKSHELF -> if (isMaterial) {
            when (style.id) {
                VISUAL_STYLE_EDITORIAL_PAPER ->
                    "点击书架上的暖色书封切换下方焦点书名并保持大圆角错落陈列；点击大圆角按钮直达「$actionTab」"

                VISUAL_STYLE_CALM_UTILITY ->
                    "点击紧凑列表行即时高亮对应书目与小封面，选中行显示色调底板；点击底部全宽大圆角按钮直达「$actionTab」"

                else ->
                    "点击底部小封面横排即时切换首屏聚焦大封面与粗体大字书名；点击大圆角按钮直达「$actionTab」"
            }
        } else {
            when (style.id) {
                VISUAL_STYLE_EDITORIAL_PAPER ->
                    "点击书架上的几何书封切换下方焦点书名并保持错落陈列；点击右下胶囊直达「$actionTab」"

                VISUAL_STYLE_CALM_UTILITY ->
                    "点击紧凑列表行即时高亮对应书目与小封面；点击底部全宽按钮直达「$actionTab」"

                else ->
                    "点击底部小封面横排即时切换首屏聚焦大封面与大字书名；点击悬浮胶囊直达「$actionTab」"
            }
        }

        else -> "点击列表条目即时高亮并展示已确认信息；切换页面保留当前数据状态"
    }
    val resultInteraction = when (resultMode) {
        VisualResultMode.SEARCH -> "输入或修改关键词时实时刷新匹配列表；点击清空立即恢复初始检索态或全部列表"
        VisualResultMode.STATS -> "切换条件或刷新时汇总数值平滑更新，与主页底层记录严格一致"
        VisualResultMode.RECORDS -> "保存或更新记录后列表即时同步，确保本地留存可核对"
    }

    val homeEmpty = when (domain) {
        VisualDomain.BOOKSHELF -> "书架空状态：展示素净书架插槽线与引导文案「书架还是空的，先录入第一本书」，附单一主按钮直达「$actionTab」"
        VisualDomain.FINANCE -> "暂无记录空状态：提示「当前暂无账目记录」，附单一主按钮直达「$actionTab」"
        VisualDomain.STUDY -> "暂无条目空状态：提示「当前还没有已保存的学习条目」，附单一主按钮直达「$actionTab」"
        VisualDomain.GENERAL -> "首次使用空状态：清晰说明当前暂无记录，并提供单一主按钮引导完成首条创建"
    }
    val actionEmpty = when {
        domain == VisualDomain.BOOKSHELF && isTitleOnlyBookshelf(scope) ->
            "未输入书名前主提交按钮置灰或点击后就地提示「请先输入书名」，不生成空白书目"

        else ->
            "未填写必填项前主提交按钮置灰或点击后高亮缺失字段提示，不产生空白脏记录"
    }
    val resultEmpty = when (resultMode) {
        VisualResultMode.SEARCH -> if (domain == VisualDomain.BOOKSHELF) {
            "无匹配空状态：清晰提示「未找到匹配的书名」，提供清空关键词或返回「$homeTab」入口，不出现空白屏"
        } else {
            "无匹配空状态：清晰提示「未找到匹配记录」，提供清空关键词或返回「$homeTab」入口"
        }

        VisualResultMode.STATS ->
            "无汇总数据时展示零值与友好空态引导（严禁出现除零错误或 NaN），引导返回「$actionTab」"

        VisualResultMode.RECORDS ->
            "暂无结果记录时展示清晰空态说明，引导返回「$actionTab」新增首条数据"
    }
    val resultError = when (resultMode) {
        VisualResultMode.SEARCH -> "本地检索失败时展示柔和错误条与「重试」按钮，保留当前输入关键词且不影响已保存数据"
        else -> "结果读取或处理失败时展示清晰错误提示与「重试」操作，已保存的原始记录不受影响"
    }

    return listOf(
        VisualPageSpec(
            index = 0,
            id = "home",
            tabLabel = homeTab,
            title = homeTitle,
            purpose = "承载首屏浏览、已保存内容展示与核心操作直达入口",
            layoutPattern = homePattern,
            featureRefs = homeFeatures.distinctBy { it.id },
            primaryAction = homePrimaryAction,
            interactionFeedback = homeInteraction,
            emptyState = homeEmpty,
            errorState = "本地数据读取失败时展示柔和顶部错误条（说明原因并提供「重试」按钮），不白屏、不丢失用户输入",
        ),
        VisualPageSpec(
            index = 1,
            id = "action",
            tabLabel = actionTab,
            title = actionTitle,
            purpose = "承载已确认的新增、录入或核心交互闭环",
            layoutPattern = actionPattern,
            featureRefs = actionFeatures.distinctBy { it.id },
            primaryAction = actionPrimary,
            interactionFeedback = "提交后按钮进入短暂加载态，本地落盘成功后展示明确成功提示并即时刷新「$homeTab」数据",
            emptyState = actionEmpty,
            errorState = "空输入、非法值或本地写入失败时在输入区附近就地给出明确中文原因，保留已填内容供直接修正重试",
        ),
        VisualPageSpec(
            index = 2,
            id = "result",
            tabLabel = resultTab,
            title = resultTitle,
            purpose = when (resultMode) {
                VisualResultMode.SEARCH -> "承载按条件检索的实时匹配结果与无匹配空态反馈"
                VisualResultMode.STATS -> "承载已确认范围的统计汇总与本地留存核对"
                VisualResultMode.RECORDS -> "承载操作结果回显与本地数据核对"
            },
            layoutPattern = resultPattern,
            featureRefs = resultFeatures.distinctBy { it.id },
            primaryAction = resultPrimary,
            interactionFeedback = resultInteraction,
            emptyState = resultEmpty,
            errorState = resultError,
        ),
    )
}

private fun resolveResultMode(
    domain: VisualDomain,
    scope: VisualScopeProfile,
    resultFeatures: List<VisualFeatureRef>,
): VisualResultMode {
    val resultLower = resultFeatures.joinToString(" ") { it.title }.lowercase()
    val resultIsSearch = VisualCueLexicon.searchIntent.matches(resultLower)
    val resultIsStats = VisualCueLexicon.resultStatsIntent.matches(resultLower)
    return when {
        resultIsSearch && !resultIsStats -> VisualResultMode.SEARCH
        resultIsStats -> VisualResultMode.STATS
        scope.hasSearch && !scope.hasStats && !scope.hasProgress && !scope.hasMastery -> VisualResultMode.SEARCH
        scope.hasStats || (domain == VisualDomain.BOOKSHELF && scope.hasProgress) || (domain == VisualDomain.STUDY && scope.hasMastery) ->
            VisualResultMode.STATS
        else -> VisualResultMode.RECORDS
    }
}

private fun resolveTabLabels(
    domain: VisualDomain,
    scope: VisualScopeProfile,
    resultMode: VisualResultMode,
): Triple<String, String, String> = when (domain) {
    VisualDomain.BOOKSHELF -> {
        val resultTab = when {
            resultMode == VisualResultMode.SEARCH -> "检索"
            scope.hasExcerpt -> "摘录"
            scope.hasProgress -> "进度"
            scope.hasStats -> "汇总"
            else -> "书目"
        }
        Triple("书架", "录入", resultTab)
    }

    VisualDomain.FINANCE -> {
        val resultTab = when (resultMode) {
            VisualResultMode.SEARCH -> "检索"
            VisualResultMode.STATS -> "汇总"
            VisualResultMode.RECORDS -> "明细"
        }
        Triple("账本", "记一笔", resultTab)
    }

    VisualDomain.STUDY -> {
        val homeTab = when {
            scope.hasTimer -> "专注"
            scope.hasRetry -> "复习"
            else -> "学习"
        }
        val actionTab = when {
            scope.hasTimer -> "计时"
            scope.hasPractice -> "练习"
            else -> "录入"
        }
        val resultTab = when {
            resultMode == VisualResultMode.SEARCH -> "检索"
            scope.hasMastery -> "掌握"
            resultMode == VisualResultMode.STATS -> "复盘"
            else -> "记录"
        }
        Triple(homeTab, actionTab, resultTab)
    }

    VisualDomain.GENERAL -> {
        val resultTab = when (resultMode) {
            VisualResultMode.SEARCH -> "检索"
            VisualResultMode.STATS -> "汇总"
            VisualResultMode.RECORDS -> "结果"
        }
        Triple("首页", "操作", resultTab)
    }
}

private fun isTitleOnlyBookshelf(scope: VisualScopeProfile): Boolean =
    !scope.hasAuthor && !scope.hasCategory && !scope.hasProgress && !scope.hasExcerpt && !scope.hasScanOrIsbn

private fun buildHomeLayoutPattern(
    style: VisualStylePreset,
    skill: VisualSkillProfile,
    effectiveNavigationStyle: String,
    effectiveActionPlacement: String,
    domain: VisualDomain,
    scope: VisualScopeProfile,
    homeTab: String,
    actionTab: String,
    resultTab: String,
): String {
    val navLead = when (skill.navigationChrome) {
        VisualNavigationChrome.M3_BOTTOM_INDICATOR_BAR -> "底部采用 Material 3 活动指示器标签栏切换「$homeTab」「$actionTab」「$resultTab」"
        VisualNavigationChrome.IOS_FLOATING_GLASS_SEGMENT -> "顶部采用 iOS 浮动半透明液态玻璃分段胶囊切换「$homeTab」「$actionTab」「$resultTab」"
        VisualNavigationChrome.PRESET_NATIVE -> style.navigationStyle
    }
    val actionCue = when (skill.buttonChrome) {
        VisualButtonChrome.M3_FILLED_ROUNDED_RECT -> "配 Material 3 大圆角实心按钮直达「$actionTab」"
        VisualButtonChrome.IOS_GLASS_CAPSULE -> "配 iOS 悬浮液态玻璃胶囊按钮直达「$actionTab」"
        VisualButtonChrome.PRESET_NATIVE -> when (style.id) {
            VISUAL_STYLE_EDITORIAL_PAPER -> "右下轻胶囊直达「$actionTab」"
            VISUAL_STYLE_CALM_UTILITY -> "底部全宽主按钮直达「$actionTab」"
            else -> "右下亮色悬浮胶囊直达「$actionTab」"
        }
    }
    return when (domain) {
        VisualDomain.BOOKSHELF -> buildString {
            if (skill.kind == VisualSkillKind.MATERIAL_3) {
                when (style.id) {
                    VISUAL_STYLE_EDITORIAL_PAPER -> {
                        append("Material 3 Expressive 书架陈列：明亮浅蓝白底上错落陈列暖色几何书封插图，书封以 Material 3 大圆角卡片与书架托板承载，当前选中书名配色调底板与粗体大字")
                        if (scope.hasProgress) append("及已确认的阅读进度")
                        if (scope.hasExcerpt) append("与已确认的摘录")
                        append("；导航采用$navLead，$actionCue，仅呈现已确认字段。")
                    }

                    VISUAL_STYLE_CALM_UTILITY -> {
                        append("Material 3 Expressive 紧凑书目列表：薄荷青绿点缀的小封面缩略图配清晰书名大圆角行式列表，选中行使用色调底板高亮，便于快速扫读")
                        if (scope.hasProgress) append("并展示已确认的阅读进度")
                        if (scope.hasExcerpt) append("及已确认摘录")
                        append("；导航采用$navLead，$actionCue，仅呈现已确认字段。")
                    }

                    else -> {
                        append("深蓝紫 Material 3 Expressive 聚焦舞台：首屏以当前选中书目的暖色大封面与高对比粗体大字书名为视觉中心，下方以紧凑小封面横排供切换")
                        if (scope.hasProgress) append("并展示已确认的阅读进度")
                        if (scope.hasExcerpt) append("及已确认摘录")
                        append("；导航采用$navLead，$actionCue，仅呈现已确认字段。")
                    }
                }
            } else {
                when (style.id) {
                    VISUAL_STYLE_EDITORIAL_PAPER -> {
                        append("出版物书架陈列：主体以几何线条图形、色块与错落高度的书封立于书架托板上，留白克制、字号对比鲜明，下方以细竖线突出当前选中书名")
                        if (scope.hasProgress) append("及已确认的阅读进度")
                        if (scope.hasExcerpt) append("与已确认的摘录")
                        append("；导航采用$navLead，$actionCue，仅呈现已确认字段。")
                    }

                    VISUAL_STYLE_CALM_UTILITY -> {
                        append("紧凑行式书目列表：主体以小封面缩略图配清晰书名的紧凑行式列表呈现，细线分隔便于快速扫读")
                        if (scope.hasProgress) append("并展示已确认的阅读进度")
                        if (scope.hasExcerpt) append("及已确认摘录")
                        append("；导航采用$navLead，$actionCue，仅呈现已确认字段。")
                    }

                    else -> {
                        append("深底大封面聚焦舞台：首屏以当前选中书目的大封面与高对比大字书名为视觉中心，下方以紧凑小封面横排供切换")
                        if (scope.hasProgress) append("并展示已确认的阅读进度")
                        if (scope.hasExcerpt) append("及已确认摘录")
                        append("；导航采用$navLead，$actionCue，仅呈现已确认字段。")
                    }
                }
            }
        }

        VisualDomain.FINANCE -> buildString {
            append("简洁账本列表：顶部标题")
            if (scope.hasStats) append("与收支概览")
            if (scope.hasCategory) append("、分类筛选")
            append("，主体按条目清晰展示已确认记录并直达「$actionTab」；内容遵循「${style.name}」${style.composition}，导航与主按钮遵循$effectiveNavigationStyle 与$effectiveActionPlacement。")
        }

        VisualDomain.STUDY -> buildString {
            append("清晰学习主页：顶部标题与当前核心状态，主体围绕已确认功能展示条目列表并直达「$actionTab」与「$resultTab」")
            append("；内容遵循「${style.name}」${style.composition}，导航与主按钮遵循$effectiveNavigationStyle 与$effectiveActionPlacement。")
        }

        VisualDomain.GENERAL ->
            "顶部项目标题与状态概览 + 围绕已确认功能组织的核心条目列表，直达「$actionTab」与「$resultTab」；内容遵循「${style.name}」${style.composition}，导航与主按钮遵循$effectiveNavigationStyle 与$effectiveActionPlacement。"
    }
}

private fun buildActionLayoutPattern(
    style: VisualStylePreset,
    skill: VisualSkillProfile,
    effectiveActionPlacement: String,
    domain: VisualDomain,
    scope: VisualScopeProfile,
    actionFeature: VisualFeatureRef?,
): String {
    val inputCue = when (skill.inputChrome) {
        VisualInputChrome.M3_OUTLINED_FIELD -> "输入控件采用 Material 3 描边浮动标签样式"
        VisualInputChrome.IOS_FROSTED_INSET_FIELD -> "输入控件采用 iOS 半透明玻璃柔和圆角样式"
        VisualInputChrome.PRESET_NATIVE -> ""
    }
    val inputSuffix = if (inputCue.isNotEmpty()) "；$inputCue" else ""
    return when (domain) {
        VisualDomain.BOOKSHELF -> {
            val fields = buildList {
                add("书名")
                if (scope.hasAuthor) add("作者")
                if (scope.hasCategory) add("分类")
                if (scope.hasScanOrIsbn) add("扫码/ISBN")
            }
            val fieldDesc = if (fields.size == 1) {
                "仅保留单个「书名」输入框与确认保存操作，不附加额外必填字段"
            } else {
                "围绕已确认字段（${fields.joinToString("、")}）组织精简输入区"
            }
            "简洁录入画布：$fieldDesc$inputSuffix；$effectiveActionPlacement。"
        }

        VisualDomain.FINANCE -> {
            val extras = buildList {
                if (scope.hasCategory) add("分类选择")
                if (scope.hasBudget) add("预算关联")
            }
            val extraText = if (extras.isNotEmpty()) "与${extras.joinToString("、")}" else ""
            "精简记账输入区：围绕已确认功能${actionFeature?.let { "「${it.title}」" }.orEmpty()}提供核心输入$extraText，减少无关步骤$inputSuffix；$effectiveActionPlacement。"
        }

        VisualDomain.STUDY -> {
            val focusPart = when {
                scope.hasTimer -> "聚焦计时控制与当前任务确认区"
                scope.hasPractice -> "聚焦单条练习输入与即时反馈区"
                else -> "聚焦已确认功能${actionFeature?.let { "「${it.title}」" }.orEmpty()}的精简录入区"
            }
            "$focusPart，仅保留已确认交互元素$inputSuffix；$effectiveActionPlacement。"
        }

        VisualDomain.GENERAL ->
            "聚焦单一主任务${actionFeature?.let { "「${it.title}」" }.orEmpty()}的精简输入与操作区，减少无关字段$inputSuffix；$effectiveActionPlacement。"
    }
}

private fun buildResultLayoutPattern(
    skill: VisualSkillProfile,
    domain: VisualDomain,
    scope: VisualScopeProfile,
    resultMode: VisualResultMode,
    resultFeature: VisualFeatureRef?,
): String {
    val searchBarCue = when (skill.inputChrome) {
        VisualInputChrome.M3_OUTLINED_FIELD -> "顶部 Material 3 描边搜索框"
        VisualInputChrome.IOS_FROSTED_INSET_FIELD -> "顶部 iOS 半透明玻璃胶囊搜索条"
        VisualInputChrome.PRESET_NATIVE -> "顶部搜索输入框"
    }
    return when (resultMode) {
        VisualResultMode.SEARCH -> when (domain) {
            VisualDomain.BOOKSHELF ->
                "${searchBarCue}（书名检索）+ 实时匹配书目列表（仅展示已确认书名字段）+ 无匹配时清晰空状态提示与清空入口，不新增额外模块。"

            else ->
                "${searchBarCue}（关键词检索）+ 实时匹配结果列表（对应${resultFeature?.let { "${it.id} ${it.title}" } ?: "已确认检索功能"}）+ 无匹配时清晰空状态提示。"
        }

        VisualResultMode.STATS -> when (domain) {
            VisualDomain.BOOKSHELF -> buildString {
                val parts = buildList {
                    if (scope.hasProgress) add("阅读进度概览")
                    if (scope.hasExcerpt) add("已保存摘录列表")
                    if (isEmpty()) add("书目统计汇总")
                }
                append("${parts.joinToString("与")}，保持清晰留白，严格贴合已确认范围。")
            }

            VisualDomain.FINANCE -> buildString {
                val parts = buildList {
                    add("已确认维度的收支汇总")
                    if (scope.hasCategory) add("分类分布")
                    if (scope.hasBudget) add("预算对比")
                    if (scope.hasAlert) add("超支提醒")
                }
                append("${parts.joinToString(" + ")}，数字对齐易扫读，不附加未确认功能。")
            }

            VisualDomain.STUDY -> buildString {
                val parts = buildList {
                    if (scope.hasMastery) add("已确认掌握统计")
                    if (scope.hasRetry) add("待复习条目列表")
                    if (isEmpty()) add("学习记录汇总")
                }
                append("${parts.joinToString(" + ")}，反馈直观且严格贴合已确认范围。")
            }

            VisualDomain.GENERAL ->
                "操作结果回显与已确认汇总视图，确保数据与首页记录严格一致。"
        }

        VisualResultMode.RECORDS ->
            "已保存记录核对列表（对应${resultFeature?.let { "${it.id} ${it.title}" } ?: "已确认功能"}），清晰展示落盘状态与返回入口。"
    }
}

private fun buildVisualPreviewContent(
    projectName: String,
    domain: VisualDomain,
    scope: VisualScopeProfile,
    features: List<VisualFeatureRef>,
    pages: List<VisualPageSpec>,
): VisualPreviewContent {
    val actionPage = pages.getOrNull(1)
    val resultPage = pages.getOrNull(2)
    val primaryActionRef = actionPage?.featureRefs?.firstOrNull()
    val primaryResultRef = resultPage?.featureRefs?.firstOrNull()
    val demoDisclaimer = "以下示例数据仅为排版演示，不作为新增字段或开发指令"

    return when (domain) {
        VisualDomain.BOOKSHELF -> buildBookshelfPreview(
            projectName = projectName,
            scope = scope,
            primaryActionRef = primaryActionRef,
            primaryResultRef = primaryResultRef,
            resultMode = resolveResultMode(domain, scope, resultPage?.featureRefs.orEmpty()),
            demoDisclaimer = demoDisclaimer,
        )

        VisualDomain.FINANCE -> buildFinancePreview(
            projectName = projectName,
            scope = scope,
            features = features,
            primaryActionRef = primaryActionRef,
            primaryResultRef = primaryResultRef,
            resultMode = resolveResultMode(domain, scope, resultPage?.featureRefs.orEmpty()),
            demoDisclaimer = demoDisclaimer,
        )

        VisualDomain.STUDY -> buildStudyPreview(
            projectName = projectName,
            scope = scope,
            features = features,
            primaryActionRef = primaryActionRef,
            primaryResultRef = primaryResultRef,
            resultMode = resolveResultMode(domain, scope, resultPage?.featureRefs.orEmpty()),
            demoDisclaimer = demoDisclaimer,
        )

        VisualDomain.GENERAL -> buildGeneralPreview(
            projectName = projectName,
            scope = scope,
            features = features,
            pages = pages,
            primaryActionRef = primaryActionRef,
            primaryResultRef = primaryResultRef,
            resultMode = resolveResultMode(domain, scope, resultPage?.featureRefs.orEmpty()),
            demoDisclaimer = demoDisclaimer,
        )
    }
}

private fun buildBookshelfPreview(
    projectName: String,
    scope: VisualScopeProfile,
    primaryActionRef: VisualFeatureRef?,
    primaryResultRef: VisualFeatureRef?,
    resultMode: VisualResultMode,
    demoDisclaimer: String,
): VisualPreviewContent {
    val titles = if (scope.isEnglishPrimary) {
        listOf("Dune", "1984", "Emma", "Jane Eyre")
    } else {
        listOf("小王子", "边城", "茶馆", "围城")
    }
    val sampleAuthors = listOf("示例作者 A", "示例作者 B", "示例作者 C", "示例作者 D")
    val sampleProgress = listOf(72, 45, 100, 24)
    val sampleTags = listOf("示例组 A", "示例组 B", "示例组 C", "示例组 D")
    val heights = listOf(1.0f, 0.84f, 0.94f, 0.88f)

    val books = titles.mapIndexed { idx, title ->
        VisualPreviewBookItem(
            title = title,
            author = if (scope.hasAuthor) sampleAuthors[idx] else null,
            progressPercent = if (scope.hasProgress) sampleProgress[idx] else null,
            tag = if (scope.hasCategory) sampleTags[idx] else null,
            spineColorIndex = idx,
            heightFactor = heights[idx],
            isDemo = true,
        )
    }

    val sampleQuery = if (scope.isEnglishPrimary) "Dune" else "边城"
    val matchedTitles = books.map { it.title }.filter { it.contains(sampleQuery, ignoreCase = true) }
        .ifEmpty { listOf(books.first().title) }

    val searchDemo = if (resultMode == VisualResultMode.SEARCH) {
        VisualPreviewSearchDemo(
            queryPlaceholder = "输入书名关键词",
            sampleQuery = sampleQuery,
            matchedTitles = matchedTitles,
            emptyQueryHint = "输入书名关键词开始搜索",
            noMatchMessage = "未找到匹配书名",
        )
    } else {
        null
    }

    val titleOnly = isTitleOnlyBookshelf(scope)
    val actionPrompt = "录入新书"
    val actionSubmitLabel = if (titleOnly) "保存书名" else "保存到书架"
    val actionFeedbackText = "已保存至书架"

    val resultHeadline = when (resultMode) {
        VisualResultMode.SEARCH -> "搜索书架"
        VisualResultMode.STATS -> when {
            scope.hasExcerpt -> "已保存摘录"
            scope.hasProgress -> "阅读进度"
            else -> "书目汇总"
        }

        VisualResultMode.RECORDS -> "已保存书目"
    }
    val resultSummary = when (resultMode) {
        VisualResultMode.SEARCH -> ""
        VisualResultMode.STATS -> primaryResultRef?.title ?: ""
        VisualResultMode.RECORDS -> ""
    }

    val entries = buildList {
        if (scope.hasExcerpt) {
            add(
                VisualPreviewEntry(
                    title = "摘录片段示例",
                    meta = formatBookDisplayTitle(books.first().title),
                    value = "摘录",
                    status = "摘录",
                ),
            )
        } else {
            books.take(2).forEachIndexed { idx, book ->
                add(
                    VisualPreviewEntry(
                        title = formatBookDisplayTitle(book.title),
                        meta = book.author.orEmpty(),
                        value = book.progressPercent?.let { "$it%" } ?: "",
                        status = if (idx == 0) "在架" else "",
                    ),
                )
            }
        }
    }

    val metricBars = if (resultMode == VisualResultMode.STATS) {
        if (scope.hasProgress) {
            books.take(3).map { it.title to ((it.progressPercent ?: 50) / 100f) }
        } else {
            listOf("示例项 A" to 0.72f, "示例项 B" to 0.48f)
        }
    } else {
        emptyList()
    }

    return VisualPreviewContent(
        homeHeader = projectName,
        homeSubline = "${books.size} 本藏书",
        demoDisclaimer = demoDisclaimer,
        actionPrompt = actionPrompt,
        actionInputLabel = "书名",
        actionInputPlaceholder = "输入书名，如 ${books.first().title}",
        actionSubmitLabel = actionSubmitLabel,
        actionFeedbackText = actionFeedbackText,
        showQuickTags = scope.hasCategory,
        quickTags = if (scope.hasCategory) listOf("示例组 A", "示例组 B", "示例组 C") else emptyList(),
        resultMode = resultMode,
        resultHeadline = resultHeadline,
        resultSummary = resultSummary,
        searchDemo = searchDemo,
        books = books,
        showBookExcerpt = scope.hasExcerpt,
        entries = entries,
        metricBars = metricBars,
    )
}

private fun buildFinancePreview(
    projectName: String,
    scope: VisualScopeProfile,
    features: List<VisualFeatureRef>,
    primaryActionRef: VisualFeatureRef?,
    primaryResultRef: VisualFeatureRef?,
    resultMode: VisualResultMode,
    demoDisclaimer: String,
): VisualPreviewContent {
    val entries = if (features.isNotEmpty()) {
        features.take(3).mapIndexed { idx, ref ->
            VisualPreviewEntry(
                title = ref.title,
                meta = "${ref.id} · 排版演示条目",
                value = if (idx == 0) "示例 ¥18.5" else "已映射",
                status = "示例",
            )
        }
    } else {
        listOf(
            VisualPreviewEntry("示例支出 A（仅排版演示）", "示例日期", "-¥18.50", "示例"),
            VisualPreviewEntry("示例支出 B（仅排版演示）", "示例日期", "-¥12.00", "示例"),
        )
    }

    val sampleQuery = if (scope.isEnglishPrimary) "Lunch" else "餐费"
    val searchDemo = if (resultMode == VisualResultMode.SEARCH) {
        VisualPreviewSearchDemo(
            queryPlaceholder = "输入账目关键词",
            sampleQuery = sampleQuery,
            matchedTitles = listOf("示例记录 · $sampleQuery（仅排版演示）"),
            emptyQueryHint = "输入关键词查找账目记录",
            noMatchMessage = "未找到匹配的账目记录，可清空关键词重试",
        )
    } else {
        null
    }

    val metricBars = if (resultMode == VisualResultMode.STATS) {
        if (scope.hasCategory) {
            listOf("示例类 A" to 0.62f, "示例类 B" to 0.24f, "示例类 C" to 0.14f)
        } else {
            listOf("示例汇总 A" to 0.68f, "示例汇总 B" to 0.32f)
        }
    } else {
        emptyList()
    }

    return VisualPreviewContent(
        homeHeader = projectName,
        homeSubline = if (features.isNotEmpty()) "首版 ${features.size} 项功能 · 排版演示" else "账本排版演示（以确认功能为准）",
        demoDisclaimer = demoDisclaimer,
        actionPrompt = primaryActionRef?.let { "${it.id} · ${it.title}" } ?: "快速记录一笔账目",
        actionInputLabel = "金额与说明",
        actionInputPlaceholder = "示例输入：¥18.50（仅排版演示）",
        actionSubmitLabel = "保存记录",
        actionFeedbackText = "排版演示：已记入本地示例账本",
        showQuickTags = scope.hasCategory,
        quickTags = if (scope.hasCategory) listOf("示例类 A", "示例类 B", "示例类 C") else emptyList(),
        resultMode = resultMode,
        resultHeadline = when (resultMode) {
            VisualResultMode.SEARCH -> "账目检索"
            VisualResultMode.STATS -> "收支汇总"
            VisualResultMode.RECORDS -> "已存明细"
        },
        resultSummary = primaryResultRef?.let { "${it.id} · ${it.title}" } ?: "示例汇总仅作排版演示",
        searchDemo = searchDemo,
        books = emptyList(),
        showBookExcerpt = false,
        entries = entries,
        metricBars = metricBars,
    )
}

private fun buildStudyPreview(
    projectName: String,
    scope: VisualScopeProfile,
    features: List<VisualFeatureRef>,
    primaryActionRef: VisualFeatureRef?,
    primaryResultRef: VisualFeatureRef?,
    resultMode: VisualResultMode,
    demoDisclaimer: String,
): VisualPreviewContent {
    val entries = if (features.isNotEmpty()) {
        features.take(3).mapIndexed { idx, ref ->
            VisualPreviewEntry(
                title = ref.title,
                meta = "${ref.id} · 已确认学习功能",
                value = if (idx == 0) "优先" else "已映射",
                status = "核心",
            )
        }
    } else {
        listOf(
            VisualPreviewEntry("示例学习条目 A（仅排版演示）", "本地留存示例", "示例", "示例"),
            VisualPreviewEntry("示例学习条目 B（仅排版演示）", "本地留存示例", "示例", "示例"),
        )
    }

    val sampleQuery = if (scope.isEnglishPrimary) "Unit 1" else "章节一"
    val searchDemo = if (resultMode == VisualResultMode.SEARCH) {
        VisualPreviewSearchDemo(
            queryPlaceholder = "输入学习条目关键词",
            sampleQuery = sampleQuery,
            matchedTitles = listOf("示例条目 · $sampleQuery（仅排版演示）"),
            emptyQueryHint = "输入关键词检索已保存条目",
            noMatchMessage = "未找到匹配条目，可清空关键词重试",
        )
    } else {
        null
    }

    val metricBars = if (resultMode == VisualResultMode.STATS) {
        val barLabels = features.take(3).mapIndexed { idx, ref ->
            ref.title.take(6) to (0.76f - idx * 0.20f).coerceAtLeast(0.26f)
        }
        barLabels.ifEmpty { listOf("示例进度 A" to 0.72f, "示例进度 B" to 0.44f) }
    } else {
        emptyList()
    }

    val submitLabel = when {
        scope.hasTimer -> "开始计时"
        scope.hasPractice -> "提交练习"
        else -> "保存记录"
    }

    return VisualPreviewContent(
        homeHeader = projectName,
        homeSubline = if (features.isNotEmpty()) "首版 ${features.size} 项功能 · 排版演示" else "学习排版演示（以确认功能为准）",
        demoDisclaimer = demoDisclaimer,
        actionPrompt = primaryActionRef?.let { "${it.id} · ${it.title}" } ?: "执行核心学习操作",
        actionInputLabel = if (scope.hasTimer) "本次专注主题" else "学习内容",
        actionInputPlaceholder = "示例内容（仅排版演示）",
        actionSubmitLabel = submitLabel,
        actionFeedbackText = "排版演示：已更新当前学习视图",
        showQuickTags = scope.hasCategory,
        quickTags = if (scope.hasCategory) listOf("示例组 A", "示例组 B", "示例组 C") else emptyList(),
        resultMode = resultMode,
        resultHeadline = when (resultMode) {
            VisualResultMode.SEARCH -> "条目检索"
            VisualResultMode.STATS -> if (scope.hasMastery) "掌握汇总" else "学习复盘"
            VisualResultMode.RECORDS -> "已存记录"
        },
        resultSummary = primaryResultRef?.let { "${it.id} · ${it.title}" } ?: "示例内容仅作排版演示",
        searchDemo = searchDemo,
        books = emptyList(),
        showBookExcerpt = false,
        entries = entries,
        metricBars = metricBars,
    )
}

private fun buildGeneralPreview(
    projectName: String,
    scope: VisualScopeProfile,
    features: List<VisualFeatureRef>,
    pages: List<VisualPageSpec>,
    primaryActionRef: VisualFeatureRef?,
    primaryResultRef: VisualFeatureRef?,
    resultMode: VisualResultMode,
    demoDisclaimer: String,
): VisualPreviewContent {
    val dynamicEntries = if (features.isNotEmpty()) {
        features.take(3).mapIndexed { index, ref ->
            val statusLabel = when (index) {
                0 -> "核心"
                1 -> "高频"
                else -> "就绪"
            }
            VisualPreviewEntry(
                title = ref.title,
                meta = "${ref.id} · 已确认功能",
                value = if (index == 0) "优先" else "已映射",
                status = statusLabel,
            )
        }
    } else {
        listOf(
            VisualPreviewEntry("示例条目 A（仅排版演示）", "填写首版功能后自动映射", "示例", "示例"),
            VisualPreviewEntry("示例条目 B（仅排版演示）", "填写首版功能后自动映射", "示例", "示例"),
        )
    }

    val sampleQuery = if (scope.isEnglishPrimary) "Item" else "示例"
    val searchDemo = if (resultMode == VisualResultMode.SEARCH) {
        VisualPreviewSearchDemo(
            queryPlaceholder = "输入检索关键词",
            sampleQuery = sampleQuery,
            matchedTitles = listOf(dynamicEntries.first().title),
            emptyQueryHint = "输入关键词执行检索",
            noMatchMessage = "未找到匹配记录，可清空关键词重试",
        )
    } else {
        null
    }

    val dynamicBars = if (resultMode == VisualResultMode.STATS) {
        if (features.isNotEmpty()) {
            features.take(3).mapIndexed { idx, ref ->
                ref.title.take(6) to (0.82f - idx * 0.22f).coerceAtLeast(0.28f)
            }
        } else {
            listOf("示例项 A" to 0.78f, "示例项 B" to 0.52f)
        }
    } else {
        emptyList()
    }

    return VisualPreviewContent(
        homeHeader = projectName,
        homeSubline = if (features.isNotEmpty()) {
            "首版 ${features.size} 项核心功能"
        } else {
            "本地排版演示 · 填写首版功能后自动映射"
        },
        demoDisclaimer = demoDisclaimer,
        actionPrompt = primaryActionRef?.let { "${it.id} · ${it.title}" } ?: (pages.getOrNull(1)?.title ?: "执行核心操作"),
        actionInputLabel = "核心内容",
        actionInputPlaceholder = "输入内容（仅排版演示）",
        actionSubmitLabel = "确认提交",
        actionFeedbackText = "排版演示：操作已生效并更新当前视图",
        showQuickTags = scope.hasCategory,
        quickTags = if (scope.hasCategory) listOf("示例类 A", "示例类 B", "示例类 C") else emptyList(),
        resultMode = resultMode,
        resultHeadline = pages.getOrNull(2)?.tabLabel?.let { "${it}视图" } ?: "结果与状态",
        resultSummary = primaryResultRef?.let { "${it.id} · ${it.title}" } ?: "所有变更实时反馈并本地留存",
        searchDemo = searchDemo,
        books = emptyList(),
        showBookExcerpt = false,
        entries = dynamicEntries,
        metricBars = dynamicBars,
    )
}

private fun buildReviewChecklist(
    style: VisualStylePreset,
    skill: VisualSkillProfile,
    effectiveNavigationStyle: String,
    effectiveActionPlacement: String,
    effectiveRadius: VisualRadiusTokens,
    domain: VisualDomain,
): List<String> = buildList {
    add("色板与对比度严格使用 design/tokens.json（${style.name}：背景 ${style.colors.background}、主文 ${style.colors.textPrimary}、强调 ${style.colors.accent}），不混用已被覆盖的旧默认色板。")
    add("杜绝卡片套卡片与机械套模板：${style.composition}。")
    add("导航与组件体系严格遵循设计 Skill「${skill.displayName}（${skill.kind.label}）」：$effectiveNavigationStyle；${skill.buttonChrome.label}（${effectiveRadius.buttonDp}dp）；${skill.inputChrome.label}（${effectiveRadius.inputDp}dp），不与视觉预设的内容布局/配色互相覆盖。")
    if (skill.kind == VisualSkillKind.MATERIAL_3) {
        add("Material 3 Expressive 组件验收：主按钮采用 ${effectiveRadius.buttonDp}dp 大圆角实心按钮；选中项与选中行使用色调选中底板（secondaryContainer）而非高饱和整行填充；字阶对比清晰（标题 ${style.typography.titleSp}sp / 正文 ${style.typography.bodySp}sp，字重 600–700）；表面以色阶层次组织，液态玻璃仅属于 iOS Skill，Material 页面不使用玻璃或模糊浮层。")
    }
    if (domain == VisualDomain.BOOKSHELF) {
        val bookshelfRule = if (skill.kind == VisualSkillKind.MATERIAL_3) {
            when (style.id) {
                VISUAL_STYLE_EDITORIAL_PAPER ->
                    "书架页须呈现暖色书封插图错落陈列，选中书目以 Material 3 色调选中底板与大圆角容器托起，保留阅读氛围，严禁退化为机械数字指标卡或生硬表单框。"
                VISUAL_STYLE_CALM_UTILITY ->
                    "书架页须采用紧凑行式列表配大圆角小封面缩略图，选中行使用色调选中底板高亮，条目对齐易扫读，不退化为无封面纯文字或机械指标卡。"
                else ->
                    "书架页须在深蓝紫舞台上以当前选中本的暖色大封面或书脊作为首屏聚焦中心，下方配小封面切换与大圆角主操作入口。"
            }
        } else {
            when (style.id) {
                VISUAL_STYLE_EDITORIAL_PAPER ->
                    "书架页须呈现错落高度的几何线条书封或书脊陈列与出版物留白层次，严禁退化为机械数字指标卡或生硬表单框。"
                VISUAL_STYLE_CALM_UTILITY ->
                    "书架页须采用紧凑行式列表配小封面或书脊缩略图，条目对齐易扫读，不退化为无封面纯文字或机械指标卡。"
                else ->
                    "书架页须以当前选中本的大封面或书脊作为首屏聚焦中心，下方配小封面切换与主操作入口。"
            }
        }
        add(bookshelfRule)
    }
    add("严格遵守首版范围：预览图中的示例书名或条目仅为排版演示，未在首版功能中确认的字段、标签或统计模块一律不新增。")
    add("严禁中英文重复标签（如「首页 HOME」「确认 CONFIRM」）、营销副标题及表情包替代图标。")
    add("主操作入口位置与本方案一致：$effectiveActionPlacement；所有可点触控件高度/宽度满足 48dp 触控基准。")
    add("长标题、中文多行换行、键盘弹出、滚动到底部时均无截断、重叠或被底栏遮挡。")
    add("空状态、加载态、非法输入错误态与操作成功反馈与 design/PAGES.md 完全一致。")
}

internal fun formatBookDisplayTitle(title: String): String {
    val clean = cleanDesignLine(title)
    if (clean.isEmpty()) return clean
    return if (clean.all { it.code < 128 }) clean else "《$clean》"
}

internal fun cleanDesignLine(raw: String): String =
    raw.trim().replace(Regex("""[ \t　]+"""), " ")
