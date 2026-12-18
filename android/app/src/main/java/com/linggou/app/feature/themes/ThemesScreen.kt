package com.linggou.app.feature.themes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import com.linggou.app.core.network.localCollision
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.LiquidGlassPillButton
import com.linggou.app.core.designsystem.LiquidGlassSegmentedBar
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.SunsetCanvas
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.AiRemixRequest
import com.linggou.app.core.network.AiThemeProposalDto
import com.linggou.app.core.network.CreateProjectRequest
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.ProjectThemeDto
import com.linggou.app.feature.project.DesktopSelectorRow
import com.linggou.app.feature.project.DesktopSelectorSheet
import com.linggou.app.feature.project.IdeaDraft
import com.linggou.app.feature.project.IdeaDraftStore
import com.linggou.app.feature.project.ImportedRequirementSummary
import com.linggou.app.feature.project.IdeaValidationResult
import com.linggou.app.feature.project.MAX_IDEA_INPUT_CHARS
import com.linggou.app.feature.project.MAX_PLAN_NOTE_CHARS
import com.linggou.app.feature.project.MAX_PROJECT_DESC_CHARS
import com.linggou.app.feature.project.MAX_PROJECT_NAME_CHARS
import com.linggou.app.feature.project.PlanNotes
import com.linggou.app.feature.project.PlanOrigin
import com.linggou.app.feature.project.PlanStore
import com.linggou.app.feature.project.RequirementImportAction
import com.linggou.app.feature.project.clipUtf16Safe
import com.linggou.app.feature.project.draftScopeKey
import com.linggou.app.feature.project.extractInitialFeatures
import com.linggou.app.feature.project.extractSafeProjectName
import com.linggou.app.feature.project.hasImportedText
import com.linggou.app.feature.project.parseCreationDraft
import com.linggou.app.feature.project.resolveDirectIdeaCreationOutcome
import com.linggou.app.feature.project.serializeFeatures
import com.linggou.app.feature.project.stripDesktopSelectionHeader
import com.linggou.app.feature.project.validateIdeaInput
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val STUDIO_ROUTE_MAP = "MAP"
private const val STUDIO_ROUTE_COMPARE = "COMPARE"
private const val STUDIO_ROUTE_PLAN = "PLAN"
private const val MAX_EXPANDED_KEYWORDS_LENGTH = 280
private const val STUDIO_FEEDBACK_DURATION_MS = 2400L

private data class PendingCreatedProjectNotes(
    val projectId: Int,
    val projectName: String,
    val notes: PlanNotes,
)

private fun buildExpandedKeywords(nodeText: String, originalKeywords: String): String {
    val reversePrefix = "反向："
    fun stripReversePrefix(text: String): String {
        var current = text.trim()
        while (current.startsWith(reversePrefix)) {
            current = current.removePrefix(reversePrefix).trimStart()
        }
        return current
    }
    val rawOrigin = originalKeywords.trim()
    val isReverse = rawOrigin.startsWith(reversePrefix)
    val origin = if (isReverse) stripReversePrefix(rawOrigin) else rawOrigin
    val lead = if (isReverse) stripReversePrefix(nodeText) else nodeText.trim()
    val body = when {
        lead.isEmpty() -> origin
        origin.isEmpty() -> lead
        lead == origin -> origin
        else -> "$lead × $origin"
    }
    val merged = if (isReverse) "$reversePrefix$body" else body
    if (merged.length <= MAX_EXPANDED_KEYWORDS_LENGTH) return merged
    var end = MAX_EXPANDED_KEYWORDS_LENGTH
    if (end > 0 && merged[end - 1].isHighSurrogate()) {
        end--
    }
    return merged.substring(0, end)
}

@Composable
private fun CollisionStudioEntryRow(
    onOpenMap: () -> Unit,
    onOpenCompare: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CollisionStudioEntryButton(
            label = "思维导图",
            icon = Icons.Rounded.AccountTree,
            accent = true,
            onClick = onOpenMap,
            modifier = Modifier.weight(1f),
        )
        CollisionStudioEntryButton(
            label = "方案对比",
            icon = Icons.Rounded.CompareArrows,
            accent = false,
            onClick = onOpenCompare,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CollisionStudioEntryButton(
    label: String,
    icon: ImageVector,
    accent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = CircleShape
    val bgColor = if (accent) LingGouColors.ActivePillFill else LingGouColors.AlmondTile
    val borderColor = LingGouColors.HairlineInk
    val contentColor = LingGouColors.EspressoInk

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .stringersTactilePress(onClick = onClick)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CollisionStudioDialog(
    result: CollisionResultContext,
    route: String,
    planIndex: Int,
    busy: Boolean,
    feedbackMessage: String?,
    onSelectTab: (String) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onPlan: (Int) -> Unit,
    onCollect: (String) -> Unit,
    onExpandIdea: (String) -> Unit,
    onCreate: (AiThemeProposalDto, String) -> Unit,
) {
    val stateHolder = rememberSaveableStateHolder()
    val studioHaze = remember { HazeState() }

    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LingGouColors.PorcelainBase),
        ) {
            SunsetCanvas(hazeState = studioHaze) {}
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
            ) {
                CollisionStudioTopBar(
                    route = route,
                    hazeState = studioHaze,
                    onSelectTab = onSelectTab,
                    onBack = onBack,
                    onClose = onClose,
                )
                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = LingGouColors.HairlineInk,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    when (route) {
                        STUDIO_ROUTE_MAP -> {
                            stateHolder.SaveableStateProvider("studio_map") {
                                IdeaMap(
                                    result,
                                    onPlan,
                                    onCollect,
                                    onExpandIdea,
                                )
                            }
                        }

                        STUDIO_ROUTE_COMPARE -> {
                            stateHolder.SaveableStateProvider("studio_compare") {
                                ProposalCompare(
                                    result,
                                    onPlan,
                                )
                            }
                        }

                        STUDIO_ROUTE_PLAN -> {
                            if (result.proposals.isNotEmpty()) {
                                val safeIndex = planIndex.coerceIn(0, result.proposals.lastIndex)
                                stateHolder.SaveableStateProvider("studio_plan_$safeIndex") {
                                    PlanWizard(
                                        result,
                                        safeIndex,
                                        busy,
                                        onCreate,
                                    )
                                }
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = feedbackMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        val text = feedbackMessage.orEmpty()
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(LingGouColors.CardSolid)
                                .border(1.dp, LingGouColors.JadeSignal.copy(alpha = 0.6f), CircleShape)
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = LingGouColors.EspressoInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollisionStudioTopBar(
    route: String,
    hazeState: HazeState,
    onSelectTab: (String) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .stringersTactilePress(onClick = onBack)
                .clip(CircleShape)
                .background(LingGouColors.AlmondTile)
                .border(0.8.dp, LingGouColors.HairlineInk, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = LingGouColors.EspressoInk,
                modifier = Modifier.size(20.dp),
            )
        }

        if (route == STUDIO_ROUTE_PLAN) {
            Text(
                text = "项目规划",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = LingGouColors.EspressoInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .stringersTactilePress(onClick = onClose)
                    .clip(CircleShape)
                    .background(LingGouColors.AlmondTile)
                    .border(0.8.dp, LingGouColors.HairlineInk, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭",
                    tint = LingGouColors.WarmTaupe,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            LiquidGlassSegmentedBar(
                hazeState = hazeState,
                options = listOf("思维导图", "方案对比"),
                selectedIndex = if (route == STUDIO_ROUTE_COMPARE) 1 else 0,
                onSelect = { index ->
                    onSelectTab(if (index == 1) STUDIO_ROUTE_COMPARE else STUDIO_ROUTE_MAP)
                },
                modifier = Modifier.weight(1f),
                height = 48.dp,
            )
        }
    }
}

private val DurationFilters = listOf(
    "全部主题" to null,
    "2 周课设" to "COURSE_2W",
    "3 天速成" to "SPRINT_3D",
    "毕业设计" to "CAPSTONE",
)

internal fun durationLabel(tag: String): String = when (tag.uppercase()) {
    "SPRINT_3D" -> "3 天速成"
    "COURSE_2W" -> "2 周课设"
    "CAPSTONE" -> "毕业设计"
    else -> tag.ifBlank { "常规周期" }
}

@Composable
fun ThemesScreen(
    repo: LingGouRepository,
    session: SessionState,
    hazeState: HazeState,
    onRequireLogin: () -> Unit,
    onOpenGallery: () -> Unit,
    onProjectCreated: (Int) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val inspirations = session.inspirations

    var selectedDurationIdx by rememberSaveable { mutableIntStateOf(0) }
    var themes by remember { mutableStateOf<List<ProjectThemeDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var themeError by remember { mutableStateOf<String?>(null) }

    // Direct idea creation state (draft persisted per session)
    val draftSessionKey = remember(session.offlineMode, session.baseUrl, session.userId) {
        draftScopeKey(session.offlineMode, session.baseUrl, session.userId)
    }
    var loadedDraftKey by remember { mutableStateOf<String?>(null) }
    var ideaText by remember { mutableStateOf("") }
    var customName by remember { mutableStateOf("") }
    var ideaPlatform by remember { mutableStateOf("ANDROID") }
    var creatingDirectIdea by remember { mutableStateOf(false) }
    var directIdeaError by remember { mutableStateOf<String?>(null) }
    var pendingNotesSave by remember(draftSessionKey) { mutableStateOf<PendingCreatedProjectNotes?>(null) }
    var importedNotes by remember { mutableStateOf(PlanNotes()) }
    var importReading by remember { mutableStateOf(false) }
    val supportedPlatforms = PlatformOptions.map { it.first }

    // Inspiration collision state (basket itself always lives in session.inspirations)
    var panelExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedPlatform by rememberSaveable { mutableStateOf("ANDROID") }
    var reverseMode by rememberSaveable { mutableStateOf(false) }
    var colliding by remember { mutableStateOf(false) }
    var collisionError by remember { mutableStateOf<String?>(null) }
    var collisionErrorNeedsLogin by remember { mutableStateOf(false) }
    var collisionResult by remember(session.offlineMode, session.baseUrl) { mutableStateOf<CollisionResultContext?>(null) }
    val listState = rememberLazyListState()
    val focus = LocalFocusManager.current
    var creatingProposalKey by remember { mutableStateOf<String?>(null) }
    var studioOpen by rememberSaveable { mutableStateOf(false) }
    var studioRoute by rememberSaveable { mutableStateOf(STUDIO_ROUTE_MAP) }
    var studioReturnTab by rememberSaveable { mutableStateOf(STUDIO_ROUTE_MAP) }
    var studioPlanIndex by rememberSaveable { mutableIntStateOf(0) }
    var studioFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var studioFeedbackVersion by remember { mutableIntStateOf(0) }

    val activeDurationTag = DurationFilters[selectedDurationIdx].second ?: "COURSE_2W"
    val activeDurationLabel = durationLabel(activeDurationTag)

    val latestSession by rememberUpdatedState(session)
    val latestLoadedDraftKey by rememberUpdatedState(loadedDraftKey)
    val latestDraftSessionKey by rememberUpdatedState(draftSessionKey)
    val latestDraftSnapshot by rememberUpdatedState(
        IdeaDraft(
            idea = ideaText,
            customName = customName,
            platform = ideaPlatform,
            imported = importedNotes,
        ),
    )

    LaunchedEffect(draftSessionKey) {
        loadedDraftKey = null
        importReading = false
        val loaded = withContext(Dispatchers.IO) {
            IdeaDraftStore.load(context, session)
        }
        val validPlatforms = PlatformOptions.map { it.first }
        val savedPlatform = loaded.platform.takeIf { it in validPlatforms } ?: "ANDROID"
        ideaText = loaded.idea
        customName = loaded.customName
        ideaPlatform = savedPlatform
        importedNotes = if (savedPlatform == "DESKTOP") {
            loaded.imported
        } else {
            loaded.imported.copy(tech = stripDesktopSelectionHeader(loaded.imported.tech))
        }
        directIdeaError = null
        pendingNotesSave = null
        loadedDraftKey = draftSessionKey
    }

    LaunchedEffect(loadedDraftKey, ideaText, customName, ideaPlatform, importedNotes) {
        if (loadedDraftKey != draftSessionKey) return@LaunchedEffect
        delay(120L)
        withContext(Dispatchers.IO) {
            IdeaDraftStore.save(
                context = context,
                session = session,
                draft = IdeaDraft(
                    idea = ideaText,
                    customName = customName,
                    platform = ideaPlatform,
                    imported = importedNotes,
                ),
            )
        }
    }

    DisposableEffect(draftSessionKey) {
        onDispose {
            if (latestLoadedDraftKey == draftSessionKey) {
                IdeaDraftStore.saveAsync(context, latestSession, latestDraftSnapshot)
            }
        }
    }

    fun openGalleryWithDraftSaved() {
        focus.clearFocus()
        if (loadedDraftKey == draftSessionKey) {
            val snapshot = IdeaDraft(
                idea = ideaText,
                customName = customName,
                platform = ideaPlatform,
                imported = importedNotes,
            )
            scope.launch {
                withContext(Dispatchers.IO) {
                    IdeaDraftStore.save(context, session, snapshot)
                }
                onOpenGallery()
            }
        } else {
            onOpenGallery()
        }
    }

    fun submitDirectIdea() {
        if (creatingDirectIdea || creatingProposalKey != null) return
        val pending = pendingNotesSave
        if (pending != null) {
            focus.clearFocus()
            directIdeaError = null
            creatingDirectIdea = true
            scope.launch {
                try {
                    val notesSaved = try {
                        withContext(Dispatchers.IO) {
                            PlanStore.saveNotes(
                                context = context,
                                session = session,
                                projectId = pending.projectId,
                                notes = pending.notes,
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        false
                    }
                    val outcome = resolveDirectIdeaCreationOutcome(pending.projectName, notesSaved)
                    if (outcome.shouldClearDraft) {
                        withContext(Dispatchers.IO) {
                            IdeaDraftStore.clear(context, session)
                        }
                        ideaText = ""
                        customName = ""
                        importedNotes = PlanNotes()
                        directIdeaError = null
                        pendingNotesSave = null
                        onShowMessage("已补写「${pending.projectName}」规划草稿")
                        onProjectCreated(pending.projectId)
                    } else {
                        directIdeaError = outcome.message
                        onShowMessage(outcome.message)
                    }
                } finally {
                    creatingDirectIdea = false
                }
            }
            return
        }

        when (val validation = validateIdeaInput(ideaText)) {
            is IdeaValidationResult.Invalid -> {
                directIdeaError = validation.message
                return
            }

            IdeaValidationResult.Valid -> Unit
        }
        if (!session.isLoggedIn) {
            onShowMessage("请先登录后再开始创作")
            onRequireLogin()
            return
        }
        focus.clearFocus()
        directIdeaError = null
        creatingDirectIdea = true
        val draftSnapshot = IdeaDraft(
            idea = ideaText,
            customName = customName,
            platform = ideaPlatform,
            imported = importedNotes,
        )
        val parsed = parseCreationDraft(draftSnapshot)
        scope.launch {
            try {
                repo.createProject(
                    CreateProjectRequest(
                        name = parsed.projectName,
                        description = parsed.description,
                        platform = ideaPlatform,
                        durationTag = activeDurationTag,
                        collabMode = COLLAB_MODE_SOLO,
                    ),
                ).onSuccess { created ->
                    val notesSaved = try {
                        withContext(Dispatchers.IO) {
                            PlanStore.saveNotes(
                                context = context,
                                session = session,
                                projectId = created.id,
                                notes = parsed.notes,
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        false
                    }
                    val outcome = resolveDirectIdeaCreationOutcome(created.name, notesSaved)
                    if (outcome.shouldClearDraft) {
                        withContext(Dispatchers.IO) {
                            IdeaDraftStore.clear(context, session)
                        }
                        ideaText = ""
                        customName = ""
                        importedNotes = PlanNotes()
                        directIdeaError = null
                        pendingNotesSave = null
                        onShowMessage(outcome.message)
                        onProjectCreated(created.id)
                    } else {
                        withContext(Dispatchers.IO) {
                            IdeaDraftStore.save(context, session, draftSnapshot)
                        }
                        pendingNotesSave = PendingCreatedProjectNotes(
                            projectId = created.id,
                            projectName = created.name,
                            notes = parsed.notes,
                        )
                        directIdeaError = outcome.message
                        onShowMessage(outcome.message)
                    }
                }.onFailure { err ->
                    val msg = err.message ?: "创建失败，请重试"
                    directIdeaError = msg
                    onShowMessage(msg)
                }
            } finally {
                creatingDirectIdea = false
            }
        }
    }

    fun showStudioFeedback(message: String) {
        studioFeedbackMessage = message
        studioFeedbackVersion++
    }

    fun closeStudio() {
        studioOpen = false
        studioFeedbackMessage = null
    }

    fun openStudioTab(tab: String) {
        studioRoute = tab
        studioReturnTab = tab
        studioFeedbackMessage = null
        studioOpen = true
    }

    fun handleStudioBack() {
        if (studioRoute == STUDIO_ROUTE_PLAN) {
            studioRoute = studioReturnTab
        } else {
            closeStudio()
        }
    }

    fun createProjectFromProposal(
        proposal: AiThemeProposalDto,
        generatedKeywords: String,
        fallbackPlatform: String,
        fallbackDurationTag: String,
        originContext: CollisionResultContext,
        selectedIndex: Int,
        collabMode: String,
        proposalKey: String,
        onFeedback: (String) -> Unit = onShowMessage,
        onCreated: (() -> Unit)? = null,
    ) {
        if (!session.isLoggedIn) {
            val loginNotice = "请先登录后再创建项目工作台"
            if (studioOpen) {
                closeStudio()
                onShowMessage(loginNotice)
            } else {
                onFeedback(loginNotice)
            }
            onRequireLogin()
            return
        }
        if (creatingProposalKey != null || creatingDirectIdea) return
        val normalizedProposal = proposal.copy(
            title = proposal.title.trim().ifEmpty { "未命名项目" },
            platform = proposal.platform.ifBlank { fallbackPlatform },
            durationTag = proposal.durationTag.ifBlank { fallbackDurationTag },
        )
        val originSnapshot = PlanOrigin(
            keywords = originContext.generatedKeywords,
            source = originContext.source.label,
            proposals = originContext.proposals.toList(),
            selected = if (originContext.proposals.isEmpty()) 0 else selectedIndex.coerceIn(0, originContext.proposals.lastIndex),
        )
        scope.launch {
            creatingProposalKey = proposalKey
            try {
                repo.createProject(
                    CreateProjectRequest(
                        name = normalizedProposal.title,
                        description = normalizedProposal.planningBrief(generatedKeywords),
                        platform = normalizedProposal.platform,
                        durationTag = normalizedProposal.durationTag,
                        collabMode = collabMode,
                    ),
                ).onSuccess { created ->
                    val originSaved = try {
                        withContext(Dispatchers.IO) {
                            PlanStore.saveOrigin(
                                context = context,
                                session = session,
                                projectId = created.id,
                                origin = originSnapshot,
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        false
                    }
                    onCreated?.invoke()
                    onShowMessage(
                        if (originSaved) {
                            "已基于「${normalizedProposal.title}」创建工作台"
                        } else {
                            "已基于「${normalizedProposal.title}」创建工作台，但未能保留原始方案对比"
                        },
                    )
                    onProjectCreated(created.id)
                }.onFailure {
                    onFeedback(it.message ?: "创建失败")
                }
            } finally {
                creatingProposalKey = null
            }
        }
    }

    fun reload() {
        scope.launch {
            loading = true
            themeError = null
            try {
                repo.fetchThemes(
                    duration = DurationFilters[selectedDurationIdx].second,
                    platform = null,
                    antiCliche = false,
                ).onSuccess {
                    themes = it
                }.onFailure { err ->
                    val message = err.message ?: "加载主题库失败"
                    themeError = message
                    onShowMessage(message)
                }
            } finally {
                loading = false
            }
        }
    }

    fun addInspirationItem(
        rawText: String,
        onFeedback: (String) -> Unit = onShowMessage,
        notifySuccess: Boolean = false,
    ) {
        val cleaned = rawText.trim().take(MAX_INSPIRATION_LENGTH)
        if (cleaned.isEmpty()) {
            onFeedback("请输入灵感元素")
            return
        }
        if (session.inspirations.size >= MAX_INSPIRATIONS) {
            onFeedback("灵感篮已满（最多 $MAX_INSPIRATIONS 项）")
            return
        }
        if (cleaned in session.inspirations) {
            onFeedback("「$cleaned」已在灵感篮中")
            return
        }
        scope.launch {
            val added = repo.sessionStore.addInspiration(cleaned)
            if (added) {
                if (notifySuccess) {
                    onFeedback("已收入灵感篮「$cleaned」")
                }
            } else {
                onFeedback(
                    if (session.inspirations.size >= MAX_INSPIRATIONS) {
                        "灵感篮已满（最多 $MAX_INSPIRATIONS 项）"
                    } else {
                        "该灵感已存在或超出限制"
                    },
                )
            }
        }
    }

    fun removeInspirationItem(item: String) {
        scope.launch {
            repo.sessionStore.removeInspiration(item)
        }
    }

    fun randomBoostBasket() {
        val current = session.inspirations
        if (current.size >= MAX_INSPIRATIONS) {
            onShowMessage("灵感篮已满（最多 $MAX_INSPIRATIONS 项）")
            return
        }
        val candidates = CrossDomainPresets.filterNot { it in current }
        if (candidates.isEmpty()) {
            onShowMessage("跨界预设已全部在篮中")
            return
        }
        val desiredCount = if (current.isEmpty()) 2 else 1
        val picks = candidates.shuffled().take(minOf(desiredCount, MAX_INSPIRATIONS - current.size))
        scope.launch {
            var addedCount = 0
            picks.forEach { pick ->
                if (repo.sessionStore.addInspiration(pick)) {
                    addedCount++
                }
            }
            if (addedCount > 0) {
                onShowMessage("已加入「${picks.joinToString("、")}」")
            }
        }
    }

    fun runCollision(
        targetInspirations: List<String> = session.inspirations,
        targetReverseMode: Boolean = reverseMode,
        targetPlatform: String = selectedPlatform,
        targetDurationTag: String = activeDurationTag,
        fixedKeywords: String? = null,
    ) {
        if (colliding) return
        val keywords = fixedKeywords ?: buildCollisionKeywords(targetInspirations, targetReverseMode)
        if (keywords.isBlank()) {
            onShowMessage("请先添加至少 1 个灵感元素")
            return
        }

        val previous = collisionResult
        val alternate = previous?.generatedKeywords == keywords && !previous.alternate
        val request = AiRemixRequest(platform = targetPlatform, durationTag = targetDurationTag,
            keywords = keywords, alternate = alternate)
        focus.clearFocus()
        colliding = true
        scope.launch {
            try {
                val response = repo.aiRemixThemes(request).getOrNull()?.takeIf { it.proposals.isNotEmpty() }
                val result = response ?: localCollision(request)
                collisionErrorNeedsLogin = response == null && !session.isLoggedIn
                collisionError = when {
                    collisionErrorNeedsLogin -> "未登录，已使用本地构思"
                    response == null -> "服务暂不可用，已使用本地构思"
                    else -> null
                }
                collisionResult = CollisionResultContext(
                    generatedKeywords = keywords,
                    source = if (result.mode == "live") CollisionSource.AI else CollisionSource.LOCAL,
                    platform = targetPlatform,
                    durationTag = targetDurationTag,
                    reverseMode = targetReverseMode,
                    alternate = alternate,
                    proposals = result.proposals,
                )
                panelExpanded = false
                listState.scrollToItem(0)
            } finally {
                colliding = false
            }
        }
    }

    LaunchedEffect(selectedDurationIdx, session.baseUrl, session.offlineMode) {
        reload()
    }

    LaunchedEffect(collisionResult == null) {
        if (collisionResult == null) {
            closeStudio()
        }
    }

    LaunchedEffect(studioFeedbackVersion) {
        if (studioFeedbackMessage != null) {
            delay(STUDIO_FEEDBACK_DURATION_MS)
            studioFeedbackMessage = null
        }
    }

    val dialogResult = collisionResult
    if (studioOpen && dialogResult != null) {
        CollisionStudioDialog(
            result = dialogResult,
            route = studioRoute,
            planIndex = studioPlanIndex,
            busy = creatingProposalKey != null,
            feedbackMessage = studioFeedbackMessage,
            onSelectTab = { tab ->
                studioRoute = tab
                studioReturnTab = tab
            },
            onBack = ::handleStudioBack,
            onClose = ::closeStudio,
            onPlan = { index ->
                if (index in dialogResult.proposals.indices) {
                    if (studioRoute == STUDIO_ROUTE_MAP || studioRoute == STUDIO_ROUTE_COMPARE) {
                        studioReturnTab = studioRoute
                    }
                    studioPlanIndex = index
                    studioRoute = STUDIO_ROUTE_PLAN
                }
            },
            onCollect = { raw ->
                addInspirationItem(
                    rawText = raw,
                    onFeedback = ::showStudioFeedback,
                    notifySuccess = true,
                )
            },
            onExpandIdea = { nodeText ->
                val expandedKeywords = buildExpandedKeywords(nodeText, dialogResult.generatedKeywords)
                if (expandedKeywords.isBlank()) {
                    showStudioFeedback("未识别到有效方向")
                } else {
                    closeStudio()
                    runCollision(
                        targetReverseMode = dialogResult.reverseMode,
                        targetPlatform = dialogResult.platform,
                        targetDurationTag = dialogResult.durationTag,
                        fixedKeywords = expandedKeywords,
                    )
                }
            },
            onCreate = { editedProposal, collabMode ->
                createProjectFromProposal(
                    proposal = editedProposal,
                    generatedKeywords = dialogResult.generatedKeywords,
                    fallbackPlatform = dialogResult.platform,
                    fallbackDurationTag = dialogResult.durationTag,
                    originContext = dialogResult,
                    selectedIndex = studioPlanIndex,
                    collabMode = collabMode,
                    proposalKey = "studio_plan_${studioPlanIndex}_${editedProposal.title}",
                    onFeedback = ::showStudioFeedback,
                    onCreated = ::closeStudio,
                )
            },
        )
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "creation_header") {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = LingGouColors.EspressoInk)) { append("开始") }
                            withStyle(SpanStyle(color = LingGouColors.WarmTaupe)) { append("创作") }
                        },
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    LiquidGlassPillButton(
                        hazeState = hazeState,
                        text = "挑参考",
                        leadingIcon = Icons.Rounded.GridView,
                        height = 48.dp,
                        onClick = ::openGalleryWithDraftSaved,
                    )
                }
            }
        }

        item(key = "direct_idea_card") {
            key(draftSessionKey) {
                val pending = pendingNotesSave
                val draftReady = loadedDraftKey == draftSessionKey
                val importEnabled = draftReady && !creatingDirectIdea && creatingProposalKey == null && pending == null
                val summaryEnabled = draftReady && !creatingDirectIdea && !importReading && pending == null
                val isCurrentDraft = {
                    draftSessionKey == latestDraftSessionKey &&
                        loadedDraftKey == latestDraftSessionKey
                }
                DirectIdeaEntryCard(
                    ideaText = ideaText,
                    customName = customName,
                    selectedPlatform = ideaPlatform,
                    importedNotes = importedNotes,
                    creating = creatingDirectIdea,
                    busyElsewhere = creatingProposalKey != null,
                    importReading = importReading,
                    importEnabled = importEnabled,
                    importSummaryEnabled = summaryEnabled,
                    errorMessage = directIdeaError,
                    pendingProjectName = pending?.projectName,
                    onIdeaChange = {
                        if (isCurrentDraft()) {
                            ideaText = it
                            directIdeaError = null
                            pendingNotesSave = null
                        }
                    },
                    onCustomNameChange = {
                        if (isCurrentDraft()) {
                            customName = clipUtf16Safe(it, MAX_PROJECT_NAME_CHARS)
                            directIdeaError = null
                            pendingNotesSave = null
                        }
                    },
                    onSelectPlatform = {
                        if (isCurrentDraft()) ideaPlatform = it
                    },
                    onApplyImport = { merged ->
                        if (isCurrentDraft() &&
                            !creatingDirectIdea &&
                            creatingProposalKey == null &&
                            pendingNotesSave == null
                        ) {
                            val nextPlatform = merged.platform.takeIf { it in supportedPlatforms } ?: ideaPlatform
                            val nextImported = if (nextPlatform == "DESKTOP") {
                                merged.imported
                            } else {
                                merged.imported.copy(tech = stripDesktopSelectionHeader(merged.imported.tech))
                            }
                            ideaText = merged.idea
                            customName = merged.customName
                            ideaPlatform = nextPlatform
                            importedNotes = nextImported
                            directIdeaError = null
                            pendingNotesSave = null
                        }
                    },
                    onImportMessage = { message ->
                        if (isCurrentDraft()) onShowMessage(message)
                    },
                    onImportBusyChange = { busy ->
                        if (isCurrentDraft()) {
                            importReading = busy
                        }
                    },
                    onUpdateImported = { notes ->
                        if (isCurrentDraft()) {
                            importedNotes = notes
                            directIdeaError = null
                            pendingNotesSave = null
                        }
                    },
                    onClearDraft = {
                        if (isCurrentDraft()) {
                            ideaText = ""
                            customName = ""
                            importedNotes = PlanNotes()
                            directIdeaError = null
                            pendingNotesSave = null
                            scope.launch {
                                if (draftSessionKey == latestDraftSessionKey) {
                                    withContext(Dispatchers.IO) {
                                        IdeaDraftStore.clear(context, session)
                                    }
                                }
                            }
                        }
                    },
                    onOpenPendingProject = pending?.let { target ->
                        {
                            onProjectCreated(target.projectId)
                        }
                    },
                    onSubmit = ::submitDirectIdea,
                )
            }
        }

        item(key = "inspiration_section_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "找灵感",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = LingGouColors.EspressoInk,
                    )
                    LiquidGlassPillButton(
                        hazeState = hazeState,
                        text = "灵感篮 ${inspirations.size}/$MAX_INSPIRATIONS",
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        height = 48.dp,
                        onClick = { panelExpanded = !panelExpanded },
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DurationFilters.forEachIndexed { idx, (label, _) ->
                        val selected = idx == selectedDurationIdx
                        Box(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(CircleShape)
                                .background(if (selected) LingGouColors.ActivePillFill else LingGouColors.ChipUnselectedBg)
                                .border(
                                    0.8.dp,
                                    if (selected) Color(0x45FFFFFF) else LingGouColors.HairlineInk,
                                    CircleShape,
                                )
                                .clickable(role = Role.Tab) { selectedDurationIdx = idx }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) Color.White else LingGouColors.WarmTaupe,
                            )
                        }
                    }
                }
            }
        }

        if (!panelExpanded && inspirations.isNotEmpty() && collisionResult == null) {
            item(key = "collision_preview_strip") {
                CollisionPreviewStrip(
                    inspirations = inspirations,
                    onExpand = { panelExpanded = true },
                )
            }
        }

        if (panelExpanded) {
            item(key = "collision_panel") {
                CollisionPanel(
                    inspirations = inspirations,
                    selectedPlatform = selectedPlatform,
                    activeDurationLabel = activeDurationLabel,
                    reverseMode = reverseMode,
                    colliding = colliding,
                    onAddInspiration = { addInspirationItem(it) },
                    onRemoveInspiration = ::removeInspirationItem,
                    onRandomBoost = ::randomBoostBasket,
                    onSelectPlatform = { selectedPlatform = it },
                    onToggleReverseMode = { reverseMode = !reverseMode },
                    onCollide = { runCollision() },
                    onCollapse = { panelExpanded = false },
                )
            }
        }

        val activeResult = collisionResult
        if (activeResult != null) {
            item(key = "collision_results_header") {
                CollisionResultsHeader(
                    result = activeResult,
                    errorNotice = collisionError,
                    errorActionLabel = if (collisionErrorNeedsLogin) "去登录" else "重试 AI",
                    colliding = colliding,
                    onReroll = {
                        runCollision(
                            targetReverseMode = activeResult.reverseMode,
                            targetPlatform = activeResult.platform,
                            targetDurationTag = activeResult.durationTag,
                            fixedKeywords = activeResult.generatedKeywords,
                        )
                    },
                    onErrorAction = {
                        if (collisionErrorNeedsLogin) {
                            onRequireLogin()
                        } else {
                            runCollision(
                                targetInspirations = session.inspirations,
                                targetReverseMode = activeResult.reverseMode,
                                targetPlatform = activeResult.platform,
                                targetDurationTag = activeResult.durationTag,
                                fixedKeywords = activeResult.generatedKeywords,
                            )
                        }
                    },
                    onClear = {
                        closeStudio()
                        collisionResult = null
                        collisionError = null
                        collisionErrorNeedsLogin = false
                    },
                )
            }

            item(key = "collision_studio_actions") {
                CollisionStudioEntryRow(
                    onOpenMap = { openStudioTab(STUDIO_ROUTE_MAP) },
                    onOpenCompare = { openStudioTab(STUDIO_ROUTE_COMPARE) },
                )
            }

            itemsIndexed(
                items = activeResult.proposals,
                key = { idx, p -> "proposal_${idx}_${p.title}_${p.platform}" },
            ) { idx, p ->
                val proposalKey = "proposal_${idx}_${p.title}_${p.platform}"
                CollisionProposalCard(
                    proposal = p,
                    source = activeResult.source,
                    creating = creatingProposalKey == proposalKey,
                    onCreateProject = { collabMode ->
                        createProjectFromProposal(
                            proposal = p,
                            generatedKeywords = activeResult.generatedKeywords,
                            fallbackPlatform = activeResult.platform,
                            fallbackDurationTag = activeResult.durationTag,
                            originContext = activeResult,
                            selectedIndex = idx,
                            collabMode = collabMode,
                            proposalKey = proposalKey,
                        )
                    },
                )
            }
        }

        if (loading) {
            item(key = "themes_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = LingGouColors.SunsetApricot)
                }
            }
        } else if (themeError != null && themes.isEmpty()) {
            item(key = "themes_error") {
                ThemeStateCard(
                    title = "主题库暂时加载失败",
                    subtitle = themeError ?: "请检查网络后重试",
                    actionText = "重新加载",
                    onAction = ::reload,
                )
            }
        } else if (themes.isEmpty()) {
            item(key = "themes_empty") {
                ThemeStateCard(
                    title = "当前筛选下暂无主题",
                    subtitle = "可以切回全部工期，或点顶部灵感篮生成新选题。",
                    actionText = "重置筛选",
                    onAction = {
                        selectedDurationIdx = 0
                    },
                )
            }
        } else {
            items(themes, key = { it.id }) { theme ->
                val themeKey = "theme_${theme.id}"
                ThemeShowcaseCard(
                    theme = theme,
                    previewUrls = theme.previewImages.map { repo.resolveAssetUrl(it, session.baseUrl) },
                    imageLoader = repo.imageLoader,
                    creating = creatingProposalKey == themeKey,
                    onCreateProject = {
                        if (!session.isLoggedIn) {
                            onShowMessage("请先登录后再创建作品")
                            onRequireLogin()
                        } else if (creatingProposalKey == null && !creatingDirectIdea) {
                            scope.launch {
                                creatingProposalKey = themeKey
                                try {
                                    repo.createProject(
                                        CreateProjectRequest(
                                            name = theme.title,
                                            description = theme.subtitle,
                                            platform = theme.platform,
                                            durationTag = theme.durationTag,
                                            collabMode = COLLAB_MODE_SOLO,
                                            themeId = theme.id,
                                        ),
                                    ).onSuccess { created ->
                                        val initialFeatures = extractInitialFeatures(theme.highlights.joinToString("\n"))
                                        val initialNotes = PlanNotes(
                                            background = clipUtf16Safe(theme.subtitle.trim(), MAX_PLAN_NOTE_CHARS),
                                            features = serializeFeatures(initialFeatures),
                                        )
                                        if (initialNotes.background.isNotBlank() || initialNotes.features.isNotBlank()) {
                                            runCatching {
                                                withContext(Dispatchers.IO) {
                                                    PlanStore.saveNotes(context, session, created.id, initialNotes)
                                                }
                                            }.onFailure { err ->
                                                if (err is CancellationException) throw err
                                            }
                                        }
                                        onShowMessage("已基于「${theme.title}」建立作品")
                                        onProjectCreated(created.id)
                                    }.onFailure { onShowMessage(it.message ?: "立项失败") }
                                } finally {
                                    creatingProposalKey = null
                                }
                            }
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DirectIdeaEntryCard(
    ideaText: String,
    customName: String,
    selectedPlatform: String,
    importedNotes: PlanNotes,
    creating: Boolean,
    busyElsewhere: Boolean,
    importReading: Boolean,
    importEnabled: Boolean,
    importSummaryEnabled: Boolean,
    errorMessage: String?,
    pendingProjectName: String?,
    onIdeaChange: (String) -> Unit,
    onCustomNameChange: (String) -> Unit,
    onSelectPlatform: (String) -> Unit,
    onApplyImport: (IdeaDraft) -> Unit,
    onImportMessage: (String) -> Unit,
    onImportBusyChange: (Boolean) -> Unit,
    onUpdateImported: (PlanNotes) -> Unit,
    onClearDraft: () -> Unit,
    onOpenPendingProject: (() -> Unit)?,
    onSubmit: () -> Unit,
) {
    val isOverLimit = ideaText.length > MAX_IDEA_INPUT_CHARS
    val isOverSummaryLimit = !isOverLimit && ideaText.trim().length > MAX_PROJECT_DESC_CHARS
    var desktopSelectorOpen by rememberSaveable { mutableStateOf(false) }
    val previewName = remember(ideaText) {
        if (ideaText.isBlank()) "" else extractSafeProjectName(ideaText)
    }
    val currentDraft = IdeaDraft(
        idea = ideaText,
        customName = customName,
        platform = selectedPlatform,
        imported = importedNotes,
    )
    val hasDraft = currentDraft.hasContent || importedNotes.hasImportedText()
    val editingEnabled = !creating && !importReading
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = LingGouColors.EspressoInk,
        unfocusedTextColor = LingGouColors.EspressoInk,
        focusedContainerColor = LingGouColors.AlmondTile,
        unfocusedContainerColor = LingGouColors.AlmondTile,
        focusedBorderColor = LingGouColors.EspressoInk,
        unfocusedBorderColor = LingGouColors.WarmTaupe.copy(alpha = 0.35f),
        cursorColor = LingGouColors.EspressoInk,
    )

    PorcelainCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "从想法开始",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = LingGouColors.EspressoInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                RequirementImportAction(
                    draft = currentDraft,
                    enabled = importEnabled,
                    onApply = onApplyImport,
                    onMessage = onImportMessage,
                    onBusyChange = onImportBusyChange,
                )
                if (hasDraft) {
                    TextButton(
                        onClick = onClearDraft,
                        enabled = editingEnabled,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = "清空",
                            fontSize = 12.sp,
                            color = LingGouColors.WarmTaupe,
                            maxLines = 1,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = ideaText,
                onValueChange = onIdeaChange,
                enabled = editingEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 104.dp),
                minLines = 3,
                maxLines = 6,
                placeholder = {
                    Text(
                        text = "写下想做的产品，每行可写一条具体功能",
                        color = LingGouColors.WarmTaupe,
                        fontSize = 13.sp,
                    )
                },
                isError = isOverLimit,
                supportingText = {
                    Text(
                        text = when {
                            isOverLimit -> "已超出 $MAX_IDEA_INPUT_CHARS 字上限（${ideaText.length}/$MAX_IDEA_INPUT_CHARS），请精简后再提交"
                            isOverSummaryLimit -> "${ideaText.length}/$MAX_IDEA_INPUT_CHARS · 完整内容写入规划草稿，简介显示前 $MAX_PROJECT_DESC_CHARS 字"
                            else -> "${ideaText.length}/$MAX_IDEA_INPUT_CHARS"
                        },
                        color = if (isOverLimit) LingGouColors.DangerSignal else LingGouColors.MutedTaupe,
                        fontSize = 11.sp,
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
            )

            ImportedRequirementSummary(
                notes = importedNotes,
                enabled = importSummaryEnabled,
                onUpdate = onUpdateImported,
            )

            OutlinedTextField(
                value = customName,
                onValueChange = onCustomNameChange,
                enabled = editingEnabled,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("作品名称（选填）", fontSize = 12.sp) },
                placeholder = {
                    Text(
                        text = if (previewName.isNotEmpty()) "默认：$previewName" else "留空将从描述自动提取",
                        color = LingGouColors.WarmTaupe,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlatformOptions.forEach { (code, label) ->
                    val selected = selectedPlatform == code
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(if (selected) LingGouColors.ActivePillFill else LingGouColors.ChipUnselectedBg)
                            .border(
                                0.8.dp,
                                if (selected) Color(0x45FFFFFF) else LingGouColors.HairlineInk,
                                CircleShape,
                            )
                            .clickable(enabled = editingEnabled, role = Role.RadioButton) {
                                if (code != "DESKTOP" && selectedPlatform == "DESKTOP") {
                                    val strippedTech = stripDesktopSelectionHeader(importedNotes.tech)
                                    if (strippedTech != importedNotes.tech) {
                                        onUpdateImported(importedNotes.copy(tech = strippedTech))
                                    }
                                }
                                onSelectPlatform(code)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.White else LingGouColors.WarmTaupe,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (selectedPlatform == "DESKTOP") {
                DesktopSelectorRow(
                    tech = importedNotes.tech,
                    enabled = editingEnabled,
                    onClick = { desktopSelectorOpen = true },
                )
                if (desktopSelectorOpen) {
                    DesktopSelectorSheet(
                        initialTech = importedNotes.tech,
                        maxChars = MAX_PLAN_NOTE_CHARS,
                        onDismiss = { desktopSelectorOpen = false },
                        onConfirm = { nextTech ->
                            desktopSelectorOpen = false
                            onUpdateImported(importedNotes.copy(tech = nextTech))
                        },
                    )
                }
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    fontSize = 12.sp,
                    color = LingGouColors.DangerSignal,
                )
            }

            ApricotPrimaryButton(
                text = when {
                    creating && pendingProjectName != null -> "正在写入..."
                    creating -> "正在创建..."
                    pendingProjectName != null -> "重试写入草稿"
                    else -> "开始规划"
                },
                enabled = editingEnabled && !busyElsewhere && (pendingProjectName != null || (ideaText.isNotBlank() && !isOverLimit)),
                modifier = Modifier.fillMaxWidth(),
                onClick = onSubmit,
            )

            if (pendingProjectName != null && onOpenPendingProject != null) {
                TextButton(
                    onClick = onOpenPendingProject,
                    enabled = editingEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "打开已创建作品「$pendingProjectName」（保留此草稿）",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.EspressoInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeStateCard(
    title: String,
    subtitle: String,
    actionText: String,
    onAction: () -> Unit,
) {
    PorcelainCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = LingGouColors.EspressoInk,
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = LingGouColors.WarmTaupe,
            )
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(LingGouColors.PrimaryApricot)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 16.dp, vertical = 7.dp),
            ) {
                Text(
                    text = actionText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LingGouColors.OnPrimaryInk,
                )
            }
        }
    }
}

@Composable
private fun ThemeShowcaseCard(
    theme: ProjectThemeDto,
    previewUrls: List<String>,
    imageLoader: coil.ImageLoader,
    creating: Boolean,
    onCreateProject: () -> Unit,
) {
    PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = theme.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = LingGouColors.EspressoInk,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LingGouColors.ApricotWash)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = theme.badge.replace("3天急救", "3 天速成").replace("2周课设", "2 周课设"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.SunsetApricot,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = theme.subtitle,
                fontSize = 13.sp,
                color = LingGouColors.WarmTaupe,
            )

            if (previewUrls.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LingGouColors.AlmondTile)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    previewUrls.take(3).forEach { url ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(106.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(LingGouColors.CardSolid),
                        ) {
                            AsyncImage(
                                model = url,
                                imageLoader = imageLoader,
                                contentDescription = theme.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "避坑：${theme.pitfalls}",
                fontSize = 12.sp,
                color = LingGouColors.WarmTaupe,
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${platformOptionLabel(theme.platform)} · 难度 ${"★".repeat(theme.difficulty)}",
                    fontSize = 11.sp,
                    color = LingGouColors.MutedTaupe,
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(CircleShape)
                        .background(if (creating) LingGouColors.AlmondTile else LingGouColors.PrimaryApricot)
                        .clickable(enabled = !creating, onClick = onCreateProject)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (creating) "创建中..." else "使用模板",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (creating) LingGouColors.WarmTaupe else LingGouColors.OnPrimaryInk,
                    )
                }
            }
        }
    }
}
