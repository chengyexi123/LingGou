package com.linggou.app.feature.gallery

import com.linggou.app.core.network.UiExampleDto

internal data class GalleryFilterOption(
    val label: String,
    val value: String?,
)

internal val GalleryPlatformOptions: List<GalleryFilterOption> = listOf(
    GalleryFilterOption(label = "全部", value = null),
    GalleryFilterOption(label = "Android", value = "ANDROID"),
    GalleryFilterOption(label = "Web", value = "WEB"),
    GalleryFilterOption(label = "Java", value = "JAVA"),
)

internal val GalleryCategoryOptions: List<GalleryFilterOption> = listOf(
    GalleryFilterOption(label = "数据看板", value = "DASHBOARD"),
    GalleryFilterOption(label = "移动端首页", value = "MOBILE_HOME"),
    GalleryFilterOption(label = "登录页", value = "LOGIN"),
    GalleryFilterOption(label = "极简桌面", value = "DESKTOP"),
    GalleryFilterOption(label = "整套界面", value = "FULL_KIT"),
)

internal data class BuiltInGallerySpec(
    val seedCoverUrl: String,
    val galleryCoverUrl: String,
    val shortTitle: String,
    val displayOrder: Int,
    val compactTechStack: String? = null,
)

internal data class GalleryCardPresentation(
    val example: UiExampleDto,
    val coverImageUrl: String,
    val displayTitle: String,
    val displayTechStack: String,
    val isBuiltInMapped: Boolean,
)

private val BuiltInGallerySpecs: List<BuiltInGallerySpec> = listOf(
    BuiltInGallerySpec(
        seedCoverUrl = "file:///android_asset/seed/study-room-1.svg",
        galleryCoverUrl = "file:///android_asset/gallery/study-room.png",
        shortTitle = "校园自习室 App",
        displayOrder = 0,
    ),
    BuiltInGallerySpec(
        seedCoverUrl = "file:///android_asset/seed/edu-dashboard-1.svg",
        galleryCoverUrl = "file:///android_asset/gallery/edu-dashboard.png",
        shortTitle = "教务数据大屏",
        displayOrder = 1,
    ),
    BuiltInGallerySpec(
        seedCoverUrl = "file:///android_asset/seed/java-notes-1.svg",
        galleryCoverUrl = "file:///android_asset/gallery/java-notes.png",
        shortTitle = "离线代码笔记",
        displayOrder = 2,
    ),
    BuiltInGallerySpec(
        seedCoverUrl = "file:///android_asset/seed/campus-market-1.svg",
        galleryCoverUrl = "file:///android_asset/gallery/campus-market.png",
        shortTitle = "Markdown 闪卡",
        displayOrder = 3,
    ),
    BuiltInGallerySpec(
        seedCoverUrl = "file:///android_asset/seed/course-login-1.svg",
        galleryCoverUrl = "file:///android_asset/gallery/course-login.png",
        shortTitle = "我的课程",
        displayOrder = 4,
    ),
    BuiltInGallerySpec(
        seedCoverUrl = "file:///android_asset/seed/api-studio-1.svg",
        galleryCoverUrl = "file:///android_asset/gallery/api-studio.png",
        shortTitle = "API 调试台",
        displayOrder = 5,
        compactTechStack = "Java / Web 工作台",
    ),
)

private val BuiltInSpecByExactSeedUrl: Map<String, BuiltInGallerySpec> =
    BuiltInGallerySpecs.associateBy { it.seedCoverUrl }

internal fun isUserUploadSource(sourceType: String): Boolean =
    sourceType.trim().equals("USER_UPLOAD", ignoreCase = true)

internal fun findBuiltInGallerySpec(
    rawUrl: String,
    sourceType: String,
): BuiltInGallerySpec? {
    if (isUserUploadSource(sourceType)) return null
    val normalized = rawUrl.trim()
    return BuiltInSpecByExactSeedUrl[normalized]
}

internal fun resolveGalleryCoverUrl(
    rawUrl: String,
    sourceType: String,
): String {
    val spec = findBuiltInGallerySpec(rawUrl, sourceType)
    return spec?.galleryCoverUrl ?: rawUrl
}

internal fun resolveDetailScreenImageUrl(
    rawUrl: String,
    pageIndex: Int,
    sourceType: String,
): String {
    if (pageIndex != 0) return rawUrl
    return resolveGalleryCoverUrl(rawUrl, sourceType)
}

internal fun resolveGalleryCardTitle(item: UiExampleDto): String {
    val spec = findBuiltInGallerySpec(item.coverImageUrl, item.sourceType)
    return spec?.shortTitle ?: item.title
}

internal fun resolveGalleryCardTechStack(item: UiExampleDto): String {
    val spec = findBuiltInGallerySpec(item.coverImageUrl, item.sourceType)
    if (spec != null && !spec.compactTechStack.isNullOrBlank()) {
        return spec.compactTechStack
    }
    return item.techStack.trim()
}

internal fun sortExamplesForGallery(examples: List<UiExampleDto>): List<UiExampleDto> {
    return examples
        .withIndex()
        .sortedWith(
            compareBy<IndexedValue<UiExampleDto>>(
                { (_, item) ->
                    when {
                        isUserUploadSource(item.sourceType) -> 0
                        findBuiltInGallerySpec(item.coverImageUrl, item.sourceType) != null -> 1
                        else -> 2
                    }
                },
                { (_, item) ->
                    findBuiltInGallerySpec(item.coverImageUrl, item.sourceType)?.displayOrder
                        ?: Int.MAX_VALUE
                },
                { (originalIndex, _) -> originalIndex },
            ),
        )
        .map { it.value }
}

internal fun presentGalleryExamples(examples: List<UiExampleDto>): List<GalleryCardPresentation> {
    return sortExamplesForGallery(examples).map { item ->
        val spec = findBuiltInGallerySpec(item.coverImageUrl, item.sourceType)
        GalleryCardPresentation(
            example = item,
            coverImageUrl = spec?.galleryCoverUrl ?: item.coverImageUrl,
            displayTitle = spec?.shortTitle ?: item.title,
            displayTechStack = spec?.compactTechStack?.takeIf { it.isNotBlank() }
                ?: item.techStack.trim(),
            isBuiltInMapped = spec != null,
        )
    }
}

internal fun toggleCategorySelection(
    currentCategory: String?,
    tappedCategory: String,
): String? = if (currentCategory == tappedCategory) null else tappedCategory

internal fun formatGalleryCountLabel(count: Int): String = "课设设计案例 · $count 个"
