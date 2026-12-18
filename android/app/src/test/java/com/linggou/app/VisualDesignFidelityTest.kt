package com.linggou.app.feature.project

import com.linggou.app.core.network.ProjectDetailDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualDesignFidelityTest {

    @Test
    fun englishCampusSaveAndSearchBookByTitleMapsAccuratelyWithoutFabricatedFeatures() {
        val project = ProjectDetailDto(
            id = 101,
            name = "Campus",
            description = "面向大学生的校园学习生活工具",
            platform = "ANDROID",
            durationTag = "SPRINT_3D",
        )
        val notes = PlanNotes(
            features = "Save a book by title\nSearch books by title",
            visualStyleId = VISUAL_STYLE_EDITORIAL_PAPER,
        )

        val recommendation = recommendVisualStyle(
            projectName = project.name,
            description = project.description,
            keywords = "校园、学习",
            features = listOf("Save a book by title", "Search books by title"),
            platform = project.platform,
        )
        assertEquals(VisualDomain.BOOKSHELF, recommendation.domain)
        assertEquals(VISUAL_STYLE_EDITORIAL_PAPER, recommendation.styleId)

        val features = listOf(
            VisualFeatureRef("F01", "Save a book by title"),
            VisualFeatureRef("F02", "Search books by title"),
        )
        val blueprint = buildVisualDesignBlueprint(
            projectName = project.name,
            platform = project.platform,
            description = project.description,
            keywords = "校园、学习",
            style = VisualDesignPresets.EditorialPaper,
            features = features,
        )

        assertEquals(VisualDomain.BOOKSHELF, blueprint.domain)
        assertEquals(listOf("书架", "录入", "检索"), blueprint.pages.map { it.tabLabel })
        assertEquals(listOf("F01"), blueprint.pages[1].featureRefs.map { it.id })
        assertEquals(listOf("F02"), blueprint.pages[2].featureRefs.map { it.id })

        // Preview retains bookshelf spines with distinct demo titles, without unrequested fields
        assertEquals(4, blueprint.preview.books.size)
        assertEquals(4, blueprint.preview.books.map { it.title }.distinct().size)
        assertTrue(blueprint.preview.books.all { it.author == null })
        assertTrue(blueprint.preview.books.all { it.progressPercent == null })
        assertTrue(blueprint.preview.books.all { it.tag == null })
        assertTrue(blueprint.preview.books.all { it.isDemo })
        assertFalse(blueprint.preview.showQuickTags)
        assertFalse(blueprint.preview.showBookExcerpt)
        assertTrue(blueprint.preview.metricBars.isEmpty())
        assertEquals(VisualResultMode.SEARCH, blueprint.preview.resultMode)
        assertNotNull(blueprint.preview.searchDemo)
        assertTrue(blueprint.preview.books.any { it.title == "Dune" })
        assertTrue(blueprint.preview.searchDemo!!.matchedTitles.isNotEmpty())
        assertTrue(blueprint.preview.searchDemo!!.matchedTitles.any { it.contains("Dune") })
        assertTrue(blueprint.preview.searchDemo!!.noMatchMessage.contains("未找到"))
        assertPreviewTitlesHideFeatureIds(blueprint.preview.actionPrompt, blueprint.preview.resultHeadline)

        // Exported AgentPack & Plan Chapter 7 stay strictly within confirmed scope
        val pack = buildAgentPack(project, origin = null, notes = notes)
        val pagesMd = pack.getValue(PATH_DESIGN_PAGES)
        val uiReviewMd = pack.getValue(PATH_DESIGN_UI_REVIEW)
        val svg = pack.getValue(PATH_DESIGN_PREVIEW_SVG)
        val chapter7 = buildPlan(project, origin = null, notes = notes)
            .first { it.title == "界面设计" }.body

        val forbidden = listOf(
            "读后", "书摘", "阅读进度", "作者", "分类",
            "唐·诺曼", "费孝通", "好设计隐于无形", "72%", "45%",
            "预算", "掌握率", "重练",
        )
        listOf(pagesMd, uiReviewMd, svg, chapter7).forEach { doc ->
            forbidden.forEach { term ->
                assertFalse("Unexpected unconfirmed term '$term' found", doc.contains(term))
            }
        }

        val actionBlock = pagesMd.substringAfter("### 3.2").substringBefore("### 3.3")
        val resultBlock = pagesMd.substringAfter("### 3.3")
        assertTrue(pagesMd.contains("书架页（`home`）"))
        assertTrue(pagesMd.contains("录入页（`action`）"))
        assertTrue(pagesMd.contains("检索页（`result`）"))
        assertTrue(actionBlock.contains("`F01` Save a book by title"))
        assertFalse(actionBlock.contains("`F02`"))
        assertTrue(resultBlock.contains("`F02` Search books by title"))
        assertFalse(resultBlock.contains("`F01`"))
        assertTrue(pagesMd.contains("仅为排版演示"))
        assertTrue(pagesMd.contains("严禁作为开发指令"))
        // Empty-state contract is verified in preview data (above) and PAGES.md rather than duplicated on hit screen
        assertTrue(pagesMd.contains("书架空状态"))
        assertTrue(resultBlock.contains("无匹配空状态"))
        assertTrue(resultBlock.contains("未找到匹配的书名"))

        // SVG shows new demo book Dune, renders only the matched state on hit, and keeps F01/F02 outside phone frames
        assertTrue(svg.contains("仅作排版演示"))
        assertTrue(svg.contains("Dune"))
        assertFalse(svg.contains("Clean"))
        assertTrue(svg.contains("找到"))
        assertFalse(svg.contains("无匹配空态预览"))
        assertFalse(svg.contains("未找到"))
        assertFalse(svg.contains(blueprint.preview.searchDemo!!.noMatchMessage))
        assertSvgMappingMatchesPages(
            svg = svg,
            actionTab = blueprint.pages[1].tabLabel,
            actionId = blueprint.pages[1].featureRefs.single().id,
            actionTitle = "Save a book by title",
            resultTab = blueprint.pages[2].tabLabel,
            resultId = blueprint.pages[2].featureRefs.single().id,
            resultTitle = "Search books by title",
        )
        assertTrue(chapter7.contains("录入"))
        assertTrue(chapter7.contains("检索"))
    }

    @Test
    fun chineseSaveAndSearchBookByTitleMapsAccuratelyWithoutFabricatedFeatures() {
        val recByTitleOnly = recommendVisualStyle(
            projectName = "校园小工具",
            description = "个人学习日常记录",
            keywords = "",
            features = listOf("按书名保存", "按书名搜索"),
            platform = "ANDROID",
        )
        assertEquals(VisualDomain.BOOKSHELF, recByTitleOnly.domain)
        assertEquals(VISUAL_STYLE_EDITORIAL_PAPER, recByTitleOnly.styleId)

        val project = ProjectDetailDto(
            id = 102,
            name = "校园书架",
            description = "轻量离线书目管理",
            platform = "ANDROID",
        )
        val notes = PlanNotes(
            features = "按书名保存书籍\n按书名检索书籍",
            visualStyleId = VISUAL_STYLE_EDITORIAL_PAPER,
        )
        val blueprint = buildVisualDesignBlueprint(
            projectName = project.name,
            platform = project.platform,
            description = project.description,
            keywords = "",
            style = VisualDesignPresets.EditorialPaper,
            features = listOf(
                VisualFeatureRef("F01", "按书名保存书籍"),
                VisualFeatureRef("F02", "按书名检索书籍"),
            ),
        )

        assertEquals(listOf("书架", "录入", "检索"), blueprint.pages.map { it.tabLabel })
        assertEquals(listOf("F01"), blueprint.pages[1].featureRefs.map { it.id })
        assertEquals(listOf("F02"), blueprint.pages[2].featureRefs.map { it.id })
        assertEquals(VisualResultMode.SEARCH, blueprint.preview.resultMode)
        assertTrue(blueprint.preview.books.all { it.author == null && it.progressPercent == null && it.tag == null })
        assertFalse(blueprint.preview.showQuickTags)
        assertFalse(blueprint.preview.showBookExcerpt)

        val pack = buildAgentPack(project, origin = null, notes = notes)
        val pagesMd = pack.getValue(PATH_DESIGN_PAGES)
        val svg = pack.getValue(PATH_DESIGN_PREVIEW_SVG)
        listOf("读后", "书摘", "阅读进度", "作者", "分类", "72%").forEach { term ->
            assertFalse("Chinese title-only bookshelf must not contain '$term'", pagesMd.contains(term))
            assertFalse("Chinese title-only bookshelf SVG must not contain '$term'", svg.contains(term))
        }
    }

    @Test
    fun swappedFeatureOrderFollowsRealFeatureIdsForEnglishAndChinese() {
        // English swapped: F01 Search, F02 Save
        val swappedEn = buildVisualDesignBlueprint(
            projectName = "Campus",
            platform = "ANDROID",
            description = "",
            keywords = "",
            style = VisualDesignPresets.EditorialPaper,
            features = listOf(
                VisualFeatureRef("F01", "Search books by title"),
                VisualFeatureRef("F02", "Save a book by title"),
            ),
        )
        assertEquals(listOf("F02"), swappedEn.pages[1].featureRefs.map { it.id })
        assertEquals(listOf("F01"), swappedEn.pages[2].featureRefs.map { it.id })
        assertPreviewTitlesHideFeatureIds(swappedEn.preview.actionPrompt, swappedEn.preview.resultHeadline)

        val swappedEnPages = buildDesignPagesMarkdown(swappedEn)
        val actionBlock = swappedEnPages.substringAfter("### 3.2").substringBefore("### 3.3")
        val resultBlock = swappedEnPages.substringAfter("### 3.3")
        assertTrue(actionBlock.contains("`F02` Save a book by title"))
        assertFalse(actionBlock.contains("`F01`"))
        assertTrue(resultBlock.contains("`F01` Search books by title"))
        assertFalse(resultBlock.contains("`F02`"))

        val swappedEnSvg = buildDesignPreviewSvg(swappedEn)
        assertSvgMappingMatchesPages(
            svg = swappedEnSvg,
            actionTab = swappedEn.pages[1].tabLabel,
            actionId = swappedEn.pages[1].featureRefs.single().id,
            actionTitle = "Save a book by title",
            resultTab = swappedEn.pages[2].tabLabel,
            resultId = swappedEn.pages[2].featureRefs.single().id,
            resultTitle = "Search books by title",
        )

        // English add/find swapped: F01 Find, F02 Add
        val swappedAddFind = buildVisualDesignBlueprint(
            projectName = "Campus",
            platform = "ANDROID",
            description = "",
            keywords = "",
            style = VisualDesignPresets.CalmUtility,
            features = listOf(
                VisualFeatureRef("F01", "Find books by title"),
                VisualFeatureRef("F02", "Add a book by title"),
            ),
        )
        assertEquals(VisualDomain.BOOKSHELF, swappedAddFind.domain)
        assertEquals(listOf("F02"), swappedAddFind.pages[1].featureRefs.map { it.id })
        assertEquals(listOf("F01"), swappedAddFind.pages[2].featureRefs.map { it.id })
        assertPreviewTitlesHideFeatureIds(swappedAddFind.preview.actionPrompt, swappedAddFind.preview.resultHeadline)
        assertSvgMappingMatchesPages(
            svg = buildDesignPreviewSvg(swappedAddFind),
            actionTab = swappedAddFind.pages[1].tabLabel,
            actionId = swappedAddFind.pages[1].featureRefs.single().id,
            actionTitle = "Add a book by title",
            resultTab = swappedAddFind.pages[2].tabLabel,
            resultId = swappedAddFind.pages[2].featureRefs.single().id,
            resultTitle = "Find books by title",
        )

        // Chinese swapped: F01 搜索, F02 保存
        val swappedZh = buildVisualDesignBlueprint(
            projectName = "校园书架",
            platform = "ANDROID",
            description = "",
            keywords = "",
            style = VisualDesignPresets.EditorialPaper,
            features = listOf(
                VisualFeatureRef("F01", "按书名搜索书籍"),
                VisualFeatureRef("F02", "按书名保存书籍"),
            ),
        )
        assertEquals(listOf("F02"), swappedZh.pages[1].featureRefs.map { it.id })
        assertEquals(listOf("F01"), swappedZh.pages[2].featureRefs.map { it.id })
        assertPreviewTitlesHideFeatureIds(swappedZh.preview.actionPrompt, swappedZh.preview.resultHeadline)

        val swappedZhPages = buildDesignPagesMarkdown(swappedZh)
        val zhActionBlock = swappedZhPages.substringAfter("### 3.2").substringBefore("### 3.3")
        val zhResultBlock = swappedZhPages.substringAfter("### 3.3")
        assertTrue(zhActionBlock.contains("`F02` 按书名保存书籍"))
        assertFalse(zhActionBlock.contains("`F01`"))
        assertTrue(zhResultBlock.contains("`F01` 按书名搜索书籍"))
        assertFalse(zhResultBlock.contains("`F02`"))

        val swappedZhSvg = buildDesignPreviewSvg(swappedZh)
        assertSvgMappingMatchesPages(
            svg = swappedZhSvg,
            actionTab = swappedZh.pages[1].tabLabel,
            actionId = swappedZh.pages[1].featureRefs.single().id,
            actionTitle = "按书名保存书籍",
            resultTab = swappedZh.pages[2].tabLabel,
            resultId = swappedZh.pages[2].featureRefs.single().id,
            resultTitle = "按书名搜索书籍",
        )
    }

    @Test
    fun wordBoundariesPreventFalseDomainMatchesAndFeaturesOverrideBackground() {
        // notebook / booking / bookmark must NOT be misclassified as BOOKSHELF
        val notebookRec = recommendVisualStyle(
            projectName = "Team Notebook",
            description = "Shared notebook workspace",
            keywords = "notebook",
            features = listOf("Create a notebook", "Search notebooks"),
            platform = "ANDROID",
        )
        assertNotEquals(VisualDomain.BOOKSHELF, notebookRec.domain)

        val bookingRec = recommendVisualStyle(
            projectName = "Room Booking",
            description = "Campus room booking helper",
            keywords = "booking",
            features = listOf("Add a room booking", "Find bookings"),
            platform = "ANDROID",
        )
        assertEquals(VisualDomain.GENERAL, bookingRec.domain)

        val bookmarkRec = recommendVisualStyle(
            projectName = "Bookmark Box",
            description = "Manage web bookmarks",
            keywords = "bookmarks",
            features = listOf("Save a bookmark", "Search bookmarks"),
            platform = "WEB",
        )
        assertEquals(VisualDomain.GENERAL, bookmarkRec.domain)

        // Finance & Study English boundary false-positive guards
        val billboardRec = recommendVisualStyle(
            projectName = "Billboard Ops",
            description = "Track inexpensive outdoor billboard slots",
            keywords = "billboard",
            features = listOf("Add billboard", "Search inexpensive slots"),
            platform = "ANDROID",
        )
        assertEquals(VisualDomain.GENERAL, billboardRec.domain)

        val examplePreviewRec = recommendVisualStyle(
            projectName = "Example Previewer",
            description = "Preview layout example and discourse log",
            keywords = "example, preview",
            features = listOf("Create example", "Preview layout"),
            platform = "WEB",
        )
        assertEquals(VisualDomain.GENERAL, examplePreviewRec.domain)

        // Positive English bookshelf / finance / study recognition
        assertEquals(
            VisualDomain.BOOKSHELF,
            recommendVisualStyle("Home", "", "", listOf("Browse bookshelf"), "ANDROID").domain,
        )
        assertEquals(
            VisualDomain.FINANCE,
            recommendVisualStyle("Campus", "", "", listOf("Add expense", "Search expenses"), "ANDROID").domain,
        )
        assertEquals(
            VisualDomain.STUDY,
            recommendVisualStyle("Campus", "", "", listOf("Add flashcards", "Search flashcards"), "ANDROID").domain,
        )

        // Features take priority over conflicting background
        val financeOverBookBg = recommendVisualStyle(
            projectName = "Book Club",
            description = "Reading and bookshelf community background",
            keywords = "book, reading",
            features = listOf("Add expense", "Search expenses"),
            platform = "ANDROID",
        )
        assertEquals(VisualDomain.FINANCE, financeOverBookBg.domain)

        val bookOverStudyBg = recommendVisualStyle(
            projectName = "Campus",
            description = "Study planner and budget notes for students",
            keywords = "study, budget",
            features = listOf("Save a book by title", "Search books by title"),
            platform = "ANDROID",
        )
        assertEquals(VisualDomain.BOOKSHELF, bookOverStudyBg.domain)
    }

    @Test
    fun financeAndStudyAvoidUnconfirmedRequirementsAndPreserveThreeStyleDifferences() {
        // Minimal Finance: no budget/alert/category requested
        val financeBlueprint = buildVisualDesignBlueprint(
            projectName = "Campus Wallet",
            platform = "ANDROID",
            description = "",
            keywords = "",
            style = VisualDesignPresets.CalmUtility,
            features = listOf(
                VisualFeatureRef("F01", "Add expense"),
                VisualFeatureRef("F02", "Search expenses"),
            ),
        )
        assertEquals(VisualDomain.FINANCE, financeBlueprint.domain)
        assertEquals(VisualResultMode.SEARCH, financeBlueprint.preview.resultMode)
        assertTrue(financeBlueprint.preview.metricBars.isEmpty())
        assertFalse(financeBlueprint.preview.showQuickTags)
        val financePages = buildDesignPagesMarkdown(financeBlueprint)
        val financeSvg = buildDesignPreviewSvg(financeBlueprint)
        listOf("预算", "告警", "大额", "超支", "提醒", "掌握率", "重练").forEach { term ->
            assertFalse("Finance without budget/alert must not contain '$term'", financePages.contains(term))
            assertFalse("Finance SVG without budget/alert must not contain '$term'", financeSvg.contains(term))
        }

        // Minimal Study: no mastery/retry requested
        val studyBlueprint = buildVisualDesignBlueprint(
            projectName = "错题小本",
            platform = "ANDROID",
            description = "",
            keywords = "",
            style = VisualDesignPresets.CalmUtility,
            features = listOf(
                VisualFeatureRef("F01", "录入错题"),
                VisualFeatureRef("F02", "按题干检索错题"),
            ),
        )
        assertEquals(VisualDomain.STUDY, studyBlueprint.domain)
        assertEquals(VisualResultMode.SEARCH, studyBlueprint.preview.resultMode)
        assertTrue(studyBlueprint.preview.metricBars.isEmpty())
        val studyPages = buildDesignPagesMarkdown(studyBlueprint)
        val studySvg = buildDesignPreviewSvg(studyBlueprint)
        listOf("掌握率", "一键重练", "薄弱项", "连续 5 天", "预算").forEach { term ->
            assertFalse("Study without mastery/retry must not contain '$term'", studyPages.contains(term))
            assertFalse("Study SVG without mastery/retry must not contain '$term'", studySvg.contains(term))
        }

        // All 3 visual presets remain visually distinct on Campus without fabricating features
        val campusFeatures = listOf(
            VisualFeatureRef("F01", "Save a book by title"),
            VisualFeatureRef("F02", "Search books by title"),
        )
        val svgs = VisualDesignPresets.all.map { preset ->
            val bp = buildVisualDesignBlueprint(
                projectName = "Campus",
                platform = "ANDROID",
                description = "",
                keywords = "",
                style = preset,
                features = campusFeatures,
            )
            val svg = buildDesignPreviewSvg(bp)
            assertTrue(svg.contains(bp.style.colors.background))
            assertTrue(svg.contains(bp.style.colors.accent))
            assertFalse(svg.contains("书摘"))
            assertFalse(svg.contains("阅读进度"))
            assertNull(bp.preview.books.first().author)
            assertNull(bp.preview.books.first().progressPercent)
            svg
        }
        assertEquals(3, svgs.distinct().size)
    }

    private fun assertPreviewTitlesHideFeatureIds(actionPrompt: String, resultHeadline: String) {
        assertTrue("Action prompt should not be blank", actionPrompt.isNotBlank())
        assertTrue("Result headline should not be blank", resultHeadline.isNotBlank())
        assertEquals("录入新书", actionPrompt)
        assertEquals("搜索书架", resultHeadline)
        assertFalse(
            "Action prompt must not leak feature ID: $actionPrompt",
            FEATURE_ID_REGEX.containsMatchIn(actionPrompt),
        )
        assertFalse(
            "Result headline must not leak feature ID: $resultHeadline",
            FEATURE_ID_REGEX.containsMatchIn(resultHeadline),
        )
    }

    private fun assertSvgMappingMatchesPages(
        svg: String,
        actionTab: String,
        actionId: String,
        actionTitle: String,
        resultTab: String,
        resultId: String,
        resultTitle: String,
    ) {
        assertTrue("SVG should contain phone preview groups", svg.contains("</g>"))
        val canvasPart = svg.substringBeforeLast("</g>")
        val footerPart = svg.substringAfterLast("</g>")
        val canvasTexts = SVG_TEXT_REGEX.findAll(canvasPart).joinToString("\n") { it.groupValues[1] }

        assertTrue("SVG canvas should render preview text", canvasTexts.isNotBlank())
        assertFalse(
            "Preview canvas text must not leak feature IDs",
            FEATURE_ID_REGEX.containsMatchIn(canvasTexts),
        )
        assertTrue("SVG footer must contain feature mapping legend", footerPart.contains("功能映射："))
        assertTrue(
            "SVG footer missing action mapping '$actionTab（$actionId $actionTitle）'",
            footerPart.contains("$actionTab（$actionId $actionTitle）"),
        )
        assertTrue(
            "SVG footer missing result mapping '$resultTab（$resultId $resultTitle）'",
            footerPart.contains("$resultTab（$resultId $resultTitle）"),
        )
        assertFalse(
            "SVG footer mapped result ID under action tab",
            footerPart.contains("$actionTab（$resultId"),
        )
        assertFalse(
            "SVG footer mapped action ID under result tab",
            footerPart.contains("$resultTab（$actionId"),
        )
    }

    private companion object {
        val FEATURE_ID_REGEX = Regex("""(?<![A-Za-z0-9])F\d{2}(?!\d)""")
        val SVG_TEXT_REGEX = Regex("""<text[^>]*>([^<]*)</text>""")
    }
}
