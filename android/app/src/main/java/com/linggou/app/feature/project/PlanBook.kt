package com.linggou.app.feature.project

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.ProjectDetailDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.IOException

private const val MAX_NOTE_CHARS = 400
private val ErrorBannerBg = Color(0xFF2D1919)
private val ErrorBannerText = Color(0xFFFFB4AB)

internal object PlanStore {
    private const val PREFS_NAME = "linggou_plan_book_store"
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun scopeKey(session: SessionState, projectId: Int): String {
        if (session.offlineMode) return "offline_$projectId"
        val normalizedUrl = session.baseUrl.trim().trimEnd('/').lowercase()
        val encodedUrl = Base64.encodeToString(
            normalizedUrl.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP
        )
        return "online_${encodedUrl}_${session.userId}_$projectId"
    }

    fun saveOrigin(
        context: Context,
        session: SessionState,
        projectId: Int,
        origin: PlanOrigin
    ): Boolean = runCatching {
        val raw = json.encodeToString(PlanOrigin.serializer(), origin)
        prefs(context).edit().putString("origin_${scopeKey(session, projectId)}", raw).commit()
    }.getOrDefault(false)

    fun loadOrigin(
        context: Context,
        session: SessionState,
        projectId: Int
    ): Result<PlanOrigin?> = runCatching {
        val raw = prefs(context).getString("origin_${scopeKey(session, projectId)}", null)
            ?: return@runCatching null
        json.decodeFromString(PlanOrigin.serializer(), raw)
    }

    fun saveNotes(
        context: Context,
        session: SessionState,
        projectId: Int,
        notes: PlanNotes
    ): Boolean = runCatching {
        val raw = json.encodeToString(PlanNotes.serializer(), notes)
        prefs(context).edit().putString("notes_${scopeKey(session, projectId)}", raw).commit()
    }.getOrDefault(false)

    fun loadNotes(
        context: Context,
        session: SessionState,
        projectId: Int
    ): Result<PlanNotes> = runCatching {
        val raw = prefs(context).getString("notes_${scopeKey(session, projectId)}", null)
            ?: return@runCatching PlanNotes()
        json.decodeFromString(PlanNotes.serializer(), raw)
    }
}

private data class NoteFieldSpec(
    val key: String,
    val label: String,
    val placeholder: String,
    val read: (PlanNotes) -> String,
    val write: (PlanNotes, String) -> PlanNotes
)

private val PlanNoteFields = listOf(
    NoteFieldSpec("background", "项目背景", "说明选题缘起、实际场景与希望解决的具体问题", { it.background }) { n, v -> n.copy(background = v) },
    NoteFieldSpec("audience", "目标用户与痛点", "面向哪类用户，在什么场景下面临哪些具体痛点？", { it.audience }) { n, v -> n.copy(audience = v) },
    NoteFieldSpec("reason", "方案选型理由", "为何选择当前方案，相比其他备选思路有哪些取舍依据？", { it.reason }) { n, v -> n.copy(reason = v) },
    NoteFieldSpec("innovation", "核心亮点与创新", "相比同类产品，本项目最突出的价值是什么？", { it.innovation }) { n, v -> n.copy(innovation = v) },
    NoteFieldSpec("features", "首版功能", "每行填写一个面向用户的核心功能，例如：\n扫码记录笔记\n按课程标签检索", { it.features }) { n, v -> n.copy(features = v) },
    NoteFieldSpec("flow", "核心业务流程", "用户从进入应用到完成主目标的关键步骤", { it.flow }) { n, v -> n.copy(flow = v) },
    NoteFieldSpec("tech", "技术架构与选型", "客户端、后端、存储及核心依赖与实现方案", { it.tech }) { n, v -> n.copy(tech = v) },
    NoteFieldSpec("schedule", "开发排期与里程碑", "各阶段交付目标与关键时间节点安排", { it.schedule }) { n, v -> n.copy(schedule = v) },
    NoteFieldSpec("risk", "潜在风险与应对", "技术、进度或数据风险及对应降级预案", { it.risk }) { n, v -> n.copy(risk = v) },
    NoteFieldSpec("acceptance", "验收标准与指标", "功能完整性、性能或体验等可量化验收要求", { it.acceptance }) { n, v -> n.copy(acceptance = v) }
)

private data class PlanFeedback(val text: String, val isError: Boolean)
private enum class DiscardTarget { CLOSE, PREVIEW }

@Composable
internal fun PlanBook(
    project: ProjectDetailDto,
    session: SessionState,
    repo: LingGouRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scopeToken = remember(project.id, session.offlineMode, session.baseUrl, session.userId) {
        "${session.offlineMode}|${session.baseUrl}|${session.userId}|${project.id}"
    }

    var loading by remember(scopeToken) { mutableStateOf(true) }
    var editing by remember(scopeToken) { mutableStateOf(false) }
    var busy by remember(scopeToken) { mutableStateOf(false) }
    var origin by remember(scopeToken) { mutableStateOf<PlanOrigin?>(null) }
    var savedNotes by remember(scopeToken) { mutableStateOf(PlanNotes()) }
    var draftNotes by remember(scopeToken) { mutableStateOf(PlanNotes()) }
    var feedback by remember(scopeToken) { mutableStateOf<PlanFeedback?>(null) }
    var discardTarget by remember(scopeToken) { mutableStateOf<DiscardTarget?>(null) }
    var assistFieldKey by remember(scopeToken) { mutableStateOf<String?>(null) }
    var showVisualDesign by remember(scopeToken) { mutableStateOf(false) }

    val hasUnsaved = draftNotes != savedNotes
    val sections = remember(project, origin, savedNotes) { buildPlan(project, origin, savedNotes) }
    val currentVisualStyle = remember(savedNotes.visualStyleId) { findVisualStyle(savedNotes.visualStyleId) }
    val recommendedVisualName = remember(project, origin, savedNotes) {
        val ctx = resolveAgentPackPlanContext(project, origin, savedNotes)
        val rec = recommendVisualStyle(
            projectName = ctx.projectName,
            description = project.description,
            keywords = origin?.keywords.orEmpty().ifBlank { ctx.briefKeywords },
            features = ctx.features,
            platform = project.platform,
        )
        findVisualStyle(rec.styleId)?.name ?: VisualDesignPresets.CalmUtility.name
    }
    val latestName by rememberUpdatedState(project.name)
    val latestSections by rememberUpdatedState(sections)

    LaunchedEffect(scopeToken) {
        loading = true
        val (loadedOrigin, loadedNotes, readErr) = withContext(Dispatchers.IO) {
            val oRes = PlanStore.loadOrigin(context, session, project.id)
            val nRes = PlanStore.loadNotes(context, session, project.id)
            val err = when {
                oRes.isFailure && nRes.isFailure -> "读取本地草稿与选题记录失败"
                nRes.isFailure -> "读取本地草稿失败，已重置为空白草稿"
                oRes.isFailure -> "读取选题记录失败，预览将基于项目数据生成"
                else -> null
            }
            Triple(oRes.getOrNull(), nRes.getOrElse { PlanNotes() }, err)
        }
        origin = loadedOrigin
        savedNotes = loadedNotes
        draftNotes = loadedNotes
        if (readErr != null) feedback = PlanFeedback(readErr, true)
        loading = false
    }

    fun exportToUri(uri: Uri?, label: String, writer: (java.io.OutputStream) -> Unit) {
        if (uri == null || busy) return
        scope.launch {
            busy = true
            feedback = null
            try {
                withContext(Dispatchers.IO) {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("无法打开目标文件")
                    out.use {
                        writer(it)
                        it.flush()
                    }
                }
                feedback = PlanFeedback("已保存$label", false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                feedback = PlanFeedback("导出${label}失败：${e.message ?: "写入异常"}", true)
            } finally {
                busy = false
            }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        exportToUri(uri, "PDF") { out -> writePlanPdf(latestName, latestSections, out) }
    }

    val mdLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        exportToUri(uri, "Markdown") { out ->
            val content = planMarkdown(latestName, latestSections)
            out.write(content.toByteArray(Charsets.UTF_8))
        }
    }

    fun saveDraft() {
        if (busy) return
        assistFieldKey = null
        val pending = draftNotes
        scope.launch {
            busy = true
            val ok = withContext(Dispatchers.IO) {
                PlanStore.saveNotes(context, session, project.id, pending)
            }
            busy = false
            if (ok) {
                savedNotes = pending
                editing = false
                feedback = PlanFeedback("草稿已保存，预览已更新", false)
            } else {
                feedback = PlanFeedback("保存失败，请检查存储空间后重试", true)
            }
        }
    }

    fun requestClose() {
        if (busy) return
        assistFieldKey = null
        if (hasUnsaved) discardTarget = DiscardTarget.CLOSE else onDismiss()
    }

    fun requestToggleMode() {
        if (busy) return
        assistFieldKey = null
        if (editing) {
            if (hasUnsaved) discardTarget = DiscardTarget.PREVIEW else editing = false
        } else {
            draftNotes = savedNotes
            feedback = null
            editing = true
        }
    }

    Dialog(
        onDismissRequest = ::requestClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = LingGouColors.PorcelainBase
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
            ) {
                PlanTopBar(
                    title = project.name.ifBlank { "项目规划书" },
                    editing = editing,
                    busy = busy,
                    onToggleMode = ::requestToggleMode,
                    onClose = ::requestClose
                )
                HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 1.dp)

                feedback?.let { msg ->
                    FeedbackBanner(feedback = msg, onClear = { feedback = null })
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        loading -> CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center).size(28.dp),
                            color = LingGouColors.EspressoInk,
                            strokeWidth = 2.5.dp
                        )
                        editing -> PlanEditorList(
                            notes = draftNotes,
                            enabled = !busy,
                            platform = project.platform,
                            onChange = { draftNotes = it },
                            onAssist = { field -> if (!busy) assistFieldKey = field.key },
                            onLimitExceeded = { message -> feedback = PlanFeedback(message, true) },
                        )
                        else -> PlanPreviewList(
                            sections = sections,
                            currentVisualStyle = currentVisualStyle,
                            recommendedVisualName = recommendedVisualName,
                            enabled = !busy,
                            onOpenVisualDesign = { if (!busy) showVisualDesign = true },
                        )
                    }
                }

                HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 1.dp)
                PlanBottomBar(
                    editing = editing,
                    busy = busy || loading,
                    hasUnsaved = hasUnsaved,
                    onExportPdf = { pdfLauncher.launch(buildExportName(project.name, "pdf")) },
                    onExportMd = { mdLauncher.launch(buildExportName(project.name, "md")) },
                    onCancelEdit = ::requestToggleMode,
                    onSaveDraft = ::saveDraft
                )
            }
        }
    }

    discardTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { discardTarget = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = LingGouColors.CardSolid,
            titleContentColor = LingGouColors.EspressoInk,
            textContentColor = LingGouColors.WarmTaupe,
            title = { Text("未保存的修改", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text("当前草稿尚未保存，确定放弃修改吗？", fontSize = 14.sp, lineHeight = 20.sp) },
            confirmButton = {
                TextButton(
                    onClick = {
                        draftNotes = savedNotes
                        assistFieldKey = null
                        discardTarget = null
                        if (target == DiscardTarget.CLOSE) onDismiss() else editing = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = LingGouColors.EspressoInk)
                ) { Text("放弃修改", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { discardTarget = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = LingGouColors.WarmTaupe)
                ) { Text("继续编辑") }
            }
        )
    }

    val activeAssistField = if (editing) {
        assistFieldKey?.let { key -> PlanNoteFields.firstOrNull { it.key == key } }
    } else {
        null
    }
    if (activeAssistField != null) {
        val assistContext = remember(
            scopeToken,
            activeAssistField.key,
            project,
            origin,
            draftNotes,
            session.isAiConfigured
        ) {
            buildPlanAssistContext(
                scopeToken = scopeToken,
                field = activeAssistField,
                project = project,
                origin = origin,
                draftNotes = draftNotes,
                isAiConfigured = session.isAiConfigured
            )
        }
        PlanAssistDialog(
            context = assistContext,
            repo = repo,
            onAdopt = { adoptedText ->
                if (editing && !busy && assistFieldKey == activeAssistField.key) {
                    draftNotes = activeAssistField.write(draftNotes, adoptedText.take(MAX_NOTE_CHARS))
                    assistFieldKey = null
                }
            },
            onDismiss = { assistFieldKey = null }
        )
    }

    if (showVisualDesign && !editing && !loading) {
        VisualDesignFlowDialog(
            project = project,
            session = session,
            repo = repo,
            origin = origin,
            notes = savedNotes,
            onSaved = { updatedNotes ->
                savedNotes = updatedNotes
                draftNotes = updatedNotes
                showVisualDesign = false
                val applied = findVisualStyle(updatedNotes.visualStyleId)
                feedback = PlanFeedback(
                    text = if (applied != null) {
                        "已采用界面设计：${applied.name}，第 7 章已同步"
                    } else {
                        "已恢复沿用原方案，第 7 章已同步"
                    },
                    isError = false,
                )
            },
            onDismiss = { showVisualDesign = false },
        )
    }
}

@Composable
private fun PlanTopBar(
    title: String,
    editing: Boolean,
    busy: Boolean,
    onToggleMode: () -> Unit,
    onClose: () -> Unit
) {
    val toggleBg = when {
        busy -> LingGouColors.AlmondTile
        editing -> LingGouColors.ActivePillFill
        else -> LingGouColors.AlmondTile
    }
    val toggleContent = if (busy) LingGouColors.WarmTaupe else LingGouColors.EspressoInk

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = LingGouColors.EspressoInk,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 10.dp)
        )
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .stringersTactilePress(enabled = !busy, onClick = onToggleMode),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .height(38.dp)
                    .clip(CircleShape)
                    .background(toggleBg)
                    .border(1.dp, LingGouColors.HairlineInk, CircleShape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (editing) Icons.Rounded.Visibility else Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = toggleContent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (editing) "预览" else "编辑",
                    color = toggleContent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(48.dp)
                .stringersTactilePress(enabled = !busy, onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(LingGouColors.AlmondTile)
                    .border(1.dp, LingGouColors.HairlineInk, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭",
                    tint = if (busy) LingGouColors.WarmTaupe else LingGouColors.EspressoInk,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun FeedbackBanner(feedback: PlanFeedback, onClear: () -> Unit) {
    val bgColor = if (feedback.isError) ErrorBannerBg else LingGouColors.AlmondTile
    val textColor = if (feedback.isError) ErrorBannerText else LingGouColors.EspressoInk
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(16.dp))
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!feedback.isError) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(LingGouColors.JadeSignal)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = feedback.text,
            color = textColor,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .stringersTactilePress(onClick = onClear),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "关闭提示",
                tint = if (feedback.isError) ErrorBannerText else LingGouColors.WarmTaupe,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun PlanPreviewList(
    sections: List<PlanSection>,
    currentVisualStyle: VisualStylePreset?,
    recommendedVisualName: String,
    enabled: Boolean,
    onOpenVisualDesign: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "visual_design_entry") {
            PorcelainCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = LingGouColors.JadeSignal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "界面设计",
                                color = LingGouColors.EspressoInk,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = if (currentVisualStyle != null) {
                                "当前：${currentVisualStyle.name} · 已同步第 7 章与开发包"
                            } else {
                                "沿用原方案 · 本地推荐 $recommendedVisualName"
                            },
                            color = LingGouColors.WarmTaupe,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .stringersTactilePress(enabled = enabled, onClick = onOpenVisualDesign),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (currentVisualStyle != null) LingGouColors.ActivePillFill else LingGouColors.PrimaryApricot
                                )
                                .border(1.dp, LingGouColors.HairlineInk, CircleShape)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (currentVisualStyle != null) "切换风格" else "预览设计",
                                color = if (currentVisualStyle != null) LingGouColors.EspressoInk else LingGouColors.OnPrimaryInk,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        itemsIndexed(sections, key = { index, item -> "${index}_${item.title}" }) { index, section ->
            PorcelainCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(LingGouColors.JadeWash)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "%02d".format(index + 1),
                                color = LingGouColors.JadeSignal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = section.title,
                            color = LingGouColors.EspressoInk,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 22.sp,
                            modifier = Modifier.weight(1f)
                        )
                        if (section.title == "界面设计") {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .stringersTactilePress(enabled = enabled, onClick = onOpenVisualDesign),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(32.dp)
                                        .clip(CircleShape)
                                        .background(LingGouColors.AlmondTile)
                                        .border(1.dp, LingGouColors.HairlineInk, CircleShape)
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "调整",
                                        color = LingGouColors.EspressoInk,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = section.body.ifBlank { "暂无内容，可点击右上角编辑补充。" },
                        color = if (section.body.isBlank()) LingGouColors.WarmTaupe else LingGouColors.EspressoInk,
                        fontSize = 14.sp,
                        lineHeight = 22.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanEditorList(
    notes: PlanNotes,
    enabled: Boolean,
    platform: String,
    onChange: (PlanNotes) -> Unit,
    onAssist: (NoteFieldSpec) -> Unit,
    onLimitExceeded: (String) -> Unit
) {
    val isDesktopProject = platform.trim().equals("DESKTOP", ignoreCase = true)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = LingGouColors.EspressoInk,
        unfocusedTextColor = LingGouColors.EspressoInk,
        disabledTextColor = LingGouColors.WarmTaupe,
        focusedContainerColor = LingGouColors.AlmondTile,
        unfocusedContainerColor = LingGouColors.AlmondTile,
        disabledContainerColor = LingGouColors.PorcelainBase,
        cursorColor = LingGouColors.EspressoInk,
        focusedBorderColor = LingGouColors.EspressoInk.copy(alpha = 0.5f),
        unfocusedBorderColor = LingGouColors.HairlineInk,
        disabledBorderColor = LingGouColors.HairlineInk,
        focusedPlaceholderColor = LingGouColors.WarmTaupe,
        unfocusedPlaceholderColor = LingGouColors.WarmTaupe
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        itemsIndexed(PlanNoteFields, key = { _, field -> field.key }) { index, field ->
            val value = field.read(notes)
            var desktopSelectorOpen by remember(field.key, platform) { mutableStateOf(false) }
            PorcelainCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${index + 1}. ${field.label}",
                            color = LingGouColors.EspressoInk,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            text = "${value.length}/$MAX_NOTE_CHARS",
                            color = when {
                                value.length > MAX_NOTE_CHARS -> LingGouColors.DangerSignal
                                value.length == MAX_NOTE_CHARS -> LingGouColors.JadeSignal
                                else -> LingGouColors.WarmTaupe
                            },
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.width(8.dp))
                        AssistFieldButton(
                            enabled = enabled,
                            onClick = { onAssist(field) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = value,
                        onValueChange = { incoming ->
                            if (field.key == "tech" && incoming.length > MAX_NOTE_CHARS) {
                                onLimitExceeded("技术要求最多 $MAX_NOTE_CHARS 字，请精简后再输入，系统不会自动截断老师要求。")
                            } else {
                                onChange(field.write(notes, incoming.take(MAX_NOTE_CHARS)))
                            }
                        },
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(field.placeholder, fontSize = 13.sp, lineHeight = 19.sp) },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors
                    )
                    if (isDesktopProject && field.key == "tech") {
                        Spacer(Modifier.height(10.dp))
                        DesktopSelectorRow(
                            tech = value,
                            enabled = enabled,
                            onClick = { desktopSelectorOpen = true }
                        )
                        if (desktopSelectorOpen) {
                            DesktopSelectorSheet(
                                initialTech = value,
                                maxChars = MAX_NOTE_CHARS,
                                onDismiss = { desktopSelectorOpen = false },
                                onConfirm = { nextTech ->
                                    desktopSelectorOpen = false
                                    onChange(field.write(notes, nextTech))
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistFieldButton(
    enabled: Boolean,
    onClick: () -> Unit
) {
    val textColor = if (enabled) LingGouColors.EspressoInk else LingGouColors.WarmTaupe
    val iconColor = if (enabled) LingGouColors.JadeSignal else LingGouColors.WarmTaupe
    Row(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(CircleShape)
            .background(LingGouColors.AlmondTile)
            .border(1.dp, LingGouColors.HairlineInk, CircleShape)
            .stringersTactilePress(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "帮我写",
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

private fun buildPlanAssistContext(
    scopeToken: String,
    field: NoteFieldSpec,
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    draftNotes: PlanNotes,
    isAiConfigured: Boolean
): PlanAssistContext {
    val projectSummary = project.description
        .lineSequence()
        .map { it.trim() }
        .firstOrNull { it.isNotEmpty() }
        .orEmpty()
    val summary = if (field.key == "background") {
        projectSummary
    } else {
        projectSummary.ifEmpty { draftNotes.background.trim() }
    }
    val features = extractAssistFeatures(draftNotes, project, origin)
    val alternatives = origin?.proposals
        ?.mapIndexedNotNull { index, proposal ->
            if (index == origin.selected) null else proposal.title.trim().takeIf { it.isNotEmpty() }
        }
        .orEmpty()

    return PlanAssistContext(
        scopeToken = scopeToken,
        fieldKey = field.key,
        fieldLabel = field.label,
        projectName = project.name.trim(),
        summary = summary,
        platform = project.platform,
        durationTag = project.durationTag,
        features = features,
        alternatives = alternatives,
        currentText = field.read(draftNotes),
        isAiConfigured = isAiConfigured,
        maxChars = MAX_NOTE_CHARS
    )
}

private fun extractAssistFeatures(
    draftNotes: PlanNotes,
    project: ProjectDetailDto,
    origin: PlanOrigin?
): List<String> {
    val fromDraft = draftNotes.features
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toList()
    if (fromDraft.isNotEmpty()) return fromDraft

    val descLine = project.description
        .lineSequence()
        .map { it.trim() }
        .firstOrNull { it.startsWith("首版功能　") }
    if (descLine != null) {
        val fromDesc = descLine
            .removePrefix("首版功能　")
            .split('、')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (fromDesc.isNotEmpty()) return fromDesc
    }

    return origin?.proposals
        ?.getOrNull(origin.selected)
        ?.highlights
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        .orEmpty()
}

@Composable
private fun PlanBottomBar(
    editing: Boolean,
    busy: Boolean,
    hasUnsaved: Boolean,
    onExportPdf: () -> Unit,
    onExportMd: () -> Unit,
    onCancelEdit: () -> Unit,
    onSaveDraft: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(LingGouColors.PorcelainBase)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (editing) {
            OutlinedButton(
                onClick = onCancelEdit,
                enabled = !busy,
                shape = CircleShape,
                border = BorderStroke(1.dp, LingGouColors.HairlineInk),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = LingGouColors.AlmondTile,
                    contentColor = LingGouColors.EspressoInk,
                    disabledContainerColor = LingGouColors.AlmondTile,
                    disabledContentColor = LingGouColors.WarmTaupe
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier.weight(1f).height(52.dp)
            ) {
                Text(
                    text = if (hasUnsaved) "放弃修改" else "返回预览",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onSaveDraft,
                enabled = !busy,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LingGouColors.PrimaryApricot,
                    contentColor = LingGouColors.OnPrimaryInk,
                    disabledContainerColor = LingGouColors.AlmondTile,
                    disabledContentColor = LingGouColors.WarmTaupe
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier.weight(1f).height(52.dp)
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = LingGouColors.WarmTaupe,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "保存草稿",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Button(
                onClick = onExportPdf,
                enabled = !busy,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LingGouColors.PrimaryApricot,
                    contentColor = LingGouColors.OnPrimaryInk,
                    disabledContainerColor = LingGouColors.AlmondTile,
                    disabledContentColor = LingGouColors.WarmTaupe
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.weight(1f).height(52.dp)
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = LingGouColors.WarmTaupe,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "保存 PDF",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onExportMd,
                enabled = !busy,
                shape = CircleShape,
                border = BorderStroke(1.dp, LingGouColors.HairlineInk),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = LingGouColors.AlmondTile,
                    contentColor = LingGouColors.EspressoInk,
                    disabledContainerColor = LingGouColors.AlmondTile,
                    disabledContentColor = LingGouColors.WarmTaupe
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.weight(1f).height(52.dp)
            ) {
                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "保存 Markdown",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun buildExportName(projectName: String, ext: String): String {
    val clean = projectName.trim().replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").trim('_')
    val base = if (clean.isEmpty()) "灵构项目" else clean.take(40)
    return "${base}_规划书.$ext"
}
