package com.linggou.app.feature.project

import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StaticDesignTest {

    private val featureTitles = listOf("按书名保存书籍", "按书名检索书籍")
    private val features = listOf(
        VisualFeatureRef("F01", "按书名保存书籍"),
        VisualFeatureRef("F02", "按书名检索书籍"),
    )

    @Test
    fun staticPreviewSourceHasNoInteractionSemanticsOrBusinessState() {
        val previewSources = listOf(
            "feature/project/VisualDesignPreview.kt",
            "feature/project/MaterialBookshelfPreview.kt",
            "feature/project/MaterialPreviewShelfAction.kt",
            "feature/project/MaterialPreviewShelfResult.kt",
            "feature/project/MaterialBookshelfPages.kt",
        ).associateWith { projectSource(it) }

        previewSources.forEach { (path, source) ->
            val code = stripKotlinNoise(source, stripStringLiterals = true)
            val copy = stripKotlinNoise(source, stripStringLiterals = false)
            listOf("空态", "交互").forEach { wording ->
                assertFalse(
                    "$path static design draft must not contain '$wording' copy",
                    copy.contains(wording),
                )
            }
            forbiddenPreviewPatterns.forEach { (category, pattern) ->
                val match = pattern.find(code)
                assertFalse(
                    "$path static design draft must not contain $category: '${match?.value}'",
                    match != null,
                )
            }
        }

        val source = previewSources.getValue("feature/project/VisualDesignPreview.kt")

        // Read-only Compose primitives carry the full visual draft.
        assertTrue(source.contains("Text("))
        assertTrue(source.contains("Icon("))
        assertTrue(source.contains("Row("))
        assertTrue(source.contains("Box("))

        // Static entry point and the single cross-developer Material contract.
        assertTrue(source.contains("internal fun VisualDesignStaticPreview("))
        assertTrue(source.contains("pageIndex: Int"))
        assertTrue(source.contains("MaterialBookshelfStaticPreview("))
        assertTrue(source.contains("pageIndex = safePageIndex"))
        assertTrue(source.contains("resolveStaticPreviewPageIndex("))

        // Shared visual utilities keep their original signatures for the Material task.
        assertTrue(source.contains("internal data class ResolvedPreviewPalette("))
        assertTrue(source.contains("internal fun resolvePreviewPalette(style: VisualStylePreset): ResolvedPreviewPalette"))
        assertTrue(source.contains("internal fun EditorialBookCoverTile("))
        assertTrue(source.contains("internal fun MiniBookCoverTile("))
        assertTrue(source.contains("internal fun buildPreviewConfirmedBookMeta("))

        // The four Material shelf draft files stay read-only and expose their entry points.
        val materialDraftContract = mapOf(
            "feature/project/MaterialBookshelfPreview.kt" to "internal fun MaterialBookshelfStaticPreview(",
            "feature/project/MaterialPreviewShelfAction.kt" to "internal fun MaterialShelfActionPage(",
            "feature/project/MaterialPreviewShelfResult.kt" to "internal fun MaterialShelfResultPage(",
            "feature/project/MaterialBookshelfPages.kt" to "internal fun MaterialShelfHomePage(",
        )
        materialDraftContract.forEach { (path, entryPoint) ->
            val materialSource = previewSources.getValue(path)
            assertTrue("$path must keep its static entry point", materialSource.contains(entryPoint))
            listOf("Text(", "Icon(", "Row(", "Box(", "Surface(").forEach { primitive ->
                assertTrue(
                    "$path must stay a read-only Compose draft using $primitive",
                    materialSource.contains(primitive),
                )
            }
        }
    }

    @Test
    fun dialogWrapsStaticDraftInDarkShellWithExternalPagePagerAndLocalDemoLabel() {
        val source = projectSource("feature/project/VisualDesignDialog.kt")

        assertTrue(source.contains("静态设计稿"))
        assertTrue(source.contains("本地示例"))
        assertTrue(source.contains("VisualDesignStaticPreview("))
        assertTrue(source.contains("blueprint = activeBlueprint"))
        assertTrue(source.contains("pageIndex = selectedPageIndex"))
        assertTrue(source.contains("activeBlueprint.pages"))
        assertTrue(source.contains("page.tabLabel"))
        assertTrue(source.contains("previewPageIndex"))
        assertTrue(source.contains("LingGouColors.CardSolid"))
        assertFalse(source.contains("交互预览"))
        assertFalse(source.contains("本地交互预览"))
        assertFalse(source.contains("VisualDesignInteractivePreview"))

        // Outer scroll, AI selection and save flow stay intact.
        assertTrue(source.contains("verticalScroll(rememberScrollState())"))
        assertTrue(source.contains("AI 选方案"))
        assertTrue(source.contains("ApricotPrimaryButton"))
        assertTrue(source.contains("onConfirm(selectedStyleId)"))
    }

    @Test
    fun staticPreviewPageIndexClampsToBlueprintPagesAndNeverLeaksState() {
        assertEquals(0, resolveStaticPreviewPageIndex(0, 3))
        assertEquals(1, resolveStaticPreviewPageIndex(1, 3))
        assertEquals(2, resolveStaticPreviewPageIndex(2, 3))
        assertEquals(0, resolveStaticPreviewPageIndex(-3, 3))
        assertEquals(2, resolveStaticPreviewPageIndex(9, 3))
        assertEquals(0, resolveStaticPreviewPageIndex(2, 0))

        val blueprint = buildBlueprint(VisualDesignPresets.EditorialPaper, DesignSkillCatalog.materialDesign3Skill())
        assertEquals(3, blueprint.pages.size)
        blueprint.pages.forEachIndexed { index, page ->
            assertEquals(index, resolveStaticPreviewPageIndex(index, blueprint.pages.size))
            assertTrue(page.tabLabel.isNotBlank())
        }
    }

    @Test
    fun exportCopyDropsInteractivePreviewWordingAndKeepsBusinessRequirements() {
        listOf(
            "VisualDesignPreview.kt",
            "VisualDesignDialog.kt",
            "VisualDesignExport.kt",
            "AgentPackExport.kt",
        ).forEach { fileName ->
            val source = projectSource("feature/project/$fileName")
            assertFalse("$fileName must not mention interactive preview", source.contains("交互预览"))
        }

        val project = ProjectDetailDto(
            id = 501,
            name = "静读小书架",
            description = "离线个人藏书书架",
            platform = "ANDROID",
            durationTag = "COURSE_2W",
            pageSkill = DesignSkillCatalog.materialDesign3Skill(),
        )
        val notes = PlanNotes(
            features = featureTitles.joinToString("\n"),
            visualStyleId = VISUAL_STYLE_EDITORIAL_PAPER,
        )
        val pack = buildAgentPack(project, origin = null, notes = notes)
        val pagesMd = pack.getValue(PATH_DESIGN_PAGES)
        val svg = pack.getValue(PATH_DESIGN_PREVIEW_SVG)
        val previewDescription = describePackFile(PATH_DESIGN_PREVIEW_SVG)

        listOf(pagesMd, svg, previewDescription).forEach { doc ->
            assertFalse("Exported design copy must not claim interactive preview", doc.contains("交互预览"))
        }
        assertTrue(pagesMd.contains("静态设计稿"))
        assertTrue(pagesMd.contains("示例数据边界"))
        assertTrue(pagesMd.contains("仅为排版演示"))
        assertTrue(pagesMd.contains("严禁作为开发指令"))
        assertTrue(previewDescription.contains("静态"))
        assertTrue(previewDescription.contains("视觉参考"))

        // Downstream development requirements remain unchanged.
        assertTrue(pagesMd.contains("按书名保存书籍"))
        assertTrue(pagesMd.contains("按书名检索书籍"))
        assertTrue(pagesMd.contains("`F01`"))
        assertTrue(pagesMd.contains("`F02`"))
        assertTrue(pagesMd.contains("书架页（`home`）"))
        assertTrue(pagesMd.contains("录入页（`action`）"))
        assertTrue(pagesMd.contains("检索页（`result`）"))
        assertTrue(svg.contains("按书名保存书籍"))

        pack.keys.forEach { path ->
            assertFalse(
                "Pack file description must not claim interactive preview: $path",
                describePackFile(path).contains("交互预览"),
            )
        }
    }

    @Test
    fun allSkillsAndPresetsKeepStaticBoundaryCopyWithoutBusinessChange() {
        val customSkill = PageSkillDto(
            id = 880,
            slug = "my-custom-static",
            name = "自建静态规范",
            platform = "ANDROID",
            summary = "保留留白与单栏层次",
            rules = listOf("保持正文高对比"),
            isCustom = true,
        )
        val skills = listOf(
            DesignSkillCatalog.materialDesign3Skill(),
            DesignSkillCatalog.stringersIosSkill(),
            customSkill,
        )
        skills.forEach { skill ->
            VisualDesignPresets.all.forEach { preset ->
                val blueprint = buildBlueprint(preset, skill)
                val pagesMd = buildDesignPagesMarkdown(blueprint)
                assertFalse(pagesMd.contains("交互预览"))
                assertTrue(pagesMd.contains("静态设计稿"))
                featureTitles.forEach { title ->
                    assertTrue("Missing business feature '$title'", pagesMd.contains(title))
                }
                assertTrue(pagesMd.contains("示例数据边界"))
            }
        }
    }

    private val forbiddenPreviewPatterns: List<Pair<String, Regex>> = listOf(
        "click or selection callback" to Regex(
            """\bon(?:Click|Submit|Select|Tap|Press|LongClick|Touch|Swipe|Drag|Gesture|ValueChange|CheckedChange|DismissRequest|Confirm|Cancel|Edit|Delete|Search|QueryChange|Toggle)\w*\b|\bclick\w*\b""",
            RegexOption.IGNORE_CASE,
        ),
        "text input control" to Regex(
            """\b(?:TextField|BasicTextField|OutlinedTextField|TextFieldValue)\b""",
            RegexOption.IGNORE_CASE,
        ),
        "button or selectable control" to Regex(
            """\b(?:Button|OutlinedButton|IconButton|FloatingActionButton|TextButton|ElevatedButton|FilledTonalButton|RadioButton|NavigationBarItem|NavigationRailItem|Checkbox|Switch|Slider|DropdownMenu|DropdownMenuItem)\b|\bRole\.Button\b""",
            RegexOption.IGNORE_CASE,
        ),
        "gesture modifier" to Regex(
            """\b(?:clickable|combinedClickable|toggleable|selectable|pointerInput|detectTapGestures|detectDragGestures|draggable|swipeable|transformable|zoomable|rotatable|hoverable|focusable|interactionSource|MutableInteractionSource)\b""",
            RegexOption.IGNORE_CASE,
        ),
        "business state or side effect" to Regex(
            """\b(?:MutableStateOf|MutableIntStateOf|MutableLongStateOf|MutableFloatStateOf|MutableDoubleStateOf|MutableState|MutableStateFlow|rememberScrollState|verticalScroll|horizontalScroll|LaunchedEffect|rememberCoroutineScope|AnimatedContent|DisposableEffect|produceState|rememberSaveable|derivedStateOf|StateFlow|SharedFlow|ViewModel)\b""",
            RegexOption.IGNORE_CASE,
        ),
        "interactive preview component" to Regex(
            """\b(?:PreviewEmptyStateView|SearchPreviewModeChip|PreviewStatusToast|showEmptyPreview|VisualDesignInteractivePreview|MaterialBookshelfInteractivePreview)\b""",
            RegexOption.IGNORE_CASE,
        ),
    )

    private fun buildBlueprint(
        preset: VisualStylePreset,
        skill: PageSkillDto?,
    ): VisualDesignBlueprint = buildVisualDesignBlueprint(
        projectName = "静读小书架",
        platform = "ANDROID",
        description = "离线个人藏书书架",
        keywords = "书架、阅读",
        style = preset,
        features = features,
        pageSkill = skill,
    )

    private fun stripKotlinNoise(source: String, stripStringLiterals: Boolean): String {
        val out = StringBuilder(source.length)
        var index = 0
        var blockCommentDepth = 0
        while (index < source.length) {
            val current = source[index]
            val next = if (index + 1 < source.length) source[index + 1] else null
            when {
                blockCommentDepth > 0 -> {
                    if (current == '/' && next == '*') {
                        blockCommentDepth++
                        out.append("  ")
                        index += 2
                    } else if (current == '*' && next == '/') {
                        blockCommentDepth--
                        out.append("  ")
                        index += 2
                    } else {
                        out.append(blankChar(current))
                        index++
                    }
                }

                current == '/' && next == '/' -> {
                    while (index < source.length && source[index] != '\n') {
                        out.append(' ')
                        index++
                    }
                }

                current == '/' && next == '*' -> {
                    blockCommentDepth = 1
                    out.append("  ")
                    index += 2
                }

                source.startsWith("\"\"\"", index) -> {
                    if (stripStringLiterals) {
                        out.append("   ")
                        index += 3
                        while (index < source.length && !source.startsWith("\"\"\"", index)) {
                            out.append(blankChar(source[index]))
                            index++
                        }
                        if (index < source.length) {
                            out.append("   ")
                            index += 3
                        }
                    } else {
                        val end = source.indexOf("\"\"\"", index + 3)
                            .let { if (it >= 0) it + 3 else source.length }
                        out.append(source, index, end)
                        index = end
                    }
                }

                current == '"' || current == '\'' -> {
                    val quote = current
                    val start = index
                    index++
                    while (index < source.length) {
                        val inner = source[index]
                        if (inner == '\\') {
                            index = (index + 2).coerceAtMost(source.length)
                            continue
                        }
                        if (inner == quote) {
                            index++
                            break
                        }
                        if (inner == '\n') break
                        index++
                    }
                    if (stripStringLiterals) {
                        for (literalIndex in start until index) {
                            out.append(blankChar(source[literalIndex]))
                        }
                    } else {
                        out.append(source, start, index)
                    }
                }

                else -> {
                    out.append(current)
                    index++
                }
            }
        }
        return out.toString()
    }

    private fun blankChar(char: Char): Char = if (char == '\n') '\n' else ' '

    private fun projectSource(relativePath: String): String {
        val candidates = listOf(
            File("src/main/java/com/linggou/app/$relativePath"),
            File("app/src/main/java/com/linggou/app/$relativePath"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Source file not found: $relativePath")
        return file.readText()
    }
}
