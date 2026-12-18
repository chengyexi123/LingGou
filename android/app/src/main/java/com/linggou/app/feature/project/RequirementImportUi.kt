package com.linggou.app.feature.project

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linggou.app.core.designsystem.LingGouColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val OPEN_MIME_TYPES = arrayOf(
    "application/pdf",
    "text/plain",
    "text/markdown",
    "text/x-markdown",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/octet-stream",
)

private data class NoteSlot(
    val key: String,
    val label: String,
    val read: (PlanNotes) -> String,
    val write: (PlanNotes, String) -> PlanNotes,
)

private val NOTE_SLOTS = listOf(
    NoteSlot("background", "背景", { it.background }, { n, v -> n.copy(background = v) }),
    NoteSlot("audience", "受众", { it.audience }, { n, v -> n.copy(audience = v) }),
    NoteSlot("flow", "流程", { it.flow }, { n, v -> n.copy(flow = v) }),
    NoteSlot("acceptance", "验收", { it.acceptance }, { n, v -> n.copy(acceptance = v) }),
    NoteSlot("tech", "技术", { it.tech }, { n, v -> n.copy(tech = v) }),
    NoteSlot("schedule", "排期", { it.schedule }, { n, v -> n.copy(schedule = v) }),
    NoteSlot("risk", "风险", { it.risk }, { n, v -> n.copy(risk = v) }),
)

@Composable
internal fun RequirementImportAction(
    draft: IdeaDraft,
    enabled: Boolean,
    onApply: (IdeaDraft) -> Unit,
    onMessage: (String) -> Unit,
    onBusyChange: (Boolean) -> Unit,
) {
    val appContext = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val latestDraft by rememberUpdatedState(draft)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnApply by rememberUpdatedState(onApply)
    val latestOnMessage by rememberUpdatedState(onMessage)
    val latestOnBusyChange by rememberUpdatedState(onBusyChange)
    var busy by remember { mutableStateOf(false) }
    var pickerOpen by remember { mutableStateOf(false) }
    var pickedDraft by remember { mutableStateOf<IdeaDraft?>(null) }
    var pending by remember { mutableStateOf<PendingRequirementMerge?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            if (busy || pickerOpen) {
                busy = false
                pickerOpen = false
                pickedDraft = null
                latestOnBusyChange(false)
            }
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pickerOpen = false
        val base = pickedDraft
        pickedDraft = null
        if (uri == null || base == null) return@rememberLauncherForActivityResult
        if (busy || pending != null || !latestEnabled) return@rememberLauncherForActivityResult
        if (latestDraft != base) return@rememberLauncherForActivityResult
        busy = true
        latestOnBusyChange(true)
        scope.launch {
            try {
                val document = withContext(Dispatchers.IO) { readRequirementDocument(appContext, uri) }
                if (!latestEnabled || latestDraft != base) return@launch
                val merge = withContext(Dispatchers.Default) { mergeRequirementDocument(base, document) }
                if (!latestEnabled || latestDraft != base) return@launch
                if (merge.draft == base) {
                    val hints = merge.notices
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                    latestOnMessage(hints.joinToString("；").ifEmpty { "没有可填入的新内容" })
                } else {
                    pending = PendingRequirementMerge(base, merge)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                if (latestDraft == base) {
                    latestOnMessage(e.message?.takeIf { it.isNotBlank() } ?: "读取失败，请重试")
                }
            } catch (e: Exception) {
                if (latestDraft == base) latestOnMessage("读取失败，请重试")
            } finally {
                busy = false
                latestOnBusyChange(false)
            }
        }
    }

    TextButton(
        onClick = {
            if (busy || pickerOpen || pending != null || !latestEnabled) return@TextButton
            pickedDraft = latestDraft
            pickerOpen = true
            try {
                launcher.launch(OPEN_MIME_TYPES)
            } catch (_: ActivityNotFoundException) {
                pickerOpen = false
                pickedDraft = null
                latestOnMessage("当前设备没有可用的文件选择器，请直接粘贴内容")
            } catch (_: Exception) {
                pickerOpen = false
                pickedDraft = null
                latestOnMessage("无法打开文件选择器，请直接粘贴内容")
            }
        },
        enabled = enabled && !busy && !pickerOpen,
        modifier = Modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        colors = ButtonDefaults.textButtonColors(
            contentColor = LingGouColors.WarmTaupe,
            disabledContentColor = LingGouColors.WarmTaupe.copy(alpha = 0.38f),
        ),
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = LingGouColors.WarmTaupe,
            )
        } else {
            Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("导入", style = MaterialTheme.typography.labelLarge)
        }
    }

    pending?.let { pendingMerge ->
        val merge = pendingMerge.merge
        RequirementReviewSheet(
            mergedDraft = merge.draft,
            initialNotes = merge.draft.imported,
            notices = merge.notices,
            confirmLabel = "填入草稿",
            onDismiss = { pending = null },
            onConfirm = { edited ->
                val stillCurrent = latestEnabled && latestDraft == pendingMerge.base
                pending = null
                if (stillCurrent) {
                    latestOnApply(merge.draft.copy(imported = edited))
                }
            },
        )
    }
}

@Composable
internal fun ImportedRequirementSummary(
    notes: PlanNotes,
    enabled: Boolean,
    onUpdate: (PlanNotes) -> Unit,
) {
    if (!notes.hasImportedText()) return
    var open by remember { mutableStateOf(false) }
    val labels = NOTE_SLOTS.filter { it.read(notes).isNotBlank() }.map { it.label }
    val summary = buildString {
        append(labels.take(2).joinToString("、"))
        if (labels.size > 2) append("等")
        append(" ${labels.size} 项")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled) { if (!open) open = true }
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$summary ›",
            color = LingGouColors.WarmTaupe.copy(alpha = 0.78f),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
    if (open) {
        RequirementReviewSheet(
            mergedDraft = null,
            initialNotes = notes,
            notices = emptyList(),
            confirmLabel = "保存",
            onDismiss = { open = false },
            onConfirm = { edited ->
                open = false
                onUpdate(edited)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RequirementReviewSheet(
    mergedDraft: IdeaDraft?,
    initialNotes: PlanNotes,
    notices: List<String>,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (PlanNotes) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var edited by remember(initialNotes) { mutableStateOf(initialNotes) }
    var removedStack by remember(initialNotes) { mutableStateOf(emptyList<RemovedNote>()) }
    val initialSlotKeys = remember(initialNotes) {
        NOTE_SLOTS.filter { it.read(initialNotes).isNotBlank() }.map { it.key }
    }
    val preview = remember(mergedDraft) {
        mergedDraft?.let { d ->
            MergedPreview(
                idea = d.idea.trim(),
                name = d.customName.trim(),
                platform = platformDisplayName(d.platform),
            )
        }
    }
    val secondary = LingGouColors.WarmTaupe
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = LingGouColors.EspressoInk,
        unfocusedTextColor = LingGouColors.EspressoInk,
        cursorColor = LingGouColors.EspressoInk,
        focusedBorderColor = LingGouColors.EspressoInk,
        unfocusedBorderColor = secondary.copy(alpha = 0.35f),
        focusedContainerColor = LingGouColors.AlmondTile,
        unfocusedContainerColor = LingGouColors.AlmondTile,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LingGouColors.PorcelainBase,
        contentColor = LingGouColors.EspressoInk,
        dragHandle = { BottomSheetDefaults.DragHandle(color = secondary.copy(alpha = 0.4f)) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = "核对需求",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = LingGouColors.EspressoInk,
            )
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (preview != null) {
                    if (preview.idea.isNotBlank()) PreviewSection("需求", preview.idea, secondary)
                    if (preview.name.isNotBlank()) PreviewSection("项目名", preview.name, secondary)
                    if (preview.platform.isNotBlank()) PreviewSection("平台", preview.platform, secondary)
                    if (notices.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                        ) {
                            notices.forEach { notice ->
                                Text(
                                    text = "· $notice",
                                    color = secondary,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
                val visibleSlots = NOTE_SLOTS.filter { slot ->
                    slot.key in initialSlotKeys && removedStack.none { it.slot.key == slot.key }
                }
                visibleSlots.forEach { slot ->
                    key(slot.key) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = slot.read(edited),
                                onValueChange = { next ->
                                    if (next.length <= MAX_PLAN_NOTE_CHARS) {
                                        edited = slot.write(edited, next)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                label = {
                                    Text(
                                        text = slot.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = secondary,
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                textStyle = MaterialTheme.typography.bodyMedium,
                                maxLines = 4,
                                colors = fieldColors,
                            )
                            TextButton(
                                onClick = {
                                    removedStack = removedStack + RemovedNote(slot, slot.read(edited))
                                    edited = slot.write(edited, "")
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Text("移除", color = secondary, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                removedStack.lastOrNull()?.let { removed ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "已移除「${removed.slot.label}」",
                            color = secondary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                edited = removed.slot.write(edited, removed.value)
                                removedStack = removedStack.dropLast(1)
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Text(
                                text = "撤销",
                                color = LingGouColors.EspressoInk,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                if (preview != null) {
                    Text(
                        text = "文件仅在本机解析，确认后保存草稿",
                        color = secondary.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, secondary.copy(alpha = 0.35f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = LingGouColors.AlmondTile,
                        contentColor = LingGouColors.EspressoInk,
                    ),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text("取消")
                }
                Button(
                    onClick = { onConfirm(edited) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, secondary.copy(alpha = 0.3f)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LingGouColors.PrimaryApricot,
                        contentColor = LingGouColors.OnPrimaryInk,
                    ),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text(confirmLabel)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

private data class PendingRequirementMerge(val base: IdeaDraft, val merge: RequirementMerge)

private data class RemovedNote(val slot: NoteSlot, val value: String)

private fun platformDisplayName(raw: String): String {
    val key = raw.trim()
    return when {
        key.equals("ANDROID", ignoreCase = true) -> "Android"
        key.equals("WEB", ignoreCase = true) -> "Web"
        key.equals("JAVA", ignoreCase = true) -> "Java"
        key.equals("DESKTOP", ignoreCase = true) -> "桌面端"
        else -> key
    }
}

private data class MergedPreview(val idea: String, val name: String, val platform: String)

@Composable
private fun PreviewSection(label: String, value: String, secondary: Color) {
    Column(modifier = Modifier.padding(bottom = 10.dp)) {
        Text(text = label, color = secondary, style = MaterialTheme.typography.labelSmall, fontSize = 11.sp)
        Spacer(Modifier.height(2.dp))
        Text(text = value, color = LingGouColors.EspressoInk, style = MaterialTheme.typography.bodyMedium)
    }
}
