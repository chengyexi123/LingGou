package com.linggou.app.feature.project

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.StringersMotion
import com.linggou.app.core.designsystem.rememberReducedMotion
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.ProjectDetailDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun CreationProgressCard(
    project: ProjectDetailDto,
    notes: PlanNotes?,
    origin: PlanOrigin?,
    loading: Boolean,
    loadError: String?,
    onRetryLoad: () -> Unit,
    onEditFeatures: () -> Unit,
    onOpenPlanBook: () -> Unit,
    onOpenVisualDesign: () -> Unit,
    onOpenDesignSkill: () -> Unit,
    onOpenGallery: () -> Unit,
    onFillGaps: () -> Unit,
    onExportAgentPack: () -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    var expanded by rememberSaveable(project.id) { mutableStateOf(true) }
    var showReviewDetails by rememberSaveable(project.id) { mutableStateOf(false) }

    val progress = remember(project, origin, notes) {
        notes?.let { buildCreationProgress(project, origin, it) }
    }

    val cardModifier = if (reducedMotion) {
        Modifier.fillMaxWidth()
    } else {
        Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = StringersMotion.ContentSizeSpring)
    }

    PorcelainCard(cornerRadius = 24.dp, modifier = cardModifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "继续创作",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = LingGouColors.EspressoInk,
                        )
                        Text(
                            text = progress?.projectName ?: project.name.ifBlank { "未命名作品" },
                            fontSize = 13.sp,
                            color = LingGouColors.WarmTaupe,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    Text(
                        text = when {
                            loading && progress == null -> "正在读取规划草稿..."
                            loadError != null -> "规划草稿读取失败"
                            progress != null -> progress.statusSummary
                            else -> "准备规划数据"
                        },
                        fontSize = 12.sp,
                        color = if (progress != null && progress.gaps.isEmpty()) {
                            LingGouColors.JadeSignal
                        } else {
                            LingGouColors.WarmTaupe
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "收起创作进度" else "展开创作进度",
                        tint = LingGouColors.WarmTaupe,
                    )
                }
            }

            if (loadError != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = loadError,
                        fontSize = 12.sp,
                        color = LingGouColors.DangerSignal,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onRetryLoad,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("重试读取", color = LingGouColors.EspressoInk, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else if (progress != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "下一步",
                            fontSize = 11.sp,
                            color = LingGouColors.MutedTaupe,
                        )
                        Text(
                            text = progress.nextStepTitle,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LingGouColors.EspressoInk,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .stringersTactilePress(onClick = {
                                when (progress.nextAction) {
                                    CreationNextAction.EDIT_FEATURES -> onEditFeatures()
                                    CreationNextAction.FILL_GAPS -> onFillGaps()
                                    CreationNextAction.OPEN_VISUAL_DESIGN -> onOpenVisualDesign()
                                    CreationNextAction.EXPORT_AGENT_PACK -> onExportAgentPack()
                                }
                            })
                            .clip(CircleShape)
                            .background(LingGouColors.PrimaryApricot)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = progress.nextStepActionLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LingGouColors.OnPrimaryInk,
                            maxLines = 1,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = expanded,
                    enter = if (reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                    exit = if (reducedMotion) fadeOut() else shrinkVertically() + fadeOut(),
                ) {
                    val safeNotes = notes ?: PlanNotes()
                    val selectedStyleName = findVisualStyle(safeNotes.visualStyleId)?.name
                    val detailFilledCount = listOf(safeNotes.flow, safeNotes.tech, safeNotes.acceptance)
                        .count { it.isNotBlank() }

                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        HorizontalDivider(thickness = 0.8.dp, color = LingGouColors.HairlineInk)

                        CreationActionRow(
                            title = "功能结构",
                            detail = if (progress.features.isEmpty()) {
                                "尚未拆解首版功能"
                            } else {
                                val preview = progress.features.take(2).joinToString(" · ")
                                if (progress.features.size > 2) "$preview 等 ${progress.features.size} 项" else preview
                            },
                            actionLabel = "编辑",
                            onClick = onEditFeatures,
                        )
                        HorizontalDivider(thickness = 0.8.dp, color = LingGouColors.HairlineInk)

                        CreationActionRow(
                            title = "流程与技术方案",
                            detail = if (detailFilledCount == 0) {
                                "在规划书中完善流程、技术与验收"
                            } else {
                                "已填写流程/技术/验收中的 $detailFilledCount/3 项"
                            },
                            actionLabel = "规划书",
                            onClick = onOpenPlanBook,
                        )
                        HorizontalDivider(thickness = 0.8.dp, color = LingGouColors.HairlineInk)

                        CreationActionRow(
                            title = "界面设计",
                            detail = selectedStyleName ?: "未选择预设",
                            detailColor = if (selectedStyleName != null) {
                                LingGouColors.EspressoInk
                            } else {
                                LingGouColors.WarmTaupe
                            },
                            actionLabel = if (selectedStyleName != null) "更改" else "预览",
                            onClick = onOpenVisualDesign,
                        )
                        HorizontalDivider(thickness = 0.8.dp, color = LingGouColors.HairlineInk)

                        CreationActionRow(
                            title = "设计 Skill",
                            detail = designSkillRowDisplayName(project.pageSkill),
                            detailColor = LingGouColors.EspressoInk,
                            actionLabel = "切换",
                            onClick = onOpenDesignSkill,
                        )
                        HorizontalDivider(thickness = 0.8.dp, color = LingGouColors.HairlineInk)

                        CreationActionRow(
                            title = "设计参考",
                            detail = buildString {
                                append(if (progress.moodboardCount == 0) "未添加界面参考" else "${progress.moodboardCount} 张界面参考")
                                project.paletteName?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                            },
                            actionLabel = "灵感库",
                            onClick = onOpenGallery,
                        )
                        HorizontalDivider(thickness = 0.8.dp, color = LingGouColors.HairlineInk)

                        CreationActionRow(
                            title = "需求检查",
                            detail = if (progress.gaps.isEmpty()) {
                                "必备项已齐，可导出开发包"
                            } else {
                                "待补充：${progress.gaps.joinToString("、") { gapFieldDisplayName(it.field) }}"
                            },
                            detailColor = if (progress.gaps.isEmpty()) LingGouColors.JadeSignal else LingGouColors.WarmTaupe,
                            actionLabel = if (showReviewDetails) "收起" else "查看",
                            onClick = { showReviewDetails = !showReviewDetails },
                        )

                        AnimatedVisibility(
                            visible = showReviewDetails,
                            enter = if (reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                            exit = if (reducedMotion) fadeOut() else shrinkVertically() + fadeOut(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (progress.gaps.isEmpty()) {
                                    Text(
                                        text = "当前功能与边界项已明确，可直接导出开发包。",
                                        fontSize = 13.sp,
                                        lineHeight = 20.sp,
                                        color = LingGouColors.JadeSignal,
                                    )
                                } else {
                                    progress.gaps.forEach { gap ->
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = gapFieldDisplayName(gap.field),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LingGouColors.EspressoInk,
                                            )
                                            Text(
                                                text = gap.question,
                                                fontSize = 12.sp,
                                                lineHeight = 18.sp,
                                                color = LingGouColors.WarmTaupe,
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (progress.gaps.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .stringersTactilePress(onClick = onFillGaps)
                                                .clip(CircleShape)
                                                .background(LingGouColors.ActivePillFill)
                                                .border(0.8.dp, LingGouColors.HairlineInk, CircleShape)
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "逐项补充",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LingGouColors.EspressoInk,
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .stringersTactilePress(onClick = onExportAgentPack)
                                            .clip(CircleShape)
                                            .background(LingGouColors.AlmondTile)
                                            .border(0.8.dp, LingGouColors.HairlineInk, CircleShape)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "导出开发包",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LingGouColors.EspressoInk,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreationActionRow(
    title: String,
    detail: String,
    actionLabel: String,
    onClick: () -> Unit,
    detailColor: Color = LingGouColors.WarmTaupe,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = LingGouColors.EspressoInk,
            )
            Text(
                text = detail,
                fontSize = 12.sp,
                color = detailColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = actionLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = LingGouColors.WarmTaupe,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = LingGouColors.MutedTaupe,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun FeatureStructureDialog(
    project: ProjectDetailDto,
    session: SessionState,
    initialNotes: PlanNotes,
    origin: PlanOrigin?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scopeToken = remember(project.id, session.offlineMode, session.baseUrl, session.userId) {
        "${session.offlineMode}|${session.baseUrl}|${session.userId}|${project.id}"
    }
    val initialItems = remember(scopeToken, initialNotes.features, project.description, origin) {
        resolveAgentPackPlanContext(project, origin, initialNotes).features
    }

    var items by remember(scopeToken, initialItems) { mutableStateOf(initialItems) }
    var newFeatureText by remember(scopeToken) { mutableStateOf("") }
    var editingIndex by remember(scopeToken) { mutableStateOf<Int?>(null) }
    var editingText by remember(scopeToken) { mutableStateOf("") }
    var validationError by remember(scopeToken) { mutableStateOf<String?>(null) }
    var saving by remember(scopeToken) { mutableStateOf(false) }
    var showDiscardConfirm by remember(scopeToken) { mutableStateOf(false) }

    val hasUnsaved = hasFeatureChanges(initialItems, items) ||
        newFeatureText.isNotBlank() ||
        (editingIndex?.let { idx -> idx in items.indices && cleanFeatureCandidate(editingText) != items[idx] } == true)

    val totalChars = serializeFeatures(items).length

    fun requestClose() {
        if (saving) return
        if (hasUnsaved) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    fun tryCommitInlineRename(): Boolean {
        val idx = editingIndex ?: return true
        return when (val result = renameFeatureItem(items, idx, editingText)) {
            is FeatureEditResult.Success -> {
                items = result.items
                editingIndex = null
                editingText = ""
                validationError = null
                true
            }

            is FeatureEditResult.Invalid -> {
                validationError = result.message
                false
            }
        }
    }

    fun tryAddNew() {
        if (editingIndex != null && !tryCommitInlineRename()) return
        when (val result = addFeatureItem(items, newFeatureText)) {
            is FeatureEditResult.Success -> {
                items = result.items
                newFeatureText = ""
                validationError = null
            }

            is FeatureEditResult.Invalid -> {
                validationError = result.message
            }
        }
    }

    fun saveAll() {
        if (saving) return
        if (editingIndex != null && !tryCommitInlineRename()) return
        if (newFeatureText.isNotBlank()) {
            when (val added = addFeatureItem(items, newFeatureText)) {
                is FeatureEditResult.Success -> {
                    items = added.items
                    newFeatureText = ""
                    validationError = null
                }

                is FeatureEditResult.Invalid -> {
                    validationError = added.message
                    return
                }
            }
        }
        val snapshotItems = items.toList()
        val finalSerialized = serializeFeatures(snapshotItems)
        if (finalSerialized.length > MAX_PLAN_NOTE_CHARS) {
            validationError = "功能列表总字数不能超过 $MAX_PLAN_NOTE_CHARS 字"
            return
        }
        saving = true
        validationError = null
        scope.launch {
            val resultError = try {
                withContext(Dispatchers.IO) {
                    val latestRes = PlanStore.loadNotes(context, session, project.id)
                    val latestNotes = latestRes.getOrNull()
                        ?: return@withContext "读取原草稿失败，未覆盖保存，请重试"
                    val updated = applyUpdatedFeaturesToNotes(latestNotes, snapshotItems)
                    if (PlanStore.saveNotes(context, session, project.id, updated)) {
                        null
                    } else {
                        "保存功能结构失败，请重试"
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                "保存功能结构失败，请重试"
            }
            saving = false
            if (resultError == null) {
                onSaved()
            } else {
                validationError = resultError
            }
        }
    }

    Dialog(
        onDismissRequest = ::requestClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 520.dp)
                .imePadding(),
            shape = RoundedCornerShape(24.dp),
            color = LingGouColors.PorcelainBase,
            border = BorderStroke(1.dp, LingGouColors.WarmTaupe.copy(alpha = 0.22f)),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "编辑功能结构",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LingGouColors.EspressoInk,
                        )
                        Text(
                            text = "${project.name.ifBlank { "未命名作品" }} · $totalChars/$MAX_PLAN_NOTE_CHARS 字",
                            fontSize = 12.sp,
                            color = LingGouColors.WarmTaupe,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(
                        onClick = ::requestClose,
                        enabled = !saving,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("取消", color = LingGouColors.WarmTaupe)
                    }
                }

                if (items.isEmpty()) {
                    Text(
                        text = "当前暂无首版功能。请在下方逐条添加具体操作与结果，例如：扫码录入课程笔记。",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = LingGouColors.WarmTaupe,
                    )
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        items.forEachIndexed { index, item ->
                            val isEditingRow = editingIndex == index
                            if (index > 0) {
                                HorizontalDivider(thickness = 0.8.dp, color = LingGouColors.HairlineInk)
                            }
                            if (isEditingRow) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedTextField(
                                        value = editingText,
                                        onValueChange = {
                                            editingText = it
                                            validationError = null
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        label = { Text("修改第 ${index + 1} 项功能") },
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { tryCommitInlineRename() }),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = featureFieldColors(),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        TextButton(
                                            onClick = {
                                                editingIndex = null
                                                editingText = ""
                                                validationError = null
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text("取消", color = LingGouColors.WarmTaupe)
                                        }
                                        TextButton(
                                            onClick = { tryCommitInlineRename() },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text("确定", color = LingGouColors.EspressoInk, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "${index + 1}.",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LingGouColors.WarmTaupe,
                                        )
                                        Text(
                                            text = item,
                                            fontSize = 14.sp,
                                            lineHeight = 20.sp,
                                            color = LingGouColors.EspressoInk,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        FeatureRowIconButton(
                                            icon = Icons.Rounded.ArrowUpward,
                                            contentDescription = "上移",
                                            enabled = !saving && index > 0,
                                            onClick = {
                                                if (editingIndex != null && !tryCommitInlineRename()) return@FeatureRowIconButton
                                                items = moveFeatureItem(items, index, index - 1)
                                                validationError = null
                                            },
                                        )
                                        FeatureRowIconButton(
                                            icon = Icons.Rounded.ArrowDownward,
                                            contentDescription = "下移",
                                            enabled = !saving && index < items.lastIndex,
                                            onClick = {
                                                if (editingIndex != null && !tryCommitInlineRename()) return@FeatureRowIconButton
                                                items = moveFeatureItem(items, index, index + 1)
                                                validationError = null
                                            },
                                        )
                                        FeatureRowIconButton(
                                            icon = Icons.Rounded.Edit,
                                            contentDescription = "改名",
                                            enabled = !saving,
                                            onClick = {
                                                if (editingIndex != null && !tryCommitInlineRename()) return@FeatureRowIconButton
                                                editingIndex = index
                                                editingText = item
                                                validationError = null
                                            },
                                        )
                                        FeatureRowIconButton(
                                            icon = Icons.Rounded.DeleteOutline,
                                            contentDescription = "删除",
                                            enabled = !saving,
                                            tint = LingGouColors.WarmTaupe,
                                            onClick = {
                                                if (editingIndex != null && !tryCommitInlineRename()) return@FeatureRowIconButton
                                                items = removeFeatureItem(items, index)
                                                validationError = null
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = LingGouColors.HairlineInk)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newFeatureText,
                        onValueChange = {
                            newFeatureText = it
                            validationError = null
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = {
                            Text("新增一条具体功能，2–50 字", color = LingGouColors.WarmTaupe, fontSize = 13.sp)
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { tryAddNew() }),
                        shape = RoundedCornerShape(14.dp),
                        colors = featureFieldColors(),
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .stringersTactilePress(enabled = !saving && newFeatureText.isNotBlank(), onClick = ::tryAddNew)
                            .clip(CircleShape)
                            .background(
                                if (newFeatureText.isNotBlank()) LingGouColors.ActivePillFill else LingGouColors.AlmondTile,
                            )
                            .border(0.8.dp, LingGouColors.HairlineInk, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "添加功能",
                            tint = if (newFeatureText.isNotBlank()) LingGouColors.EspressoInk else LingGouColors.MutedTaupe,
                        )
                    }
                }

                validationError?.let { err ->
                    Text(
                        text = err,
                        fontSize = 12.sp,
                        color = LingGouColors.DangerSignal,
                    )
                }

                val canSave = !saving && hasUnsaved
                ApricotPrimaryButton(
                    text = if (saving) "正在保存..." else "保存功能结构",
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = ::saveAll,
                )
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            containerColor = LingGouColors.AlmondTile,
            title = { Text("放弃未保存修改？", color = LingGouColors.EspressoInk) },
            text = { Text("已调整的功能结构尚未保存，关闭后不会写入规划草稿。", color = LingGouColors.WarmTaupe) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDismiss()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("放弃并关闭", color = LingGouColors.EspressoInk, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("继续编辑", color = LingGouColors.WarmTaupe)
                }
            },
        )
    }
}

@Composable
private fun FeatureRowIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tint: Color = LingGouColors.EspressoInk,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else LingGouColors.MutedTaupe.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun featureFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = LingGouColors.EspressoInk,
    unfocusedTextColor = LingGouColors.EspressoInk,
    focusedContainerColor = LingGouColors.AlmondTile,
    unfocusedContainerColor = LingGouColors.AlmondTile,
    focusedBorderColor = LingGouColors.EspressoInk,
    unfocusedBorderColor = LingGouColors.WarmTaupe.copy(alpha = 0.35f),
    cursorColor = LingGouColors.EspressoInk,
)
