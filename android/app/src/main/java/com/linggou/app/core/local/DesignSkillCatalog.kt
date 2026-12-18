package com.linggou.app.core.local

import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto

object DesignSkillCatalog {
    const val MATERIAL_3_ID: Int = 9
    const val STRINGERS_IOS_ID: Int = 10

    const val MATERIAL_3_SLUG: String = "material-design-3"
    const val STRINGERS_IOS_SLUG: String = "stringers-ios"

    const val MATERIAL_3_SOURCE_URL: String =
        "https://developer.android.com/develop/ui/compose/designsystems/material3"
    const val STRINGERS_IOS_SOURCE_URL: String =
        "https://stringers.io/"

    fun materialDesign3Skill(id: Int = MATERIAL_3_ID): PageSkillDto = PageSkillDto(
        id = id,
        slug = MATERIAL_3_SLUG,
        name = "Google Material Design 3",
        platform = "ANDROID",
        sourceRef = "灵构整理 · developer.android.com",
        sourceBadge = "内置默认",
        targetUrl = MATERIAL_3_SOURCE_URL,
        installCmd = "",
        isFeatured = true,
        summary = "灵构参考 Material 3 Expressive 与 Google Material Design 3 公开指南整理的内置设计 Skill：覆盖语义色角色、色调表面层次、大圆角组件与色调选中底板、突出无衬线字阶、完整交互态与克制转场；支持 Android 12+ 可选动态色与静态明暗回退。本 Skill 为灵构整理内容，并非 Google 官方插件，也不读取系统壁纸。",
        triggers = listOf("内置默认", "Material 3 Expressive", "自适应与无障碍"),
        rules = listOf(
            "调色语义一律绑定 MaterialTheme.colorScheme 的语义色角色（primary/onPrimary、secondaryContainer/onSecondaryContainer、tertiary、surface/surfaceContainerLowest~Highest、onSurface/onSurfaceVariant、outlineVariant、error/errorContainer），禁止在页面组件中散落硬编码色值；选中项与选中行使用 secondaryContainer 色调选中底板。",
            "字重与字号遵循 Material 3 Expressive 字阶：display 约 30sp、headline 22–24sp、title 16–17sp、body 14–15sp、caption 12sp；标题 600–700 字重，正文 400，辅助 500，行高 1.4–1.5，通过 MaterialTheme.typography 统一注入并形成突出对比。",
            "形状采用 Material 3 Expressive 大圆角阶梯：主按钮 20–24dp 圆角（小于 iOS 全胶囊）、内容卡片 18–24dp、输入框 14–16dp、芯片 12–14dp、弹窗与底部抽屉 28dp；通过 MaterialTheme.shapes 统一管理，不混用多套圆角。",
            "交互态必须覆盖正常、按压（8%–12% 状态层叠加）、聚焦、选中、禁用、错误、加载七类状态；提交中显示进度并阻断重复点击，错误在字段下方就地给出中文说明，按压反馈与选中底板清晰可辨。",
            "转场保持克制：页面切换使用 fade-through 或共享轴 200–300ms，按压、展开与选中切换使用 150–250ms 缓动或低回弹弹簧；遵循系统「减弱动态效果」降级为即时切换或短淡入淡出，不播放夸张弹跳。",
            "动态色可选、静态色回退：Android 12+ 可按需启用 dynamicLightColorScheme / dynamicDarkColorScheme；低版本、关闭动态色、离线预览必须回退到完整静态 Light/Dark 语义色板，保证表面层级与对比度一致。",
            "自适应布局按窗口宽度分级（Compact < 600dp 底部导航栏，Medium 600–840dp 侧边导航轨，Expanded >= 840dp 常驻导航与双栏），横竖屏与折叠态保留滚动位置和输入状态，避免单一宽度写死。",
            "所有可交互控件保证最小 48dp×48dp 触控目标与相邻至少 8dp 间距；正文文本对比度不低于 4.5:1，大号标题与关键图标不低于 3:1，并兼容系统字体缩放。",
        ),
        antiPatterns = listOf(
            "绕过 MaterialTheme.colorScheme 直接写死浅灰或纯黑纯白，或把旧式衬线标题、米黄纸底强加为 Material 默认，导致深浅色切换后文字不可读或气质跑偏。",
            "把 Material 2 旧组件与 Material 3 组件混排，或在同级卡片里随意混用多套圆角与厚重阴影。",
            "仅实现默认态而缺少禁用、校验错误、空态、提交中与加载反馈，导致用户反复误点。",
            "依赖动态色却未配置静态回退方案，或窄屏直接横向压缩多列造成文字截断与触点过小。",
            "在 Material 页面套用 iOS 液态玻璃悬浮胶囊或模糊浮层，或声称本 Skill 是 Google 官方完整插件、已读取用户系统壁纸取色。",
        ),
        skillMarkdown = """
            ## 规范定位与适用范围
            本规范由灵构参考 Material 3 Expressive 公开方向与 Google Material Design 3 for Jetpack Compose 公开设计指南整理，作为新建作品默认的 Android 设计基线。它是灵构整理的内置 Skill，不是 Google 官方发布的完整插件包，也不读取系统壁纸或声称自动从壁纸取色；默认主题使用可维护的静态语义色板，并预留 Android 12+ 动态色开关。

            ## 1. 调色语义与表面层次
            - 页面与容器通过 `MaterialTheme.colorScheme` 的语义色角色注入：主行动使用 `primary` / `onPrimary`，选中项、筛选芯片与色调选中底板使用 `secondaryContainer` / `onSecondaryContainer`，辅助强调使用 `tertiary`。
            - 背景与卡片使用 `surface` 与 `surfaceContainerLowest` 至 `surfaceContainerHighest` 表达表面层次，以明度阶梯和 `outlineVariant` 细描边组织层级，不依赖厚重投影；书架等阅读场景允许保留暖色书封插图，但界面底色与文字仍遵循 Material 语义表面，不默认套用米黄纸底或旧式衬线标题。
            - 错误、删除警告与校验失败统一使用 `error` / `onError` / `errorContainer`，避免与品牌主色混淆。

            ## 2. 字阶、字重与形状阶梯
            - 字号参考：`display` 约 30sp、`headlineSmall` 22–24sp、`titleLarge`/`titleMedium` 16–17sp、`bodyMedium`/`bodyLarge` 14–15sp、`labelMedium`/`labelLarge` 12–14sp；标题使用 600–700 字重，正文 400，辅助 500，行高 1.4–1.5。
            - 字阶通过 `MaterialTheme.typography` 统一注入，强调页面主标题与分组标题的尺度差；默认使用无装饰黑体字族，不把旧预设的纸张字体强加给 Material。
            - 形状采用 Expressive 大圆角阶梯：主按钮 20–24dp（小于 iOS 全胶囊半径），内容卡片 18–24dp，输入框 14–16dp，芯片 12–14dp，弹窗与底部抽屉 28dp；通过 `MaterialTheme.shapes` 统一管理。

            ## 3. 组件、交互态与边界
            - 导航使用底部活动指示器标签栏（选中项带胶囊指示器与图标），主操作使用大圆角实心按钮，输入使用描边浮动标签输入框，列表与卡片使用实体色调表面；选中项与选中行以 `secondaryContainer` 色调选中底板区分，不整行高饱和填充。
            - 按钮、输入框、列表项、开关与筛选芯片覆盖正常、按压、聚焦、选中、禁用、错误、加载七类交互态：按压叠加 8%–12% 状态层，提交中显示进度并阻断重复点击，错误在字段下方就地中文说明。
            - 液态玻璃与半透明模糊仅属于 iOS Skill；Material 页面只使用实体表面、色调选中底板与清晰描边，不混入玻璃悬浮胶囊。

            ## 4. 有节制的转场
            - 页面切换使用 fade-through 或共享轴转场 200–300ms，按压、展开与选中切换使用 150–250ms 缓动或低回弹弹簧；只动画透明度、缩放与位置，避免夸张弹跳。
            - 系统开启「减弱动态效果」时降级为即时切换或 100ms 内淡入淡出，并保留完整状态反馈。

            ## 5. 动态色可选与静态色回退
            - Android 12 及以上可按需启用 `dynamicLightColorScheme` / `dynamicDarkColorScheme` 生成动态色；低版本、用户关闭动态色、自定义品牌模式与离线预览必须回退到完整的静态 Light/Dark `ColorScheme`。
            - 静态回退须同时定义明暗两套 `surface` 层级、`onSurface` 文字、`primary` 与 `error`，确保对比度与层级一致；不得声称已读取系统壁纸，也不得把动态色作为唯一配色来源。

            ## 6. 自适应与可访问性验收
            - 依据窗口宽度分级：Compact < 600dp 使用底部导航栏，Medium 600–840dp 切换侧边导航轨，Expanded >= 840dp 使用常驻导航与列表-详情双栏；旋转与折叠时保留滚动位置与输入状态。
            - 所有可点击图标、标签与列表行最小触控区达到 48dp×48dp，相邻操作至少 8dp 间距；正文与背景对比度 >= 4.5:1，大号标题与关键状态图标 >= 3:1，支持系统字体缩放与长标题换行不遮挡。
        """.trimIndent(),
        isCustom = false,
    )

    fun stringersIosSkill(id: Int = STRINGERS_IOS_ID): PageSkillDto = PageSkillDto(
        id = id,
        slug = STRINGERS_IOS_SLUG,
        name = "Stringers · iOS 液态玻璃",
        platform = "ANDROID",
        sourceRef = "灵构整理 · stringers.io",
        sourceBadge = "内置规范",
        targetUrl = STRINGERS_IOS_SOURCE_URL,
        installCmd = "",
        isFeatured = true,
        summary = "灵构参考 Stringers 与当前项目暗色界面实践整理的内置液态玻璃规范，聚焦悬浮胶囊导航、滑动分段、轻盈按压反馈、玻璃材质克制使用与正文留白。",
        triggers = listOf("内置规范", "液态玻璃", "悬浮胶囊与留白"),
        rules = listOf(
            "导航与快捷悬浮动作采用悬浮胶囊（底栏胶囊、圆形/胶囊悬浮按钮），与屏幕边缘留出安全间距，内容列表可从悬浮底栏下方平滑穿过并预留底部滚动留白。",
            "页面内多视图切换采用滑动胶囊分段条（Segmented Bar），选中胶囊与未选中项保持清晰明暗与边界对比，切换过程平滑顺手。",
            "所有自定义可点击控件提供轻盈缩放按压反馈，每个操作只绑定一次点击监听防止双重反馈；展开与切换采用克制弹簧参数并遵循系统「减弱动态效果」设置。",
            "液态玻璃材质仅用于悬浮导航栏、顶底悬浮按钮与轻浮层工具条；开启「降低透明度」或不支持实时模糊时必须回退为高不透明度实体深底与细描边，确保文字图标清晰可读。",
            "正文与表单区域保持实体暗色高对比卡片与充足呼吸留白（页面左右 16dp、卡片 24–26dp 大圆角、细分隔线组织层级），不把毛玻璃叠加到正文阅读区。",
            "全页保证 48dp 最小触控目标、完整安全区（状态栏/导航栏/输入法）避让与精炼文案，主操作高对比唯一突出。",
        ),
        antiPatterns = listOf(
            "把半透明液态玻璃直接铺在正文列表、表单输入区或长段说明上，导致背景杂乱难以阅读。",
            "开启系统降低透明度或在无模糊设备上未做实体底色回退，导致悬浮导航与底层文字糊在一起。",
            "同一控件叠加多重点击反馈或播放过度弹跳动画，忽略系统减弱动态效果偏好。",
            "在卡片内层层嵌套小卡片并塞满重复装饰文案，压缩正文留白或让底部固定按钮遮挡可滚动内容。",
        ),
        skillMarkdown = """
            ## 规范定位与适用范围
            本规范由灵构参考 Stringers 视觉方向与项目暗色曜石实践整理，适用于强调沉浸氛围、悬浮胶囊导航与高留白阅读体验的移动端作品界面。

            ## 1. 悬浮胶囊与层级边界
            - 顶部动作与底部主导航使用悬浮圆形/胶囊按钮及悬浮胶囊底栏，搭配微亮顶边高光与细描边，与内容层形成清晰前后景关系。
            - 列表与表单内容区须预留底部安全留白，避免悬浮胶囊遮挡最后一条记录或提交按钮。

            ## 2. 分段切换与交互手势
            - 2–4 个同级视图切换优先使用滑动选中胶囊分段条，选中项高亮填充、未选中项保持柔和中性色。
            - 弹窗、抽屉与浮层必须避让状态栏、导航栏与软键盘（IME），并支持滚动浏览全部内容。

            ## 3. 按压反馈与减弱动态降级
            - 自定义按钮与卡片交互采用轻度缩放触觉按压反馈（如 0.96–0.985 比例），且每个操作只绑定单次点击处理。
            - 内容展开、分段滑动与页面过渡使用柔和弹簧参数；检测到系统开启「减弱动态效果」时自动退化为无动画或极简淡入淡出。

            ## 4. 液态玻璃克制原则与降透明度兜底
            - 玻璃质感仅限于悬浮导航栏、悬浮控制胶囊与轻型浮层，严禁作为正文卡片、密集表单或数据表格底色。
            - 在系统开启「降低透明度」、低端设备或不支持模糊的渲染路径下，平滑回退为高不透明度深色实体底面 + 1dp 清晰描边，保证前后景对比度稳定可读。

            ## 5. 正文留白、排版与触点
            - 正文与卡片采用高对比深色实体表面（24–26dp 圆角），页面左右保留 16dp 边距，内部靠间距与细分隔线建立秩序而非嵌套卡片。
            - 文案精炼、允许正常换行不强行截断；所有可点击控件满足最小 48dp 触控尺寸，主行动按钮采用高对比白底深字胶囊唯一突出。
        """.trimIndent(),
        isCustom = false,
    )

    fun builtInSkills(): List<PageSkillDto> = listOf(
        materialDesign3Skill(),
        stringersIosSkill(),
    )

    fun isDefaultDesignSkill(skill: PageSkillDto?): Boolean =
        skill != null &&
            !skill.isCustom &&
            skill.slug.trim().equals(MATERIAL_3_SLUG, ignoreCase = true)

    fun isBuiltInDesignSkill(skill: PageSkillDto?): Boolean {
        if (skill == null || skill.isCustom) return false
        val slug = skill.slug.trim()
        return slug.equals(MATERIAL_3_SLUG, ignoreCase = true) ||
            slug.equals(STRINGERS_IOS_SLUG, ignoreCase = true)
    }

    /**
     * Resolves the unified Skill catalog used by both fetchSkills and patchProject.
     * - Preserves all existing entries and user custom submissions (including linkless legacy customs).
     * - Ensures both built-in design skills exist independently without overwriting custom same-slug
     *   entries or colliding with existing IDs.
     * - Pins built-in Material Design 3 first and built-in Stringers iOS second.
     */
    fun resolveSkills(storedSkills: List<PageSkillDto>): List<PageSkillDto> {
        val hasTargetUrls = storedSkills.any { it.targetUrl.isNotBlank() }
        val preservedCustoms = if (hasTargetUrls) emptyList() else storedSkills.filter { it.isCustom }
        val base = if (hasTargetUrls) storedSkills else LocalSeedData.defaultSkills()

        val result = ArrayList<PageSkillDto>(preservedCustoms.size + base.size + 2)
        val usedIds = HashSet<Int>(preservedCustoms.size + base.size + 4)
        val reservedIds = HashSet<Int>(preservedCustoms.size + base.size + 4)
        preservedCustoms.forEach { reservedIds.add(it.id) }
        base.forEach { reservedIds.add(it.id) }

        fun allocateId(preferred: Int): Int {
            if (preferred !in usedIds) {
                usedIds.add(preferred)
                reservedIds.add(preferred)
                return preferred
            }
            var candidate = maxOf((reservedIds.maxOrNull() ?: 0) + 1, STRINGERS_IOS_ID + 1)
            while (candidate in usedIds || candidate in reservedIds) {
                candidate += 1
            }
            usedIds.add(candidate)
            reservedIds.add(candidate)
            return candidate
        }

        val builtInBySlug = mapOf(
            MATERIAL_3_SLUG to ::materialDesign3Skill,
            STRINGERS_IOS_SLUG to ::stringersIosSkill,
        )
        val presentBuiltInSlugs = HashSet<String>(2)
        val builtInCandidates = ArrayList<Pair<String, Int>>(2)

        for (custom in preservedCustoms) {
            val resolvedId = allocateId(custom.id)
            result.add(if (resolvedId == custom.id) custom else custom.copy(id = resolvedId))
        }

        for (item in base) {
            val normalizedSlug = item.slug.trim().lowercase()
            if (!item.isCustom && normalizedSlug in builtInBySlug) {
                builtInCandidates.add(normalizedSlug to item.id)
            } else {
                val resolvedId = allocateId(item.id)
                result.add(if (resolvedId == item.id) item else item.copy(id = resolvedId))
            }
        }

        for ((slug, preferredId) in builtInCandidates) {
            if (!presentBuiltInSlugs.add(slug)) continue
            val factory = builtInBySlug[slug] ?: continue
            result.add(factory(allocateId(preferredId)))
        }

        if (MATERIAL_3_SLUG !in presentBuiltInSlugs) {
            result.add(materialDesign3Skill(allocateId(MATERIAL_3_ID)))
        }
        if (STRINGERS_IOS_SLUG !in presentBuiltInSlugs) {
            result.add(stringersIosSkill(allocateId(STRINGERS_IOS_ID)))
        }

        return sortCatalog(result)
    }

    fun sortCatalog(skills: List<PageSkillDto>): List<PageSkillDto> =
        skills.sortedWith(
            compareBy<PageSkillDto> { skillSortRank(it) }
                .thenByDescending { it.isFeatured }
                .thenByDescending { it.isCustom }
                .thenBy { it.id },
        )

    fun defaultDesignSkill(catalog: List<PageSkillDto>): PageSkillDto =
        catalog.firstOrNull { isDefaultDesignSkill(it) }
            ?: materialDesign3Skill()

    fun findSkillById(catalog: List<PageSkillDto>, id: Int): PageSkillDto? =
        catalog.firstOrNull { it.id == id }

    fun resolveProjectPageSkill(
        project: ProjectDetailDto,
        catalog: List<PageSkillDto>,
    ): PageSkillDto {
        val current = project.pageSkill
        if (current != null) return current
        return defaultDesignSkill(catalog)
    }

    fun applyDefaultIfUnset(
        project: ProjectDetailDto,
        catalog: List<PageSkillDto>,
    ): ProjectDetailDto {
        if (project.pageSkill != null) return project
        return project.copy(pageSkill = defaultDesignSkill(catalog))
    }

    fun nextAvailableSkillId(currentNextId: Int, skills: List<PageSkillDto>): Int {
        val maxExisting = skills.maxOfOrNull { it.id } ?: 0
        return maxOf(currentNextId, maxExisting + 1)
    }

    private fun skillSortRank(skill: PageSkillDto): Int = when {
        isDefaultDesignSkill(skill) -> 0
        isBuiltInDesignSkill(skill) -> 1
        else -> 2
    }
}
