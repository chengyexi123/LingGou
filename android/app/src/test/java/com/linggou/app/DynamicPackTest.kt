package com.linggou.app.feature.project

import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.network.DynamicBlock
import com.linggou.app.core.network.DynamicDraft
import com.linggou.app.core.network.DynamicPage
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class DynamicPackTest {

    private val features = listOf(
        "点击登记物资并显示库存",
        "选择借用物资并显示结果",
        "输入关键词筛选记录并显示结果",
    )
    private val styleId = VISUAL_STYLE_CALM_UTILITY

    @Test
    fun matchingDynamicDraft_checksFingerprintAndRejectsStaleOrInvalidDraft() {
        val project = sampleProject()
        val draft = detailDraft()
        val notes = notesFor(project, features, styleId, draft)

        assertTrue(notes.dynamicDraftKey.isNotBlank())
        val matched = matchingDynamicDraft(project, features, notes)
        assertNotNull(matched)
        assertEquals(draft, matched)

        // Missing draft/key keeps legacy behavior.
        assertNull(
            matchingDynamicDraft(
                project,
                features,
                PlanNotes(features = features.joinToString("\n"), visualStyleId = styleId),
            ),
        )

        // Expired fingerprint: project/features/style/key changes are all rejected.
        assertNull(matchingDynamicDraft(project.copy(name = project.name + "改名"), features, notes))
        assertNull(matchingDynamicDraft(project, features.dropLast(1), notes))
        assertNull(matchingDynamicDraft(project, features.reversed(), notes))
        assertNull(
            matchingDynamicDraft(
                project,
                features,
                notes.copy(visualStyleId = VISUAL_STYLE_OBSIDIAN_FOCUS),
            ),
        )
        assertNull(matchingDynamicDraft(project, features, notes.copy(dynamicDraftKey = "tampered-key")))

        // Corrupted structured draft with the old key is rejected instead of exported.
        assertNull(
            matchingDynamicDraft(
                project,
                features,
                notes.copy(dynamicDraftJson = "{\"pages\":[]}"),
            ),
        )
    }

    @Test
    fun staleDraftFallsBackToLegacyOutputAndNeverLeaksExpiredDraft() {
        val project = sampleProject()
        val draft = detailDraft()
        val validNotes = notesFor(project, features, styleId, draft)
        val cleanNotes = validNotes.copy(dynamicDraftJson = "", dynamicDraftKey = "")
        val staleNotes = validNotes.copy(dynamicDraftKey = "STALE-KEY-SENTINEL-98765")

        assertNull(matchingDynamicDraft(project, features, staleNotes))

        val cleanPack = buildAgentPack(project, null, cleanNotes)
        val stalePack = buildAgentPack(project, null, staleNotes)
        assertEquals(cleanPack, stalePack)
        assertFalse(stalePack.containsKey(PATH_DESIGN_DRAFT_JSON))
        assertFalse(stalePack.containsKey("design/page-02.svg"))
        assertEquals(cleanPack[PATH_DESIGN_PREVIEW_SVG], stalePack[PATH_DESIGN_PREVIEW_SVG])
        val staleText = stalePack.values.joinToString("\n")
        assertFalse(staleText.contains("STALE-KEY-SENTINEL-98765"))
        assertFalse(staleText.contains("物资总览"))
        assertEquals(buildPlan(project, null, cleanNotes), buildPlan(project, null, staleNotes))

        // Editing the project after adoption invalidates the fingerprint and keeps the old draft out.
        val changedProject = project.copy(name = "社团物资站二期")
        val changedPack = buildAgentPack(changedProject, null, validNotes)
        val changedCleanPack = buildAgentPack(
            changedProject,
            null,
            validNotes.copy(dynamicDraftJson = "", dynamicDraftKey = ""),
        )
        assertEquals(changedCleanPack, changedPack)
        assertFalse(changedPack.values.joinToString("\n").contains("物资总览"))
    }

    @Test
    fun dynamicPackExportsAllDesignMediaDraftJsonZipAndFeatureMappings() {
        val project = sampleProject()
        val draft = detailDraft()
        val notes = notesFor(project, features, styleId, draft)
        val design = resolveDynamicPackDesign(project, features, notes)
        assertNotNull(design)
        val resolved = requireNotNull(design)

        assertEquals(3, resolved.pageLayouts.size)
        assertEquals(6, resolved.palette.size)
        assertTrue(resolved.palette.all { Regex("^#[0-9A-Fa-f]{6}$").matches(it) })

        val files = buildAgentPack(project, null, notes)
        val expectedDesignPaths = dynamicPackDesignPaths(draft.pages.size)
        assertEquals(expectedDesignPaths.toSet(), files.keys.filter { it.startsWith("design/") }.toSet())
        expectedDesignPaths.forEach { path ->
            assertTrue("Missing design path $path", files.containsKey(path))
            assertTrue("Blank design file $path", files.getValue(path).isNotBlank())
        }
        assertEquals(7, files.keys.count { it.startsWith("design/") })
        assertFalse(files.containsKey("design/page-04.svg"))

        // preview.svg is the home page directly rendered by renderDynamicSvg; each extra page has page-NN.svg.
        draft.pages.forEachIndexed { index, page ->
            val path = dynamicPackPageSvgPath(index)
            assertEquals(renderDynamicSvg(project, resolved.blueprint, page), files.getValue(path))
            val svg = files.getValue(path)
            assertTrue(svg.contains("<svg"))
            assertTrue(svg.trimEnd().endsWith("</svg>"))
            assertFalse(svg.contains("<script", ignoreCase = true))
            assertFalse(svg.contains("<foreignObject", ignoreCase = true))
            assertFalse(svg.contains("javascript:", ignoreCase = true))
        }

        // draft.json contains only the safe structured draft.
        val draftRaw = files.getValue(PATH_DESIGN_DRAFT_JSON)
        val decodedDraft = Json { ignoreUnknownKeys = true }
            .decodeFromString(DynamicDraft.serializer(), draftRaw)
        assertEquals(draft, decodedDraft)
        assertFalse(draftRaw.contains("dynamicDraftKey"))
        assertFalse(draftRaw.contains("dynamic_design"))
        assertFalse(draftRaw.contains("assistPlan"))

        // tokens.json exposes actual palette, Skill, layout and preset id from the dynamic design.
        val tokens = Json.parseToJsonElement(files.getValue(PATH_DESIGN_TOKENS)).jsonObject
        assertEquals(styleId, tokens["styleId"]?.jsonPrimitive?.content)
        assertEquals(styleId, tokens["presetId"]?.jsonPrimitive?.content)
        val skill = tokens["skill"]?.jsonObject
        assertNotNull(skill)
        assertTrue(skill!!["slug"]?.jsonPrimitive?.content.orEmpty().isNotBlank())
        assertTrue(skill["kind"]?.jsonPrimitive?.content.orEmpty().isNotBlank())
        val paletteArray = tokens["palette"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
        assertEquals(dynamicPackPaletteColors(resolved), paletteArray)
        val colors = tokens["colors"]?.jsonObject
        assertNotNull(colors)
        assertEquals(resolved.palette[0], colors!!["background"]?.jsonPrimitive?.content)
        assertEquals(resolved.palette[1], colors["surface"]?.jsonPrimitive?.content)
        assertEquals(resolved.palette[2], colors["ink"]?.jsonPrimitive?.content)
        assertEquals(resolved.palette[3], colors["accent"]?.jsonPrimitive?.content)
        assertEquals(resolved.palette[4], colors["onAccent"]?.jsonPrimitive?.content)
        assertEquals(resolved.palette[5], colors["muted"]?.jsonPrimitive?.content)
        val layout = tokens["layout"]?.jsonObject
        assertNotNull(layout)
        assertEquals(resolved.pageLayouts[0], layout!!["homeLayout"]?.jsonPrimitive?.content)
        val layoutPages = layout["pages"]?.jsonArray?.map { it.jsonObject }.orEmpty()
        assertEquals(draft.pages.size, layoutPages.size)
        layoutPages.forEachIndexed { index, pageObject ->
            assertEquals(resolved.pageLayouts[index], pageObject["layout"]?.jsonPrimitive?.content)
            assertEquals(dynamicPackPageSvgPath(index), pageObject["svgPath"]?.jsonPrimitive?.content)
        }

        val pagesMd = files.getValue(PATH_DESIGN_PAGES)
        val uiReview = files.getValue(PATH_DESIGN_UI_REVIEW)
        val designDoc = files.getValue("DESIGN.md")
        val agentsDoc = files.getValue("AGENTS.md")
        val tasksDoc = files.getValue("TASKS.md")
        val acceptanceDoc = files.getValue("ACCEPTANCE.md")
        val claudeDoc = files.getValue("CLAUDE.md")

        draft.pages.forEachIndexed { index, page ->
            assertTrue("PAGES.md missing page title ${page.title}", pagesMd.contains(page.title))
            assertTrue("PAGES.md missing layout", pagesMd.contains(resolved.pageLayouts[index]))
            assertTrue("PAGES.md missing svg path", pagesMd.contains(dynamicPackPageSvgPath(index)))
            page.blocks.forEach { block ->
                assertTrue("PAGES.md missing block type ${block.type}", pagesMd.contains(block.type))
                assertTrue("PAGES.md missing block title ${block.title}", pagesMd.contains(block.title))
                block.items.forEach { item ->
                    assertTrue("PAGES.md missing item $item", pagesMd.contains(item))
                }
            }
            assertTrue("UI_REVIEW missing page title", uiReview.contains(page.title))
            assertTrue("UI_REVIEW missing svg path", uiReview.contains(dynamicPackPageSvgPath(index)))
            assertTrue("DESIGN missing page title", designDoc.contains(page.title))
            assertTrue("AGENTS missing page title", agentsDoc.contains(page.title))
            assertTrue("AGENTS missing svg path", agentsDoc.contains(dynamicPackPageSvgPath(index)))
            assertTrue("TASKS missing page title", tasksDoc.contains(page.title))
            assertTrue("TASKS missing svg path", tasksDoc.contains(dynamicPackPageSvgPath(index)))
        }

        features.forEachIndexed { index, title ->
            val fid = dynamicPackFeatureId(index)
            listOf(pagesMd, uiReview, designDoc, agentsDoc, tasksDoc, acceptanceDoc).forEach { doc ->
                assertTrue("Missing $fid", doc.contains(fid))
                assertTrue("Missing $title", doc.contains(title))
            }
        }
        listOf(pagesMd, uiReview, designDoc, agentsDoc, tasksDoc, acceptanceDoc, claudeDoc).forEach { doc ->
            assertTrue("Dynamic doc should carry static example boundary", doc.contains("静态"))
            assertFalse("Legacy static preview example leaked", doc.contains("示例条目 A（仅排版演示）"))
            assertFalse("Legacy bookshelf template leaked", doc.contains("书架"))
        }
        assertTrue(pagesMd.contains("不增加需求"))
        assertTrue(pagesMd.contains(PATH_DESIGN_DRAFT_JSON))
        assertTrue(pagesMd.contains(PATH_DESIGN_TOKENS))
        assertTrue(designDoc.contains(PATH_DESIGN_DRAFT_JSON))
        assertTrue(designDoc.contains(resolved.palette[3]))
        assertTrue(tasksDoc.contains(PATH_DESIGN_DRAFT_JSON))
        assertTrue(acceptanceDoc.contains(PATH_DESIGN_DRAFT_JSON))
        assertTrue(claudeDoc.contains(PATH_DESIGN_DRAFT_JSON))

        // Delivery review, path descriptions and kickoff prompt match the exported dynamic files.
        val report = reviewAgentPack(project, null, notes, files)
        assertTrue(report.hasVisualPreset)
        assertEquals(features.size, report.featureCount)
        val integrityFindings = report.findings.filter { it.category != PackReviewCategory.PLAN_GAP }
        assertTrue("Unexpected design findings: $integrityFindings", integrityFindings.isEmpty())

        val output = ByteArrayOutputStream()
        writeAgentPack(output, files)
        val extracted = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                extracted[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        assertEquals(files, extracted)
        files.keys.forEach { path ->
            assertFalse(path.contains(".."))
            assertFalse(path.startsWith("/"))
            assertFalse(path.contains("\\"))
        }
        expectedDesignPaths.forEach { path ->
            assertTrue(isDynamicPackDesignPath(path, draft.pages.size))
            val desc = describePackFile(path)
            assertTrue(desc.isNotBlank())
            assertFalse(desc.contains("交互预览"))
        }
        assertTrue(describePackFile(PATH_DESIGN_DRAFT_JSON).contains("结构化"))
        assertTrue(describePackFile(PATH_DESIGN_DRAFT_JSON).contains("JSON"))
        assertTrue(describePackFile("design/page-02.svg").contains("静态"))
        assertTrue(describePackFile("design/page-02.svg").contains("视觉参考"))
        val kickoff = buildKickoffPrompt(files)
        assertTrue(kickoff.contains("design/draft.json"))
        assertTrue(kickoff.contains("design/page-02.svg"))
        assertTrue(kickoff.contains(PATH_DESIGN_UI_REVIEW))
        assertFalse(kickoff.contains("交互预览"))
    }

    @Test
    fun planningChapterSevenAndFivePageMediaFollowTheConfirmedDynamicDraft() {
        val project = sampleProject()
        val draft = detailDraft()
        val notes = notesFor(project, features, styleId, draft)
        val design = requireNotNull(resolveDynamicPackDesign(project, features, notes))

        val sections = buildPlan(project, null, notes)
        val chapterFive = sections.first { it.title == "首版功能及产品结构树" }.body
        val chapterSeven = sections.first { it.title == "界面设计" }.body
        draft.pages.forEachIndexed { index, page ->
            assertTrue(chapterSeven.contains(page.title))
            assertTrue(chapterSeven.contains(design.pageLayouts[index]))
            assertTrue(chapterSeven.contains(dynamicPackPageSvgPath(index)))
            page.blocks.forEach { block ->
                assertTrue(chapterSeven.contains(block.type))
                assertTrue(chapterSeven.contains(block.title))
                block.items.forEach { item -> assertTrue(chapterSeven.contains(item)) }
            }
            assertTrue(chapterFive.contains(page.title))
        }
        features.forEachIndexed { index, title ->
            assertTrue(chapterSeven.contains(dynamicPackFeatureId(index)))
            assertTrue(chapterSeven.contains(title))
        }
        design.palette.forEach { hex -> assertTrue("Chapter 7 missing palette $hex", chapterSeven.contains(hex)) }
        assertTrue(chapterSeven.contains("不增加需求"))
        assertFalse(chapterSeven.contains("书架"))
        assertFalse(chapterSeven.contains("**"))
        assertFalse(chapterSeven.contains("## "))
        assertFalse(chapterSeven.contains("```"))
        assertFalse(chapterFive.contains("书架"))

        // Single-page draft exports only preview.svg with no page-02.svg.
        val singleFeatures = features.take(1)
        val singleDraft = generatedDraft(featureCount = 1, pageCount = 1)
        val singleNotes = notesFor(project, singleFeatures, styleId, singleDraft)
        val singleFiles = buildAgentPack(project, null, singleNotes)
        assertEquals(
            setOf(
                PATH_DESIGN_TOKENS,
                PATH_DESIGN_PAGES,
                PATH_DESIGN_UI_REVIEW,
                PATH_DESIGN_PREVIEW_SVG,
                PATH_DESIGN_DRAFT_JSON,
            ),
            singleFiles.keys.filter { it.startsWith("design/") }.toSet(),
        )
        assertFalse(singleFiles.containsKey("design/page-02.svg"))
        val singleReport = reviewAgentPack(project, null, singleNotes, singleFiles)
        assertTrue(singleReport.findings.none { it.category != PackReviewCategory.PLAN_GAP })

        // Five-page draft exports page-02.svg ... page-05.svg and never page-06.svg.
        val fiveDraft = generatedDraft(featureCount = features.size, pageCount = 5)
        val fiveNotes = notesFor(project, features, styleId, fiveDraft)
        val fiveFiles = buildAgentPack(project, null, fiveNotes)
        assertEquals(
            dynamicPackDesignPaths(5).toSet(),
            fiveFiles.keys.filter { it.startsWith("design/") }.toSet(),
        )
        (2..5).forEach { pageNumber ->
            val path = "design/page-0$pageNumber.svg"
            assertTrue("Missing $path", fiveFiles.containsKey(path))
            val svg = fiveFiles.getValue(path)
            assertTrue(svg.contains("<svg"))
            assertTrue(svg.trimEnd().endsWith("</svg>"))
        }
        assertFalse(fiveFiles.containsKey("design/page-06.svg"))
        val fiveReport = reviewAgentPack(project, null, fiveNotes, fiveFiles)
        assertTrue(fiveReport.findings.none { it.category != PackReviewCategory.PLAN_GAP })
        val fivePagesMd = fiveFiles.getValue(PATH_DESIGN_PAGES)
        features.forEachIndexed { index, title ->
            assertTrue(fivePagesMd.contains(dynamicPackFeatureId(index)))
            assertTrue(fivePagesMd.contains(title))
        }
    }

    @Test
    fun tokensTrackSkillLayoutAndPaletteInsteadOfLegacyStaticTheme() {
        val materialProject = sampleProject()
        val iosProject = sampleProject(pageSkill = DesignSkillCatalog.stringersIosSkill())
        val draft = detailDraft()
        val materialNotes = notesFor(materialProject, features, styleId, draft)
        val iosNotes = notesFor(iosProject, features, styleId, draft)

        val materialDesign = requireNotNull(resolveDynamicPackDesign(materialProject, features, materialNotes))
        val iosDesign = requireNotNull(resolveDynamicPackDesign(iosProject, features, iosNotes))
        val materialFiles = buildAgentPack(materialProject, null, materialNotes)
        val iosFiles = buildAgentPack(iosProject, null, iosNotes)

        val materialTokens = Json.parseToJsonElement(materialFiles.getValue(PATH_DESIGN_TOKENS)).jsonObject
        val iosTokens = Json.parseToJsonElement(iosFiles.getValue(PATH_DESIGN_TOKENS)).jsonObject
        val materialSkill = materialTokens["skill"]?.jsonObject
        val iosSkill = iosTokens["skill"]?.jsonObject
        assertNotNull(materialSkill)
        assertNotNull(iosSkill)
        assertNotEquals(
            materialSkill!!["slug"]?.jsonPrimitive?.content,
            iosSkill!!["slug"]?.jsonPrimitive?.content,
        )
        assertEquals(
            dynamicPackPaletteColors(materialDesign),
            materialTokens["palette"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
        )
        assertEquals(
            dynamicPackPaletteColors(iosDesign),
            iosTokens["palette"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
        )
        assertEquals(
            materialDesign.pageLayouts.first(),
            materialTokens["layoutName"]?.jsonPrimitive?.content,
        )
        assertEquals(
            iosDesign.pageLayouts.first(),
            iosTokens["layoutName"]?.jsonPrimitive?.content,
        )

        // Different preset id changes the exported token source even with the same draft pages.
        val darkNotes = notesFor(materialProject, features, VISUAL_STYLE_OBSIDIAN_FOCUS, draft)
        val darkFiles = buildAgentPack(materialProject, null, darkNotes)
        val darkTokens = Json.parseToJsonElement(darkFiles.getValue(PATH_DESIGN_TOKENS)).jsonObject
        assertEquals(VISUAL_STYLE_OBSIDIAN_FOCUS, darkTokens["presetId"]?.jsonPrimitive?.content)
        assertNotEquals(
            materialTokens["presetId"]?.jsonPrimitive?.content,
            darkTokens["presetId"]?.jsonPrimitive?.content,
        )
        assertFalse(darkFiles.getValue(PATH_DESIGN_TOKENS).contains(VISUAL_STYLE_CALM_UTILITY))
    }

    private fun notesFor(
        project: ProjectDetailDto,
        featureTitles: List<String>,
        visualStyleId: String,
        draft: DynamicDraft,
    ): PlanNotes {
        val key = dynamicDraftKey(project, featureTitles, visualStyleId)
        return PlanNotes(
            audience = "在校学生社团成员",
            features = featureTitles.joinToString("\n"),
            flow = "打开首页后点击登记物资并显示库存，再选择借用物资并显示结果，最后输入关键词筛选记录并显示结果",
            tech = "Kotlin + Jetpack Compose + Room 本地持久化",
            acceptance = "登记一条物资后重启应用仍可查看，空输入时提示原因",
            visualStyleId = visualStyleId,
            dynamicDraftJson = Json { encodeDefaults = true }
                .encodeToString(DynamicDraft.serializer(), draft),
            dynamicDraftKey = key,
        )
    }

    private fun sampleProject(pageSkill: PageSkillDto? = null): ProjectDetailDto = ProjectDetailDto(
        id = 701,
        name = "社团物资站",
        description = "社团物资登记与借用管理工具",
        platform = "ANDROID",
        durationTag = "COURSE_2W",
        collabMode = "SOLO_AGENTS",
        pageSkill = pageSkill,
    )

    private fun detailDraft(): DynamicDraft = DynamicDraft(
        pages = listOf(
            DynamicPage(
                title = "物资总览",
                layout = "grid",
                blocks = listOf(
                    DynamicBlock(
                        type = "hero",
                        title = "库存总览卡片",
                        items = listOf("现有物资 12 件"),
                        featureIds = listOf("F01"),
                    ),
                    DynamicBlock(
                        type = "stats",
                        title = "库存状态统计",
                        items = listOf("可用 9 件", "借用中 3 件"),
                        featureIds = listOf("F01", "F03"),
                    ),
                    DynamicBlock(
                        type = "filters",
                        title = "分类筛选",
                        items = listOf("器材", "文具"),
                        featureIds = listOf("F03"),
                    ),
                ),
            ),
            DynamicPage(
                title = "登记借用",
                layout = "split",
                blocks = listOf(
                    DynamicBlock(
                        type = "form",
                        title = "物资登记表单",
                        items = listOf("物资名称", "数量"),
                        featureIds = listOf("F01"),
                    ),
                    DynamicBlock(
                        type = "form",
                        title = "借用申请表单",
                        items = listOf("借用人", "归还日期"),
                        featureIds = listOf("F02"),
                    ),
                    DynamicBlock(
                        type = "action",
                        title = "提交借用申请",
                        items = emptyList(),
                        featureIds = listOf("F02"),
                    ),
                ),
            ),
            DynamicPage(
                title = "借还记录",
                layout = "feed",
                blocks = listOf(
                    DynamicBlock(
                        type = "list",
                        title = "借还记录列表",
                        items = listOf("示例记录 A", "示例记录 B"),
                        featureIds = listOf("F03"),
                    ),
                    DynamicBlock(
                        type = "detail",
                        title = "记录详情",
                        items = listOf("示例说明"),
                        featureIds = listOf("F03"),
                    ),
                ),
            ),
        ),
    )

    private fun generatedDraft(featureCount: Int, pageCount: Int): DynamicDraft {
        val layouts = listOf("grid", "feed", "sidebar", "split", "detail", "center")
        val types = listOf("hero", "gallery", "filters", "list", "stats", "chart", "form", "player", "calendar", "detail", "action")
        val pages = (0 until pageCount).map { pageIndex ->
            val blocks = (0 until 2).map { blockIndex ->
                val sequence = pageIndex * 2 + blockIndex
                val featureIndex = sequence % featureCount
                DynamicBlock(
                    type = types[sequence % types.size],
                    title = "页面${pageIndex + 1}块${blockIndex + 1}",
                    items = listOf("示例条目${pageIndex + 1}-${blockIndex + 1}"),
                    featureIds = listOf(dynamicPackFeatureId(featureIndex)),
                )
            }
            DynamicPage(
                title = "动态页面${pageIndex + 1}",
                layout = layouts[pageIndex % layouts.size],
                blocks = blocks,
            )
        }
        return DynamicDraft(pages = pages)
    }
}
