package com.linggou.app.feature.gallery

import com.linggou.app.core.network.UiExampleDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryPresentationTest {

    private fun sampleExample(
        id: Int,
        title: String,
        platform: String = "ANDROID",
        category: String = "MOBILE_HOME",
        techStack: String = "Android · Compose",
        coverImageUrl: String,
        sourceType: String = "CURATED",
    ): UiExampleDto = UiExampleDto(
        id = id,
        title = title,
        platform = platform,
        category = category,
        techStack = techStack,
        difficulty = 2,
        coverImageUrl = coverImageUrl,
        aspectRatio = 1.0f,
        palette = listOf("#111827", "#FFFFFF"),
        sourceType = sourceType,
        screenCount = 2,
    )

    @Test
    fun builtInSeedCoversMapExactlyToGalleryPngAndShortTitlesInSpecifiedOrder() {
        val rawSeedOrder = listOf(
            sampleExample(
                id = 1,
                title = "校园自习室热力图 App",
                platform = "ANDROID",
                category = "MOBILE_HOME",
                techStack = "Android · Compose",
                coverImageUrl = "file:///android_asset/seed/study-room-1.svg",
            ),
            sampleExample(
                id = 2,
                title = "教务数据大屏看板",
                platform = "WEB",
                category = "DASHBOARD",
                techStack = "Web · Vue3 + ECharts",
                coverImageUrl = "file:///android_asset/seed/edu-dashboard-1.svg",
            ),
            sampleExample(
                id = 3,
                title = "Java 离线代码笔记桌面端",
                platform = "JAVA",
                category = "DESKTOP",
                techStack = "JavaFX · FlatLaf",
                coverImageUrl = "file:///android_asset/seed/java-notes-1.svg",
            ),
            sampleExample(
                id = 4,
                title = "我的课程 · 极简登录与主页",
                platform = "ANDROID",
                category = "LOGIN",
                techStack = "Android · Material 3",
                coverImageUrl = "file:///android_asset/seed/course-login-1.svg",
            ),
            sampleExample(
                id = 5,
                title = "轻量 API 调试与文档台",
                platform = "JAVA",
                category = "FULL_KIT",
                techStack = "Java / Web · 混合工作台",
                coverImageUrl = "file:///android_asset/seed/api-studio-1.svg",
            ),
            sampleExample(
                id = 6,
                title = "离线 Markdown 知识闪卡",
                platform = "WEB",
                category = "FULL_KIT",
                techStack = "Web · React / Vite",
                coverImageUrl = "file:///android_asset/seed/campus-market-1.svg",
            ),
        )

        val presented = presentGalleryExamples(rawSeedOrder)

        assertEquals(6, presented.size)
        assertTrue(presented.all { it.isBuiltInMapped })
        assertEquals(
            listOf(
                "file:///android_asset/gallery/study-room.png",
                "file:///android_asset/gallery/edu-dashboard.png",
                "file:///android_asset/gallery/java-notes.png",
                "file:///android_asset/gallery/campus-market.png",
                "file:///android_asset/gallery/course-login.png",
                "file:///android_asset/gallery/api-studio.png",
            ),
            presented.map { it.coverImageUrl },
        )
        assertEquals(
            listOf(
                "校园自习室 App",
                "教务数据大屏",
                "离线代码笔记",
                "Markdown 闪卡",
                "我的课程",
                "API 调试台",
            ),
            presented.map { it.displayTitle },
        )
        assertEquals(
            listOf(
                "Android · Compose",
                "Web · Vue3 + ECharts",
                "JavaFX · FlatLaf",
                "Web · React / Vite",
                "Android · Material 3",
                "Java / Web 工作台",
            ),
            presented.map { it.displayTechStack },
        )
    }

    @Test
    fun userUploadsKeepTopPriorityAndAreNeverReplacedEvenWithSameSeedUrl() {
        val uploadFirst = sampleExample(
            id = 101,
            title = "我上传的自习室截图",
            techStack = "Compose · 自定义",
            coverImageUrl = "file:///android_asset/seed/study-room-1.svg",
            sourceType = "USER_UPLOAD",
        )
        val uploadSecond = sampleExample(
            id = 102,
            title = "校园二手集市草图",
            techStack = "Flutter",
            coverImageUrl = "file:///data/user/0/com.linggou.app/files/upload-2.png",
            sourceType = "USER_UPLOAD",
        )
        val builtInApi = sampleExample(
            id = 5,
            title = "轻量 API 调试与文档台",
            techStack = "Java / Web · 混合工作台",
            coverImageUrl = "file:///android_asset/seed/api-studio-1.svg",
            sourceType = "CURATED",
        )
        val builtInStudy = sampleExample(
            id = 1,
            title = "校园自习室热力图 App",
            techStack = "Android · Compose",
            coverImageUrl = "file:///android_asset/seed/study-room-1.svg",
            sourceType = "CURATED",
        )
        val remoteCurated = sampleExample(
            id = 200,
            title = "云端新增案例",
            techStack = "Web · Next.js",
            coverImageUrl = "https://cdn.example.com/seed/study-room-1.svg",
            sourceType = "CURATED",
        )

        val presented = presentGalleryExamples(
            listOf(builtInApi, uploadFirst, remoteCurated, uploadSecond, builtInStudy),
        )

        assertEquals(listOf(101, 102, 1, 5, 200), presented.map { it.example.id })

        val firstUpload = presented[0]
        assertFalse(firstUpload.isBuiltInMapped)
        assertEquals("file:///android_asset/seed/study-room-1.svg", firstUpload.coverImageUrl)
        assertEquals("我上传的自习室截图", firstUpload.displayTitle)
        assertEquals("Compose · 自定义", firstUpload.displayTechStack)

        val remote = presented.last()
        assertFalse(remote.isBuiltInMapped)
        assertEquals("https://cdn.example.com/seed/study-room-1.svg", remote.coverImageUrl)
        assertEquals("云端新增案例", remote.displayTitle)
    }

    @Test
    fun remoteSameNameRelativePathsAndSecondarySeedSvgsAreNotReplaced() {
        val untouchedUrls = listOf(
            "https://example.com/seed/study-room-1.svg",
            "http://10.0.2.2:8080/assets/seed/edu-dashboard-1.svg",
            "/seed/java-notes-1.svg",
            "uploads/campus-market-1.svg",
            "file:///storage/emulated/0/Download/course-login-1.svg",
            "file:///android_asset/seed/study-room-1.svg?version=2",
            "file:///android_asset/seed/study-room-2.svg",
            "file:///android_asset/seed/api-studio-2.svg",
        )

        untouchedUrls.forEach { url ->
            assertEquals(url, resolveGalleryCoverUrl(url, "CURATED"))
            val item = sampleExample(id = 99, title = "自定义标题", coverImageUrl = url)
            assertEquals("自定义标题", resolveGalleryCardTitle(item))
        }
    }

    @Test
    fun detailFirstScreenMapsBuiltInCoverWhileOtherPagesAndUploadsStayUntouched() {
        assertEquals(
            "file:///android_asset/gallery/study-room.png",
            resolveDetailScreenImageUrl(
                rawUrl = "file:///android_asset/seed/study-room-1.svg",
                pageIndex = 0,
                sourceType = "CURATED",
            ),
        )
        assertEquals(
            "file:///android_asset/seed/study-room-2.svg",
            resolveDetailScreenImageUrl(
                rawUrl = "file:///android_asset/seed/study-room-2.svg",
                pageIndex = 1,
                sourceType = "CURATED",
            ),
        )
        assertEquals(
            "file:///android_asset/seed/study-room-1.svg",
            resolveDetailScreenImageUrl(
                rawUrl = "file:///android_asset/seed/study-room-1.svg",
                pageIndex = 1,
                sourceType = "CURATED",
            ),
        )
        assertEquals(
            "file:///android_asset/seed/study-room-1.svg",
            resolveDetailScreenImageUrl(
                rawUrl = "file:///android_asset/seed/study-room-1.svg",
                pageIndex = 0,
                sourceType = "USER_UPLOAD",
            ),
        )
        assertEquals(
            "https://example.com/seed/edu-dashboard-1.svg",
            resolveDetailScreenImageUrl(
                rawUrl = "https://example.com/seed/edu-dashboard-1.svg",
                pageIndex = 0,
                sourceType = "CURATED",
            ),
        )
    }

    @Test
    fun filterOptionsAndCategoryToggleMatchProjectContract() {
        assertEquals(
            listOf("全部" to null, "Android" to "ANDROID", "Web" to "WEB", "Java" to "JAVA"),
            GalleryPlatformOptions.map { it.label to it.value },
        )
        assertEquals(
            listOf(
                "数据看板" to "DASHBOARD",
                "移动端首页" to "MOBILE_HOME",
                "登录页" to "LOGIN",
                "极简桌面" to "DESKTOP",
                "整套界面" to "FULL_KIT",
            ),
            GalleryCategoryOptions.map { it.label to it.value },
        )

        assertEquals("FULL_KIT", toggleCategorySelection(null, "FULL_KIT"))
        assertNull(toggleCategorySelection("FULL_KIT", "FULL_KIT"))
        assertEquals("DASHBOARD", toggleCategorySelection("FULL_KIT", "DASHBOARD"))
        assertEquals("课设设计案例 · 6 个", formatGalleryCountLabel(6))
    }
}
