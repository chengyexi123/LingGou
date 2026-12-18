package com.linggou.app.feature.project

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.ProjectDetailDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class InterviewGateMode {
    EXPORT,
    PLANNING,
}

private enum class GatePhase { Loading, Asking, Reviewing, PassThrough }

private data class GateStep(
    val gap: InterviewGap,
    val notesBefore: PlanNotes,
    val skippedBefore: Set<String>,
    val draftInput: String,
)

@Composable
internal fun InterviewGate(
    project: ProjectDetailDto,
    session: SessionState,
    repo: LingGouRepository,
    onDismiss: () -> Unit,
    mode: InterviewGateMode = InterviewGateMode.EXPORT,
    onComplete: (saved: Boolean) -> Unit = {},
    content: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isPlanning = mode == InterviewGateMode.PLANNING
    val gateKey = remember(project.id, session.offlineMode, session.baseUrl, session.userId, mode) {
        "${session.offlineMode}|${session.baseUrl}|${session.userId}|${project.id}|${mode.name}"
    }

    var phase by remember(gateKey) { mutableStateOf(GatePhase.Loading) }
    var initialNotes by remember(gateKey) { mutableStateOf(PlanNotes()) }
    var workingNotes by remember(gateKey) { mutableStateOf(PlanNotes()) }
    var origin by remember(gateKey) { mutableStateOf<PlanOrigin?>(null) }
    var skipped by remember(gateKey) { mutableStateOf<Set<String>>(emptySet()) }
    var history by remember(gateKey) { mutableStateOf<List<GateStep>>(emptyList()) }
    var currentGap by remember(gateKey) { mutableStateOf<InterviewGap?>(null) }
    var baselineInput by remember(gateKey) { mutableStateOf("") }
    var inputText by remember(gateKey) { mutableStateOf("") }

    var allowAi by remember(gateKey) { mutableStateOf(false) }
    var shownQuestion by remember(gateKey) { mutableStateOf("") }
    var isAiLive by remember(gateKey) { mutableStateOf(false) }
    var isRefining by remember(gateKey) { mutableStateOf(false) }

    var isSaving by remember(gateKey) { mutableStateOf(false) }
    var didSave by remember(gateKey) { mutableStateOf(false) }
    var saveError by remember(gateKey) { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember(gateKey) { mutableStateOf(false) }

    fun enterGap(gap: InterviewGap, notes: PlanNotes, planOrigin: PlanOrigin?, prefillOverride: String? = null) {
        val base = prefillAnswer(project, planOrigin, notes, gap.field)
        currentGap = gap
        baselineInput = base
        inputText = prefillOverride ?: base
        shownQuestion = gap.question
        isAiLive = false
        phase = GatePhase.Asking
    }

    fun advanceOrFinish(notes: PlanNotes, nextSkipped: Set<String>) {
        val next = nextInterviewGap(project, origin, notes, nextSkipped)
        if (next != null) {
            enterGap(next, notes, origin)
        } else {
            currentGap = null
            saveError = null
            phase = if (changedFields(initialNotes, notes).isNotEmpty()) GatePhase.Reviewing else GatePhase.PassThrough
        }
    }

    fun goBack() {
        val prev = history.lastOrNull() ?: return
        history = history.dropLast(1)
        workingNotes = prev.notesBefore
        skipped = prev.skippedBefore
        saveError = null
        enterGap(prev.gap, prev.notesBefore, origin, prefillOverride = prev.draftInput)
    }

    fun requestDismiss() {
        if (isSaving) return
        val dirty = workingNotes != initialNotes || (phase == GatePhase.Asking && inputText != baselineInput)
        if (dirty) showDiscardConfirm = true else onDismiss()
    }

    LaunchedEffect(gateKey) {
        val (notesRes, originRes) = withContext(Dispatchers.IO) {
            PlanStore.loadNotes(context, session, project.id) to PlanStore.loadOrigin(context, session, project.id)
        }
        val loaded = notesRes.getOrNull()
        if (loaded == null || originRes.isFailure) {
            phase = GatePhase.PassThrough
            return@LaunchedEffect
        }
        val loadedOrigin = originRes.getOrNull()
        initialNotes = loaded
        workingNotes = loaded
        origin = loadedOrigin
        val firstGap = nextInterviewGap(project, loadedOrigin, loaded, emptySet())
        if (firstGap == null) phase = GatePhase.PassThrough else enterGap(firstGap, loaded, loadedOrigin)
    }

    LaunchedEffect(gateKey, phase) {
        if (isPlanning && phase == GatePhase.PassThrough) {
            onComplete(didSave)
        }
    }

    val activeField = if (phase == GatePhase.Asking) currentGap?.field else null
    LaunchedEffect(activeField, allowAi) {
        val gap = currentGap ?: return@LaunchedEffect
        if (activeField == null) return@LaunchedEffect
        shownQuestion = gap.question
        isAiLive = false
        isRefining = false
        if (!allowAi || !session.isAiConfigured) return@LaunchedEffect
        isRefining = true
        try {
            val aiNotes = if (workingNotes.features.isBlank()) {
                workingNotes.copy(
                    features = resolveAgentPackPlanContext(project, origin, workingNotes).features.joinToString("\n"),
                )
            } else {
                workingNotes
            }
            val res = repo.assistPlan(buildInterviewRequest(project, aiNotes, activeField, true)).getOrNull()
            if (isActive && phase == GatePhase.Asking && currentGap?.field == activeField && allowAi) {
                val refined = res?.text?.trim().orEmpty()
                if (res?.live == true && refined.isNotEmpty()) {
                    shownQuestion = refined
                    isAiLive = true
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Keep local question on failure
        } finally {
            if (currentGap?.field == activeField) isRefining = false
        }
    }

    if (phase == GatePhase.PassThrough) {
        if (!isPlanning) {
            content()
        }
        return
    }
    if (phase == GatePhase.Loading) return

    Dialog(
        onDismissRequest = ::requestDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp).widthIn(max = 520.dp).imePadding(),
            shape = RoundedCornerShape(24.dp),
            color = LingGouColors.PorcelainBase,
            border = BorderStroke(1.dp, LingGouColors.WarmTaupe.copy(alpha = 0.22f)),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (phase == GatePhase.Asking) {
                            val prefix = if (isPlanning) "补充作品细节" else "开发前补充"
                            "$prefix · ${fieldLabel(activeField.orEmpty())}"
                        } else {
                            "确认补充内容"
                        },
                        color = LingGouColors.EspressoInk,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(onClick = ::requestDismiss, enabled = !isSaving, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("取消", color = LingGouColors.WarmTaupe)
                    }
                }

                val gap = currentGap
                if (phase == GatePhase.Asking && gap != null) {
                    if (session.isAiConfigured) {
                        Surface(shape = RoundedCornerShape(14.dp), color = LingGouColors.AlmondTile) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("允许联网优化问题", color = LingGouColors.EspressoInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Text("本次开启后将发送项目名、平台工期及访谈回答", color = LingGouColors.WarmTaupe, fontSize = 12.sp)
                                }
                                Switch(
                                    checked = allowAi,
                                    onCheckedChange = { allowAi = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = LingGouColors.PorcelainBase,
                                        checkedTrackColor = LingGouColors.EspressoInk,
                                        uncheckedThumbColor = LingGouColors.WarmTaupe,
                                        uncheckedTrackColor = LingGouColors.PorcelainBase,
                                        uncheckedBorderColor = LingGouColors.WarmTaupe.copy(alpha = 0.5f),
                                    ),
                                )
                            }
                        }
                    }

                    Surface(shape = RoundedCornerShape(16.dp), color = LingGouColors.AlmondTile) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (isAiLive) "AI" else "本地",
                                    color = if (isAiLive) LingGouColors.EspressoInk else LingGouColors.WarmTaupe,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                if (isRefining) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = LingGouColors.WarmTaupe)
                            }
                            Text(shownQuestion.ifBlank { gap.question }, color = LingGouColors.EspressoInk, fontSize = 15.sp, lineHeight = 22.sp)
                        }
                    }

                    val maxInputChars = 400
                    val isOverLimit = inputText.length > maxInputChars
                    val canSkip = inputText == baselineInput
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                        placeholder = {
                            Text(
                                text = if (gap.field == "features") "一行一个功能，写清操作和结果" else "填写关键说明，每条可换行",
                                color = LingGouColors.WarmTaupe,
                            )
                        },
                        isError = isOverLimit,
                        supportingText = {
                            Text(
                                text = if (isOverLimit) "超出${maxInputChars}字上限（${inputText.length}/$maxInputChars），请精简后再继续" else "${inputText.length}/$maxInputChars",
                                color = if (isOverLimit) LingGouColors.EspressoInk else LingGouColors.WarmTaupe,
                                fontSize = 12.sp,
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LingGouColors.EspressoInk,
                            unfocusedTextColor = LingGouColors.EspressoInk,
                            focusedContainerColor = LingGouColors.AlmondTile,
                            unfocusedContainerColor = LingGouColors.AlmondTile,
                            focusedBorderColor = LingGouColors.EspressoInk,
                            unfocusedBorderColor = LingGouColors.WarmTaupe.copy(alpha = 0.35f),
                            cursorColor = LingGouColors.EspressoInk,
                        ),
                    )

                    Button(
                        onClick = {
                            if (isOverLimit) return@Button
                            val updated = if (inputText != baselineInput && inputText.isNotBlank()) {
                                applyInterviewAnswer(workingNotes, gap.field, inputText)
                            } else {
                                workingNotes
                            }
                            val nextSkipped = skipped + gap.field
                            history = history + GateStep(gap, workingNotes, skipped, inputText)
                            workingNotes = updated
                            skipped = nextSkipped
                            advanceOrFinish(updated, nextSkipped)
                        },
                        enabled = !isOverLimit,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = LingGouColors.EspressoInk, contentColor = LingGouColors.PorcelainBase),
                    ) { Text("继续", fontWeight = FontWeight.SemiBold) }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (history.isNotEmpty()) {
                                TextButton(
                                    onClick = ::goBack,
                                    modifier = Modifier.height(48.dp),
                                ) { Text("上一步", color = LingGouColors.EspressoInk, maxLines = 1, softWrap = false) }
                            }
                            TextButton(
                                onClick = {
                                    if (!canSkip) return@TextButton
                                    val nextSkipped = skipped + gap.field
                                    history = history + GateStep(gap, workingNotes, skipped, inputText)
                                    skipped = nextSkipped
                                    advanceOrFinish(workingNotes, nextSkipped)
                                },
                                enabled = canSkip,
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text(
                                    "跳过",
                                    color = if (canSkip) LingGouColors.EspressoInk else LingGouColors.WarmTaupe.copy(alpha = 0.4f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                if (isOverLimit) return@TextButton
                                val updated = if (inputText != baselineInput && inputText.isNotBlank()) {
                                    applyInterviewAnswer(workingNotes, gap.field, inputText)
                                } else {
                                    workingNotes
                                }
                                history = history + GateStep(gap, workingNotes, skipped, inputText)
                                workingNotes = updated
                                currentGap = null
                                saveError = null
                                phase = if (changedFields(initialNotes, updated).isNotEmpty()) GatePhase.Reviewing else GatePhase.PassThrough
                            },
                            enabled = !isOverLimit,
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text(
                                if (isPlanning) "完成" else "直接导出",
                                color = if (isOverLimit) LingGouColors.WarmTaupe.copy(alpha = 0.4f) else LingGouColors.WarmTaupe,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                } else if (phase == GatePhase.Reviewing) {
                    val changes = changedFields(initialNotes, workingNotes)
                    Text(
                        text = if (isPlanning) "以下已补充项将写入作品规划草稿：" else "以下已补充项将写入项目草稿并继续导出：",
                        color = LingGouColors.WarmTaupe,
                        fontSize = 13.sp,
                    )
                    changes.forEach { (field, value) ->
                        Surface(shape = RoundedCornerShape(14.dp), color = LingGouColors.AlmondTile) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(fieldLabel(field), color = LingGouColors.WarmTaupe, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text(value.ifBlank { "（已清空）" }, color = LingGouColors.EspressoInk, fontSize = 14.sp, lineHeight = 20.sp)
                            }
                        }
                    }
                    saveError?.let { err ->
                        Text(err, color = LingGouColors.EspressoInk, fontSize = 13.sp)
                    }
                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            isSaving = true
                            saveError = null
                            scope.launch {
                                val ok = try {
                                    withContext(Dispatchers.IO) {
                                        PlanStore.saveNotes(context, session, project.id, workingNotes)
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Throwable) {
                                    false
                                }
                                isSaving = false
                                if (ok) {
                                    didSave = true
                                    phase = GatePhase.PassThrough
                                } else {
                                    saveError = "保存草稿失败，请重试"
                                }
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = LingGouColors.EspressoInk, contentColor = LingGouColors.PorcelainBase),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = LingGouColors.PorcelainBase)
                        } else {
                            val label = if (isPlanning) {
                                if (saveError == null) "保存并继续" else "重试保存并继续"
                            } else {
                                if (saveError == null) "保存并导出" else "重试保存并导出"
                            }
                            Text(label, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (history.isNotEmpty()) {
                        OutlinedButton(
                            onClick = ::goBack,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, LingGouColors.WarmTaupe.copy(alpha = 0.4f)),
                        ) { Text("返回修改", color = LingGouColors.EspressoInk) }
                    }
                }
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            containerColor = LingGouColors.AlmondTile,
            title = { Text("放弃未保存修改？", color = LingGouColors.EspressoInk) },
            text = { Text("已填写的访谈补充尚未保存，关闭后不会写入草稿。", color = LingGouColors.WarmTaupe) },
            confirmButton = {
                TextButton(onClick = { showDiscardConfirm = false; onDismiss() }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("放弃并关闭", color = LingGouColors.EspressoInk, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("继续编辑", color = LingGouColors.WarmTaupe)
                }
            },
        )
    }
}

private fun prefillAnswer(project: ProjectDetailDto, origin: PlanOrigin?, notes: PlanNotes, field: String): String {
    val current = interviewAnswer(notes, field)
    if (field == "features" && current.isBlank()) {
        val ctx = resolveAgentPackPlanContext(project, origin, notes)
        if (ctx.features.isNotEmpty()) return ctx.features.joinToString("\n")
    }
    return current
}

private fun changedFields(initial: PlanNotes, updated: PlanNotes): List<Pair<String, String>> =
    interviewFields.mapNotNull { field ->
        val next = interviewAnswer(updated, field)
        if (next != interviewAnswer(initial, field)) field to next else null
    }

private fun fieldLabel(field: String): String = when (field) {
    "audience" -> "目标用户"
    "features" -> "首版功能"
    "flow" -> "核心流程"
    "tech" -> "技术约束"
    "acceptance" -> "验收标准"
    else -> field
}
