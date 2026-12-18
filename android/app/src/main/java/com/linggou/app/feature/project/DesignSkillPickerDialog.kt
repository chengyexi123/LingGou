package com.linggou.app.feature.project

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.PatchProjectRequest
import com.linggou.app.core.network.ProjectDetailDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

private val SkillDialogBg = Color(0xFF15161A)
private val SkillCardBg = Color(0xFF1E2027)
private val SkillCardSelectedBg = Color(0xFF1A2823)
private val SkillDialogBorder = Color(0xFF2D303A)
private val SkillErrorBg = Color(0xFF341B1E)
private val SkillErrorBorder = Color(0xFF6B3238)
private val SkillErrorText = Color(0xFFFFB4AB)

internal fun buildDesignSkillPickerOptions(
    fetched: List<PageSkillDto>,
    current: PageSkillDto?,
): List<PageSkillDto> {
    val result = LinkedHashMap<Int, PageSkillDto>()
    val bySlug = fetched
        .filterNot { it.isCustom }
        .associateBy { it.slug.trim().lowercase() }

    bySlug[DesignSkillCatalog.MATERIAL_3_SLUG]?.let { result[it.id] = it }
    bySlug[DesignSkillCatalog.STRINGERS_IOS_SLUG]?.let { result[it.id] = it }

    if (current != null && current.id !in result) {
        val matched = fetched.firstOrNull { it.id == current.id } ?: current
        result[matched.id] = matched
    }

    fetched.filter { it.isCustom }.forEach { custom ->
        result.putIfAbsent(custom.id, custom)
    }

    return result.values.toList()
}

internal fun designSkillRowDisplayName(skill: PageSkillDto?): String {
    val raw = skill?.name?.trim().orEmpty()
    return raw.ifBlank { DesignSkillCatalog.materialDesign3Skill().name }
}

private sealed interface SkillLoadState {
    data object Loading : SkillLoadState
    data class Ready(val options: List<PageSkillDto>) : SkillLoadState
    data class Error(val message: String) : SkillLoadState
}

@Composable
internal fun DesignSkillPickerDialog(
    project: ProjectDetailDto,
    repo: LingGouRepository,
    onDismiss: () -> Unit,
    onSaved: (ProjectDetailDto) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val targetProjectId = project.id
    val latestProjectId by rememberUpdatedState(project.id)
    val latestOnSaved by rememberUpdatedState(onSaved)

    var reloadNonce by remember(targetProjectId) { mutableIntStateOf(0) }
    var loadState by remember(targetProjectId) { mutableStateOf<SkillLoadState>(SkillLoadState.Loading) }
    var selectedSkillId by remember(targetProjectId, project.pageSkill?.id) {
        mutableStateOf(project.pageSkill?.id)
    }
    var saving by remember(targetProjectId) { mutableStateOf(false) }
    var saveError by remember(targetProjectId) { mutableStateOf<String?>(null) }

    LaunchedEffect(targetProjectId, reloadNonce) {
        loadState = SkillLoadState.Loading
        saveError = null
        val res = repo.fetchSkills(platform = null, query = null)
        ensureActive()
        if (latestProjectId != targetProjectId) return@LaunchedEffect
        res.onSuccess { fetched ->
            val options = buildDesignSkillPickerOptions(fetched, project.pageSkill)
            if (options.isEmpty()) {
                loadState = SkillLoadState.Error("未读取到可用设计 Skill，请重试")
            } else {
                loadState = SkillLoadState.Ready(options)
                val currentId = selectedSkillId
                if (currentId == null || options.none { it.id == currentId }) {
                    selectedSkillId = options.first().id
                }
            }
        }.onFailure { err ->
            loadState = SkillLoadState.Error(err.message?.takeIf { it.isNotBlank() } ?: "加载设计 Skill 失败，请重试")
        }
    }

    fun applySelection(chosen: PageSkillDto) {
        if (saving) return
        if (latestProjectId != targetProjectId) return
        saving = true
        saveError = null
        scope.launch {
            try {
                val result = repo.patchProject(
                    id = targetProjectId,
                    req = PatchProjectRequest(pageSkillId = chosen.id),
                )
                ensureActive()
                if (latestProjectId != targetProjectId) return@launch
                result.onSuccess { updated ->
                    saving = false
                    latestOnSaved(updated)
                }.onFailure { err ->
                    saving = false
                    saveError = err.message?.takeIf { it.isNotBlank() } ?: "保存设计 Skill 失败，请重试"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (latestProjectId == targetProjectId) {
                    saving = false
                    saveError = e.message?.takeIf { it.isNotBlank() } ?: "保存设计 Skill 失败，请重试"
                }
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !saving,
            dismissOnClickOutside = !saving,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(26.dp),
            color = SkillDialogBg,
            border = BorderStroke(1.dp, SkillDialogBorder),
            tonalElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "设计 Skill",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = LingGouColors.EspressoInk,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${project.name.ifBlank { "当前作品" }} · 内置风格同步预览与导出",
                            fontSize = 13.sp,
                            color = LingGouColors.WarmTaupe,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !saving, role = Role.Button, onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭",
                            tint = if (saving) LingGouColors.MutedTaupe else LingGouColors.WarmTaupe,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                when (val state = loadState) {
                    SkillLoadState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = LingGouColors.EspressoInk,
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 3.dp,
                                )
                                Text(
                                    text = "正在加载设计 Skill…",
                                    fontSize = 13.sp,
                                    color = LingGouColors.WarmTaupe,
                                )
                            }
                        }
                    }

                    is SkillLoadState.Error -> {
                        SkillErrorBanner(message = state.message)
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SkillSecondaryButton(
                                text = "关闭",
                                enabled = true,
                                modifier = Modifier.weight(1f),
                                onClick = onDismiss,
                            )
                            ApricotPrimaryButton(
                                text = "重试加载",
                                modifier = Modifier.weight(1.2f),
                                onClick = { reloadNonce += 1 },
                            )
                        }
                    }

                    is SkillLoadState.Ready -> {
                        val chosen = state.options.firstOrNull { it.id == selectedSkillId }
                            ?: state.options.firstOrNull()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 400.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            saveError?.let { err ->
                                SkillErrorBanner(message = err)
                            }

                            state.options.forEach { option ->
                                val isSelected = option.id == chosen?.id
                                val isCurrentBound = option.id == project.pageSkill?.id
                                DesignSkillOptionCard(
                                    skill = option,
                                    selected = isSelected,
                                    isCurrentBound = isCurrentBound,
                                    enabled = !saving,
                                    onClick = {
                                        selectedSkillId = option.id
                                        saveError = null
                                    },
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SkillSecondaryButton(
                                text = "取消",
                                enabled = !saving,
                                modifier = Modifier.weight(1f),
                                onClick = onDismiss,
                            )
                            ApricotPrimaryButton(
                                text = if (saving) "保存中…" else "应用",
                                enabled = !saving && chosen != null,
                                modifier = Modifier.weight(1.4f),
                                onClick = { chosen?.let(::applySelection) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesignSkillOptionCard(
    skill: PageSkillDto,
    selected: Boolean,
    isCurrentBound: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val badgeText = when {
        DesignSkillCatalog.isDefaultDesignSkill(skill) -> "内置默认"
        DesignSkillCatalog.isBuiltInDesignSkill(skill) -> "内置规范"
        skill.isCustom -> "自建收录"
        isCurrentBound -> "当前已选"
        else -> skill.sourceBadge.ifBlank { "设计规范" }
    }
    val borderColor = if (selected) LingGouColors.JadeSignal else SkillDialogBorder
    val bgColor = if (selected) SkillCardSelectedBg else SkillCardBg

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .stringersTactilePress(enabled = enabled, pressedScale = 0.985f, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = skill.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LingGouColors.EspressoInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (DesignSkillCatalog.isBuiltInDesignSkill(skill) || isCurrentBound) {
                                LingGouColors.JadeWash
                            } else {
                                LingGouColors.AlmondTile
                            },
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (DesignSkillCatalog.isBuiltInDesignSkill(skill) || isCurrentBound) {
                            LingGouColors.JadeSignal
                        } else {
                            LingGouColors.WarmTaupe
                        },
                        maxLines = 1,
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (selected) LingGouColors.JadeSignal else Color.Transparent)
                    .border(
                        width = 1.dp,
                        color = if (selected) LingGouColors.JadeSignal else LingGouColors.WarmTaupe.copy(alpha = 0.5f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "已选中",
                        tint = LingGouColors.OnPrimaryInk,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        val isBuiltIn = !skill.isCustom && DesignSkillCatalog.isBuiltInDesignSkill(skill)
        val displaySummary = if (isBuiltIn) {
            when (skill.slug.trim().lowercase()) {
                DesignSkillCatalog.MATERIAL_3_SLUG -> "语义配色、清晰字阶，适配不同屏幕。"
                DesignSkillCatalog.STRINGERS_IOS_SLUG -> "悬浮玻璃导航、滑动分段和按压反馈。"
                else -> skill.summary
            }
        } else {
            skill.summary
        }

        if (displaySummary.isNotBlank()) {
            Text(
                text = displaySummary,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = LingGouColors.WarmTaupe,
                maxLines = if (isBuiltIn) 2 else 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!isBuiltIn) {
            val rulePreview = skill.rules.firstOrNull()?.takeIf { it.isNotBlank() }
            if (rulePreview != null) {
                Text(
                    text = "规则要点：$rulePreview",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = LingGouColors.MutedTaupe,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SkillErrorBanner(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SkillErrorBg)
            .border(1.dp, SkillErrorBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Warning,
            contentDescription = null,
            tint = SkillErrorText,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = message,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = SkillErrorText,
        )
    }
}

@Composable
private fun SkillSecondaryButton(
    text: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(CircleShape)
            .background(LingGouColors.AlmondTile)
            .border(1.dp, LingGouColors.WarmTaupe.copy(alpha = 0.25f), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) LingGouColors.EspressoInk else LingGouColors.MutedTaupe,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
