package com.linggou.app.feature.project

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.parseDynamicDraft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val VisualErrorBg = Color(0xFF2D1919)
internal val VisualErrorText = Color(0xFFFFB4AB)
private val SkillRefBadgeBg = Color(0xFF2B251B)
private val SkillRefBadgeText = Color(0xFFE7C287)

/**
 * 独立可复用的界面设计全屏弹窗（含 PlanStore 持久化与失败重试）。
 * 可从 PlanBook 或任意项目页面直接调用。
 */
@Composable
internal fun VisualDesignFlowDialog(
    project: ProjectDetailDto,
    session: SessionState,
    repo: LingGouRepository,
    origin: PlanOrigin?,
    notes: PlanNotes,
    onSaved: (PlanNotes) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saving by remember(project.id) { mutableStateOf(false) }
    var errorMessage by remember(project.id) { mutableStateOf<String?>(null) }

    fun saveNotes(updatedNotes: PlanNotes) {
        if (saving) return
        scope.launch {
            saving = true
            errorMessage = null
            val ok = withContext(Dispatchers.IO) {
                PlanStore.saveNotes(context, session, project.id, updatedNotes)
            }
            saving = false
            if (ok) {
                onSaved(updatedNotes)
            } else {
                errorMessage = "保存界面设计失败，请检查存储空间后重试"
            }
        }
    }

    VisualDesignDialog(
        project = project,
        session = session,
        repo = repo,
        origin = origin,
        notes = notes,
        saving = saving,
        errorMessage = errorMessage,
        onClearError = { errorMessage = null },
        onConfirm = { selectedStyleId ->
            saveNotes(
                notes.copy(
                    visualStyleId = selectedStyleId,
                    dynamicDraftJson = "",
                    dynamicDraftKey = "",
                ),
            )
        },
        onDismiss = {
            if (!saving) onDismiss()
        },
        onConfirmDraft = { styleId, draftJson, draftKey ->
            saveNotes(
                notes.copy(
                    visualStyleId = styleId,
                    dynamicDraftJson = draftJson,
                    dynamicDraftKey = draftKey,
                ),
            )
        },
    )
}

/**
 * 纯状态驱动的界面设计选择与静态设计稿全屏弹窗。
 * 取消不会覆盖外部状态；确认后由调用方决定持久化方式。
 */
@Composable
internal fun VisualDesignDialog(
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    notes: PlanNotes,
    session: SessionState = SessionState(),
    repo: LingGouRepository? = null,
    saving: Boolean = false,
    errorMessage: String? = null,
    onClearError: () -> Unit = {},
    onConfirm: (visualStyleId: String) -> Unit,
    onDismiss: () -> Unit,
    onConfirmDraft: ((styleId: String, dynamicDraftJson: String, dynamicDraftKey: String) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val planCtx = remember(project, origin, notes) {
        resolveAgentPackPlanContext(project, origin, notes)
    }
    val skillMeta = remember(project.pageSkill) {
        resolveDesignSkillPreviewMeta(project.pageSkill)
    }
    val featureRefs = remember(planCtx.features) {
        planCtx.features.mapIndexed { idx, title ->
            VisualFeatureRef(
                id = "F${(idx + 1).toString().padStart(2, '0')}",
                title = title,
            )
        }
    }
    val recommendation = remember(project, origin, planCtx.features) {
        recommendVisualStyle(
            projectName = planCtx.projectName,
            description = project.description,
            keywords = origin?.keywords.orEmpty().ifBlank { planCtx.briefKeywords },
            features = planCtx.features,
            platform = project.platform,
        )
    }
    val recommendedPreset = remember(recommendation.styleId) {
        findVisualStyle(recommendation.styleId) ?: VisualDesignPresets.CalmUtility
    }

    val initialSelection = remember(project.id, notes.visualStyleId, recommendation.styleId) {
        findVisualStyle(notes.visualStyleId)?.id ?: recommendation.styleId
    }
    var selectedStyleId by remember(project.id, notes.visualStyleId) {
        mutableStateOf(initialSelection)
    }
    var userPickedStyle by remember(project.id, notes.visualStyleId) {
        mutableStateOf(findVisualStyle(notes.visualStyleId) != null)
    }

    val activePreset = remember(selectedStyleId) { findVisualStyle(selectedStyleId) }
    val activeBlueprint = remember(project, project.pageSkill, origin, planCtx, activePreset, featureRefs) {
        activePreset?.let { preset ->
            buildVisualDesignBlueprint(
                projectName = planCtx.projectName,
                platform = project.platform,
                description = project.description,
                keywords = origin?.keywords.orEmpty().ifBlank { planCtx.briefKeywords },
                style = preset,
                features = featureRefs,
                pageSkill = project.pageSkill,
            )
        }
    }
    val projectLayoutDisplay = remember(project.layoutTemplate) {
        dynamicDraftLayoutDisplay(project)
    }
    val projectPaletteName = remember(project.paletteName) {
        project.paletteName?.trim().orEmpty()
    }
    val projectOriginalPalette = remember(project.palette) {
        dynamicDraftOriginalPalette(project.palette)
    }
    val selectedPresetName = activePreset?.name?.trim().orEmpty()
    val selectedPresetDisplay = selectedPresetName.ifBlank { "沿用原方案" }
    val selectedPresetBadge = when {
        activePreset == null -> ""
        userPickedStyle -> "用户已选"
        else -> "本地推荐"
    }
    val paletteFallbackText = remember(selectedPresetName) {
        dynamicDraftPaletteFallbackText(selectedPresetName.ifBlank { null })
    }
    val skillRuleSummary = remember(project.pageSkill) {
        dynamicDraftSkillRuleSummary(project.pageSkill)
    }
    val currentDraftKey = remember(project, planCtx.features, selectedStyleId) {
        dynamicDraftKey(project, planCtx.features, selectedStyleId)
    }
    val savedDynamicDraft = remember(project.id, notes.visualStyleId, notes.dynamicDraftJson, notes.dynamicDraftKey, planCtx.features) {
        matchingDynamicDraft(project, planCtx.features, notes)
    }
    val draftStateKey = remember(project.id, notes.visualStyleId, notes.dynamicDraftJson, notes.dynamicDraftKey) {
        "${project.id}|${notes.visualStyleId}|${notes.dynamicDraftKey}|${notes.dynamicDraftJson}"
    }
    var aiDraft by remember(draftStateKey) { mutableStateOf(savedDynamicDraft) }
    var aiDraftJson by remember(draftStateKey) {
        mutableStateOf(if (savedDynamicDraft != null) notes.dynamicDraftJson.trim() else "")
    }
    var aiDraftKey by remember(draftStateKey) {
        mutableStateOf(if (savedDynamicDraft != null) currentDraftKey else "")
    }
    var usingAiDraft by remember(draftStateKey) { mutableStateOf(savedDynamicDraft != null) }
    var previewPageIndex by remember(project.id, selectedStyleId) { mutableIntStateOf(0) }
    var draftPhase by remember(project.id) { mutableStateOf<DynamicDraftPhase>(DynamicDraftPhase.Idle) }
    var draftNotice by remember(project.id) { mutableStateOf<String?>(null) }
    var draftNoticeIsError by remember(project.id) { mutableStateOf(false) }
    var showDraftConsent by remember(project.id) { mutableStateOf(false) }
    var showDraftUnconfigured by remember(project.id) { mutableStateOf(false) }
    var activeDraftRequestId by remember(project.id) { mutableIntStateOf(0) }
    var activeDraftJob by remember(project.id) { mutableStateOf<Job?>(null) }
    var zoomDraftPageIndex by remember(project.id) { mutableIntStateOf(-1) }

    val adviceScopeKey = remember(project.id, project.pageSkill?.id, project.pageSkill?.slug, session.isAiConfigured) {
        "${project.id}|${project.pageSkill?.id ?: 0}|${project.pageSkill?.slug.orEmpty()}|${session.isAiConfigured}"
    }
    val latestProjectId by rememberUpdatedState(project.id)
    val latestScopeKey by rememberUpdatedState(adviceScopeKey)
    var adviceState by remember(adviceScopeKey) {
        mutableStateOf<VisualAdviceUiState>(VisualAdviceUiState.Idle)
    }
    var showUnconfiguredGuide by remember(adviceScopeKey) { mutableStateOf(false) }
    var activeAdviceRequestId by remember(adviceScopeKey) { mutableIntStateOf(0) }
    var activeAdviceJob by remember(adviceScopeKey) { mutableStateOf<Job?>(null) }

    val modelLabel = remember(session.aiProvider, session.aiModel) {
        formatVisualAdviceModelLabel(session)
    }

    fun cancelAdviceRequest(resetToIdle: Boolean) {
        activeAdviceRequestId += 1
        activeAdviceJob?.cancel()
        activeAdviceJob = null
        if (resetToIdle) {
            adviceState = VisualAdviceUiState.Idle
        }
    }

    fun startAiAdviceRequest() {
        val targetRepo = repo ?: return
        if (!session.isAiConfigured || saving) return
        if (adviceState is VisualAdviceUiState.Loading) return
        val reqId = activeAdviceRequestId + 1
        activeAdviceRequestId = reqId
        activeAdviceJob?.cancel()

        val targetProjectId = project.id
        val targetScopeKey = adviceScopeKey
        val targetModelLabel = modelLabel
        val request = buildVisualAdviceRequest(
            project = project,
            planCtx = planCtx,
            selectedStyleId = selectedStyleId,
            allowAi = true,
        )
        adviceState = VisualAdviceUiState.Loading(modelLabel = targetModelLabel)

        val job = scope.launch {
            try {
                val response = targetRepo.assistPlan(request)
                if (!isActive || reqId != activeAdviceRequestId || targetProjectId != latestProjectId || targetScopeKey != latestScopeKey) {
                    return@launch
                }
                adviceState = resolveVisualAdviceUiState(response, targetModelLabel)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (reqId == activeAdviceRequestId && targetProjectId == latestProjectId && targetScopeKey == latestScopeKey) {
                    adviceState = VisualAdviceUiState.Unavailable(
                        reason = "获取 AI 设计建议失败，已保留本地推荐。",
                    )
                }
            } finally {
                if (reqId == activeAdviceRequestId && targetScopeKey == latestScopeKey) {
                    activeAdviceJob = null
                }
            }
        }
        activeAdviceJob = job
    }

    DisposableEffect(adviceScopeKey) {
        onDispose {
            activeAdviceRequestId += 1
            activeAdviceJob?.cancel()
            activeAdviceJob = null
        }
    }

    val latestDraftProjectId by rememberUpdatedState(project.id)
    val latestDraftStyleId by rememberUpdatedState(selectedStyleId)
    val latestDraftFeatures by rememberUpdatedState(planCtx.features)

    fun cancelDraftGeneration(clearNotice: Boolean = false) {
        activeDraftRequestId += 1
        activeDraftJob?.cancel()
        activeDraftJob = null
        draftPhase = DynamicDraftPhase.Idle
        if (clearNotice) {
            draftNotice = null
            draftNoticeIsError = false
        }
    }

    fun startDraftGeneration() {
        val targetRepo = repo ?: return
        if (!session.isAiConfigured || saving) return
        if (draftPhase is DynamicDraftPhase.Loading) return
        if (activeBlueprint == null) return
        val targetProjectId = project.id
        val targetStyleId = selectedStyleId
        val targetFeatures = planCtx.features
        val targetFeatureCount = targetFeatures.size
        val targetModelLabel = modelLabel
        val targetKey = dynamicDraftKey(project, targetFeatures, targetStyleId)
        val request = buildDynamicDraftRequest(project, planCtx, targetStyleId, true)
        val reqId = activeDraftRequestId + 1
        activeDraftRequestId = reqId
        activeDraftJob?.cancel()
        showDraftConsent = false
        showDraftUnconfigured = false
        draftNotice = null
        draftNoticeIsError = false
        draftPhase = DynamicDraftPhase.Loading(modelLabel = targetModelLabel)

        val job = scope.launch {
            try {
                val result = targetRepo.assistPlan(request)
                if (!isActive ||
                    reqId != activeDraftRequestId ||
                    targetProjectId != latestDraftProjectId ||
                    targetStyleId != latestDraftStyleId ||
                    targetFeatures != latestDraftFeatures
                ) {
                    return@launch
                }
                val data = result.getOrNull()
                val parsed = if (data != null && data.live) {
                    parseDynamicDraft(data.text, targetFeatureCount)
                } else {
                    null
                }
                if (data != null && data.live && parsed != null) {
                    aiDraft = parsed
                    aiDraftJson = data.text.trim()
                    aiDraftKey = targetKey
                    usingAiDraft = true
                    previewPageIndex = 0
                    zoomDraftPageIndex = -1
                    draftNotice = null
                    draftNoticeIsError = false
                } else {
                    val detail = when {
                        data != null && !data.live -> data.text.trim()
                        result.isFailure -> result.exceptionOrNull()?.message.orEmpty()
                        else -> ""
                    }
                    val hasPreviousDraft = aiDraft != null && aiDraftKey == targetKey
                    draftNotice = resolveDynamicDraftFailureNotice(
                        detail = detail,
                        hasPreviousDraft = hasPreviousDraft,
                    )
                    draftNoticeIsError = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (reqId == activeDraftRequestId &&
                    targetProjectId == latestDraftProjectId &&
                    targetStyleId == latestDraftStyleId &&
                    targetFeatures == latestDraftFeatures
                ) {
                    val hasPreviousDraft = aiDraft != null && aiDraftKey == targetKey
                    draftNotice = resolveDynamicDraftFailureNotice(
                        detail = e.message.orEmpty(),
                        hasPreviousDraft = hasPreviousDraft,
                    )
                    draftNoticeIsError = true
                }
            } finally {
                if (reqId == activeDraftRequestId) {
                    draftPhase = DynamicDraftPhase.Idle
                    activeDraftJob = null
                }
            }
        }
        activeDraftJob = job
    }

    DisposableEffect(project.id) {
        onDispose {
            activeDraftRequestId += 1
            activeDraftJob?.cancel()
            activeDraftJob = null
        }
    }

    fun selectStyle(targetId: String) {
        if (saving) return
        userPickedStyle = true
        if (targetId == selectedStyleId) return
        val wasLoading = draftPhase is DynamicDraftPhase.Loading
        if (wasLoading) {
            cancelDraftGeneration()
        }
        selectedStyleId = targetId
        usingAiDraft = false
        showDraftConsent = false
        zoomDraftPageIndex = -1
        draftNotice = if (wasLoading) "已切换配置，本次 AI 生成已取消。" else null
        draftNoticeIsError = false
    }

    val showAiDraft = usingAiDraft &&
        aiDraft != null &&
        aiDraftJson.isNotBlank() &&
        aiDraftKey == currentDraftKey &&
        activeBlueprint != null
    val activeAiDraft = if (showAiDraft) aiDraft else null
    val aiDraftBlueprint = remember(activeBlueprint, activeAiDraft) {
        if (activeBlueprint != null && activeAiDraft != null && activeAiDraft.pages.isNotEmpty()) {
            adaptDynamicBlueprintPages(activeBlueprint, activeAiDraft)
        } else {
            activeBlueprint
        }
    }
    val cachedMatchingDraft = aiDraft != null && aiDraftKey == currentDraftKey
    val staleDraftHint = when {
        aiDraft != null && aiDraftKey != currentDraftKey ->
            "当前配置或首版功能与已生成的 AI 稿不一致，请重新生成。"
        aiDraft == null && savedDynamicDraft == null && notes.dynamicDraftJson.isNotBlank() ->
            "项目配置或首版功能已变化，原保存的 AI 设计稿已失效，请重新生成。"
        else -> null
    }
    val displayedDraftNotice = draftNotice ?: staleDraftHint
    val displayedDraftNoticeIsError = draftNotice != null && draftNoticeIsError

    fun submitConfirm() {
        if (saving) return
        if (draftPhase is DynamicDraftPhase.Loading) return
        val draftSaver = onConfirmDraft
        if (draftSaver != null &&
            usingAiDraft &&
            aiDraft != null &&
            aiDraftJson.isNotBlank() &&
            aiDraftKey == currentDraftKey
        ) {
            draftSaver(selectedStyleId, aiDraftJson, currentDraftKey)
        } else {
            onConfirm(selectedStyleId)
        }
    }

    val handleDismiss = {
        if (!saving) {
            cancelAdviceRequest(resetToIdle = false)
            cancelDraftGeneration()
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = handleDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !saving,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = LingGouColors.PorcelainBase,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding(),
            ) {
                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "界面设计",
                            color = LingGouColors.EspressoInk,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Text(
                            text = planCtx.projectName,
                            color = LingGouColors.WarmTaupe,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .stringersTactilePress(enabled = !saving, onClick = handleDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(LingGouColors.AlmondTile)
                                .border(1.dp, LingGouColors.HairlineInk, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭",
                                tint = if (saving) LingGouColors.WarmTaupe else LingGouColors.EspressoInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 1.dp)

                // Error banner with retry
                if (!errorMessage.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(VisualErrorBg)
                            .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(16.dp))
                            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = errorMessage,
                            color = VisualErrorText,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(CircleShape)
                                .background(LingGouColors.AlmondTile)
                                .stringersTactilePress(
                                    enabled = !saving && draftPhase !is DynamicDraftPhase.Loading,
                                ) {
                                    submitConfirm()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "重试",
                                color = LingGouColors.EspressoInk,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .stringersTactilePress(onClick = onClearError),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭提示",
                                tint = VisualErrorText,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }

                // Scrollable body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Local recommendation strip + AI picker trigger (no card nesting)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(LingGouColors.JadeWash)
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "本地推荐",
                                color = LingGouColors.JadeSignal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = "${recommendedPreset.name} · ${recommendation.reason}",
                            color = LingGouColors.WarmTaupe,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.weight(1f),
                        )
                        if (repo != null) {
                            val isAiActive = adviceState !is VisualAdviceUiState.Idle || showUnconfiguredGuide
                            AiAdviceTriggerPill(
                                label = "AI 选方案",
                                active = isAiActive,
                                enabled = !saving && adviceState !is VisualAdviceUiState.Loading,
                                onClick = {
                                    if (!session.isAiConfigured) {
                                        showUnconfiguredGuide = !showUnconfiguredGuide
                                    } else {
                                        showUnconfiguredGuide = false
                                        adviceState = when (adviceState) {
                                            VisualAdviceUiState.Consent -> VisualAdviceUiState.Idle
                                            else -> VisualAdviceUiState.Consent
                                        }
                                    }
                                },
                            )
                        }
                    }

                    // AI dynamic design draft entry: generate consent, loading, notice
                    DynamicDraftEntrySection(
                        modelLabel = modelLabel,
                        disclosure = describeDynamicDraftDisclosure(
                            planCtx = planCtx,
                            skillMeta = skillMeta,
                            styleName = selectedPresetDisplay,
                            layoutName = projectLayoutDisplay,
                        ),
                        skillName = skillMeta.name,
                        styleName = selectedPresetDisplay,
                        layoutName = projectLayoutDisplay,
                        palette = projectOriginalPalette,
                        isAiConfigured = session.isAiConfigured,
                        showUnconfiguredGuide = showDraftUnconfigured,
                        showConsent = showDraftConsent && session.isAiConfigured,
                        loading = draftPhase is DynamicDraftPhase.Loading,
                        enabled = !saving,
                        hasGeneratedDraft = aiDraft != null,
                        notice = displayedDraftNotice,
                        noticeIsError = displayedDraftNoticeIsError,
                        onPrimaryClick = {
                            if (!saving && draftPhase !is DynamicDraftPhase.Loading) {
                                when {
                                    repo == null -> {
                                        showDraftConsent = false
                                        draftNotice = "当前入口未连接 AI 服务，仅可使用本地风格示意。"
                                        draftNoticeIsError = false
                                    }
                                    !session.isAiConfigured -> {
                                        showDraftConsent = false
                                        showDraftUnconfigured = !showDraftUnconfigured
                                    }
                                    activeBlueprint == null -> {
                                        showDraftConsent = false
                                        draftNotice = "请先选择上方任一视觉预设，再生成专属设计稿。"
                                        draftNoticeIsError = false
                                    }
                                    else -> {
                                        showDraftUnconfigured = false
                                        draftNotice = null
                                        draftNoticeIsError = false
                                        showDraftConsent = !showDraftConsent
                                    }
                                }
                            }
                        },
                        onConsentCancel = {
                            if (!saving) showDraftConsent = false
                        },
                        onConsentConfirm = { startDraftGeneration() },
                        onCancelLoading = { cancelDraftGeneration() },
                        onDismissUnconfigured = { showDraftUnconfigured = false },
                        paletteName = projectPaletteName,
                        skillRuleSummary = skillRuleSummary,
                        presetBadge = selectedPresetBadge,
                    )

                    // AI advice compact panel (consent / loading / live result / local fallback / unconfigured guide)
                    if (repo != null) {
                        VisualAdviceSection(
                            isAiConfigured = session.isAiConfigured,
                            showUnconfiguredGuide = showUnconfiguredGuide,
                            state = adviceState,
                            selectedStyleId = selectedStyleId,
                            modelLabel = modelLabel,
                            disclosure = describeVisualAdviceDisclosure(planCtx, skillMeta, modelLabel),
                            enabled = !saving,
                            onDismissUnconfigured = { showUnconfiguredGuide = false },
                            onConsentConfirm = { startAiAdviceRequest() },
                            onConsentCancel = { adviceState = VisualAdviceUiState.Idle },
                            onCancelLoading = { cancelAdviceRequest(resetToIdle = true) },
                            onPreviewStyle = { targetId ->
                                if (findVisualStyle(targetId) != null) {
                                    selectStyle(targetId)
                                }
                            },
                            onRetry = { adviceState = VisualAdviceUiState.Consent },
                            onDismissPanel = { adviceState = VisualAdviceUiState.Idle },
                        )
                    }

                    // Style choice pills (>= 48dp touch height)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VisualDesignPresets.all.forEach { preset ->
                            StyleOptionPill(
                                label = preset.name,
                                isSelected = selectedStyleId == preset.id,
                                isRecommended = preset.id == recommendation.styleId,
                                enabled = !saving,
                                onClick = { selectStyle(preset.id) },
                            )
                        }
                        StyleOptionPill(
                            label = "沿用原方案",
                            isSelected = selectedStyleId == VISUAL_STYLE_ORIGINAL,
                            isRecommended = false,
                            enabled = !saving,
                            onClick = { selectStyle(VISUAL_STYLE_ORIGINAL) },
                        )
                    }

                    // Active design skill banner (clear name + role + built-in vs text-only notice)
                    if (!showAiDraft) {
                        DesignSkillPreviewBanner(meta = skillMeta)
                    }

                    val currentAiDraft = activeAiDraft
                    val currentBlueprint = aiDraftBlueprint
                    if (showAiDraft && currentAiDraft != null && currentBlueprint != null && currentAiDraft.pages.isNotEmpty()) {
                        DynamicDraftPreviewCard(
                            project = project,
                            blueprint = currentBlueprint,
                            draft = currentAiDraft,
                            selectedPageIndex = previewPageIndex,
                            imageLoader = repo?.imageLoader,
                            enabled = !saving,
                            onSelectPage = { idx ->
                                previewPageIndex = idx
                                zoomDraftPageIndex = -1
                            },
                            onBackToLocal = {
                                usingAiDraft = false
                                previewPageIndex = 0
                                zoomDraftPageIndex = -1
                                draftNotice = null
                                draftNoticeIsError = false
                            },
                            onZoomPage = { idx -> zoomDraftPageIndex = idx },
                        )
                        val safeAiPageIndex = previewPageIndex.coerceIn(
                            0,
                            (currentAiDraft.pages.size - 1).coerceAtLeast(0),
                        )
                        val selectedAiPage = currentAiDraft.pages.getOrNull(safeAiPageIndex)
                        HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 1.dp)
                        DynamicDraftInfoStrip(
                            skillName = skillMeta.name,
                            palette = projectOriginalPalette,
                            layoutLabel = selectedAiPage?.let { page -> dynamicDraftLayout(project, page) }.orEmpty(),
                            paletteName = projectPaletteName,
                            paletteFallbackText = paletteFallbackText,
                        )
                    } else if (activePreset != null && activeBlueprint != null) {
                        val effectiveStyle = activeBlueprint.style
                        if (cachedMatchingDraft) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "已生成的 AI 设计稿仍匹配当前配置",
                                    color = LingGouColors.WarmTaupe,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                CompactTextAction(
                                    label = "查看 AI 稿",
                                    enabled = !saving,
                                    onClick = {
                                        usingAiDraft = true
                                        previewPageIndex = 0
                                        zoomDraftPageIndex = -1
                                        draftNotice = null
                                        draftNoticeIsError = false
                                    },
                                )
                            }
                        }
                        // Concise style traits & override scope
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = effectiveStyle.summary,
                                color = LingGouColors.EspressoInk,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Skill 定风格，预设调整布局和色调。",
                                color = LingGouColors.WarmTaupe,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                            )
                        }

                        // Static design draft: dark shell, external page pager and local demo boundary
                        val previewPages = activeBlueprint.pages
                        val selectedPageIndex = previewPageIndex.coerceIn(
                            0,
                            (previewPages.size - 1).coerceAtLeast(0),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(LingGouColors.CardSolid)
                                .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(24.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "静态设计稿",
                                    color = LingGouColors.EspressoInk,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "本地示例 · 风格示意，非客户专属页面",
                                    color = LingGouColors.WarmTaupe,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                previewPages.forEachIndexed { idx, page ->
                                    val selected = idx == selectedPageIndex
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .stringersTactilePress(enabled = !saving) {
                                                previewPageIndex = idx
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(34.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (selected) {
                                                        LingGouColors.ActivePillFill
                                                    } else {
                                                        LingGouColors.AlmondTile
                                                    },
                                                )
                                                .border(
                                                    width = 1.dp,
                                                    color = if (selected) {
                                                        LingGouColors.EspressoInk.copy(alpha = 0.42f)
                                                    } else {
                                                        LingGouColors.HairlineInk
                                                    },
                                                    shape = CircleShape,
                                                )
                                                .padding(horizontal = 8.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = page.tabLabel,
                                                color = if (selected) {
                                                    LingGouColors.EspressoInk
                                                } else {
                                                    LingGouColors.WarmTaupe
                                                },
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                            // Static Compose design draft (read-only layout, no business state inside)
                            VisualDesignStaticPreview(
                                blueprint = activeBlueprint,
                                pageIndex = selectedPageIndex,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        // Key design parameters summary (flat list separated by hairline)
                        HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 1.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DesignTraitRow("布局构图", effectiveStyle.layoutName)
                            DesignTraitRow("字体层级", effectiveStyle.typographyDesc)
                            DesignTraitRow("主操作位", effectiveStyle.actionPlacement)
                        }
                    } else {
                        // Keep original scheme view
                        PorcelainCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 22.dp,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "沿用项目原方案",
                                    color = LingGouColors.EspressoInk,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "保留项目原有的布局模板、色板与设计 Skill 配置，不额外生成视觉预设设计文件。",
                                    color = LingGouColors.WarmTaupe,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                )
                                HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 1.dp)
                                DesignTraitRow(
                                    "当前布局",
                                    projectLayoutDisplay,
                                )
                                DesignTraitRow(
                                    "当前色板",
                                    when {
                                        projectPaletteName.isNotBlank() && projectOriginalPalette.isNotEmpty() ->
                                            "$projectPaletteName · ${projectOriginalPalette.joinToString(" / ")}"
                                        projectPaletteName.isNotBlank() -> projectPaletteName
                                        projectOriginalPalette.isNotEmpty() ->
                                            projectOriginalPalette.joinToString(" / ")
                                        else -> "未指定主题色板"
                                    },
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                }

                // Bottom action bar (safe height 52dp)
                HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LingGouColors.PorcelainBase)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = handleDismiss,
                        enabled = !saving,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, LingGouColors.HairlineInk),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = LingGouColors.AlmondTile,
                            contentColor = LingGouColors.EspressoInk,
                            disabledContainerColor = LingGouColors.AlmondTile,
                            disabledContentColor = LingGouColors.WarmTaupe,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.weight(0.85f).height(52.dp),
                    ) {
                        Text(
                            text = "取消",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }

                    if (saving) {
                        Row(
                            modifier = Modifier
                                .weight(1.35f)
                                .height(52.dp)
                                .clip(CircleShape)
                                .background(LingGouColors.AlmondTile)
                                .border(1.dp, LingGouColors.HairlineInk, CircleShape),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = LingGouColors.EspressoInk,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "保存中…",
                                color = LingGouColors.EspressoInk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    } else {
                        val isDraftLoading = draftPhase is DynamicDraftPhase.Loading
                        val confirmLabel = when {
                            showAiDraft -> "确认使用 AI 设计稿"
                            activePreset != null -> "确认使用${activePreset.name}"
                            else -> "确认沿用原方案"
                        }
                        ApricotPrimaryButton(
                            text = confirmLabel,
                            leadingIcon = Icons.Rounded.Check,
                            enabled = !isDraftLoading,
                            modifier = Modifier.weight(1.35f),
                            onClick = { submitConfirm() },
                        )
                    }
                }
            }
        }
    }

    val zoomDraftPage = activeAiDraft?.let { draft ->
        if (zoomDraftPageIndex in draft.pages.indices) draft.pages[zoomDraftPageIndex] else null
    }
    if (showAiDraft && zoomDraftPage != null && aiDraftBlueprint != null) {
        DynamicDraftZoomDialog(
            project = project,
            blueprint = aiDraftBlueprint,
            page = zoomDraftPage,
            imageLoader = repo?.imageLoader,
            onDismiss = { zoomDraftPageIndex = -1 },
        )
    }
}

@Composable
private fun AiAdviceTriggerPill(
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (active) LingGouColors.ActivePillFill else LingGouColors.AlmondTile
    val border = if (active) LingGouColors.EspressoInk.copy(alpha = 0.35f) else LingGouColors.HairlineInk
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .stringersTactilePress(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(34.dp)
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, border, CircleShape)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = if (enabled) LingGouColors.EspressoInk else LingGouColors.WarmTaupe,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                color = if (enabled) LingGouColors.EspressoInk else LingGouColors.WarmTaupe,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DesignSkillPreviewBanner(meta: DesignSkillPreviewMeta) {
    val badgeBg = if (meta.isBuiltIn) LingGouColors.AlmondTile else SkillRefBadgeBg
    val badgeFg = if (meta.isBuiltIn) LingGouColors.EspressoInk else SkillRefBadgeText

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LingGouColors.CardSolid)
            .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "设计 Skill · ${meta.name}",
                color = LingGouColors.EspressoInk,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(badgeBg)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = meta.badge,
                    color = badgeFg,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = meta.effect,
            color = LingGouColors.WarmTaupe,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
    }
}

@Composable
private fun VisualAdviceSection(
    isAiConfigured: Boolean,
    showUnconfiguredGuide: Boolean,
    state: VisualAdviceUiState,
    selectedStyleId: String,
    modelLabel: String,
    disclosure: String,
    enabled: Boolean,
    onDismissUnconfigured: () -> Unit,
    onConsentConfirm: () -> Unit,
    onConsentCancel: () -> Unit,
    onCancelLoading: () -> Unit,
    onPreviewStyle: (String) -> Unit,
    onRetry: () -> Unit,
    onDismissPanel: () -> Unit,
) {
    if (!isAiConfigured) {
        if (!showUnconfiguredGuide) return
        PorcelainCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SourceBadge(label = "本地来源", isLiveAi = false)
                    CompactTextAction(
                        label = "收起",
                        enabled = true,
                        onClick = onDismissUnconfigured,
                    )
                }
                Text(
                    text = "暂未配置 AI 接口。请前往「$AI_SETTINGS_ENTRY_PATH」开启并填写接口配置；当前离线预览与手工选方案完全可用。",
                    color = LingGouColors.WarmTaupe,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }
        return
    }

    when (state) {
        VisualAdviceUiState.Idle -> Unit
        VisualAdviceUiState.Consent -> {
            PorcelainCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "确认发送资料给 AI 选方案",
                        color = LingGouColors.EspressoInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = disclosure,
                        color = LingGouColors.WarmTaupe,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                    Text(
                        text = "目标模型：$modelLabel · 仅生成建议，不会自动覆盖或保存当前选择",
                        color = LingGouColors.MutedTaupe,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CompactPillButton(
                            label = "取消",
                            primary = false,
                            enabled = enabled,
                            modifier = Modifier.weight(0.8f),
                            onClick = onConsentCancel,
                        )
                        CompactPillButton(
                            label = "同意并请求 AI",
                            primary = true,
                            enabled = enabled,
                            modifier = Modifier.weight(1.2f),
                            onClick = onConsentConfirm,
                        )
                    }
                }
            }
        }
        is VisualAdviceUiState.Loading -> {
            PorcelainCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = LingGouColors.JadeSignal,
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = "正在请求 ${state.modelLabel} 分析方案…",
                        color = LingGouColors.EspressoInk,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f),
                    )
                    CompactTextAction(
                        label = "取消",
                        enabled = true,
                        onClick = onCancelLoading,
                    )
                }
            }
        }
        is VisualAdviceUiState.Ready -> {
            val isAlreadyPreviewing = selectedStyleId == state.preset.id
            PorcelainCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SourceBadge(label = "AI 建议 · ${state.modelLabel}", isLiveAi = true)
                        Spacer(Modifier.weight(1f))
                        CompactTextAction(
                            label = "重问",
                            enabled = enabled,
                            onClick = onRetry,
                        )
                    }
                    Text(
                        text = "推荐方案：${state.preset.name}",
                        color = LingGouColors.EspressoInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = state.advice.reason,
                        color = LingGouColors.EspressoInk,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                    HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 1.dp)
                    Text(
                        text = "可操作建议：${state.advice.actionableTip}",
                        color = LingGouColors.WarmTaupe,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CompactPillButton(
                            label = if (isAlreadyPreviewing) "已切换至${state.preset.name}" else "预览此方案",
                            primary = !isAlreadyPreviewing,
                            enabled = enabled,
                            modifier = Modifier.weight(1f),
                            onClick = { onPreviewStyle(state.preset.id) },
                        )
                    }
                    Text(
                        text = "点击预览仅切换界面效果，仍需点击底部确认按钮才会保存。",
                        color = LingGouColors.MutedTaupe,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                }
            }
        }
        is VisualAdviceUiState.Unavailable -> {
            PorcelainCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SourceBadge(label = "本地来源 · 未获取有效 AI 建议", isLiveAi = false)
                        Spacer(Modifier.weight(1f))
                        CompactTextAction(
                            label = "收起",
                            enabled = enabled,
                            onClick = onDismissPanel,
                        )
                    }
                    Text(
                        text = state.reason,
                        color = LingGouColors.WarmTaupe,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                    CompactPillButton(
                        label = "重新请求 AI",
                        primary = false,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onRetry,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SourceBadge(
    label: String,
    isLiveAi: Boolean,
) {
    val bg = if (isLiveAi) LingGouColors.JadeWash else LingGouColors.AlmondTile
    val fg = if (isLiveAi) LingGouColors.JadeSignal else LingGouColors.WarmTaupe
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun CompactPillButton(
    label: String,
    primary: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = when {
        !enabled -> LingGouColors.AlmondTile
        primary -> LingGouColors.PrimaryApricot
        else -> LingGouColors.AlmondTile
    }
    val fg = when {
        !enabled -> LingGouColors.WarmTaupe
        primary -> LingGouColors.OnPrimaryInk
        else -> LingGouColors.EspressoInk
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .stringersTactilePress(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, LingGouColors.HairlineInk, CircleShape)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = fg,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun CompactTextAction(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .stringersTactilePress(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (enabled) LingGouColors.EspressoInk else LingGouColors.WarmTaupe,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun StyleOptionPill(
    label: String,
    isSelected: Boolean,
    isRecommended: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (isSelected) LingGouColors.ActivePillFill else LingGouColors.ChipUnselectedBg
    val border = if (isSelected) LingGouColors.EspressoInk.copy(alpha = 0.45f) else LingGouColors.HairlineInk
    val fg = if (isSelected) LingGouColors.EspressoInk else LingGouColors.WarmTaupe

    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .stringersTactilePress(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(38.dp)
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, border, CircleShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isRecommended) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(LingGouColors.JadeSignal),
                )
            }
            Text(
                text = label,
                color = fg,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun DesignTraitRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            color = LingGouColors.WarmTaupe,
            fontSize = 12.sp,
            modifier = Modifier.width(64.dp),
        )
        Text(
            text = value,
            color = LingGouColors.EspressoInk,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f),
        )
    }
}
