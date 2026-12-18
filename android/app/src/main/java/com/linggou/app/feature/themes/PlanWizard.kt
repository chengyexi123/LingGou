package com.linggou.app.feature.themes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.network.AiThemeProposalDto

private const val MAX_TITLE = 60
private const val MAX_SUBTITLE = 66
private const val MAX_FEATURE = 30
private const val MAX_PITFALLS = 56
private const val MAX_FEATURE_ITEMS = 6
private const val SEP_ITEM = "\u001F"
private const val SEP_FIELD = "\u001E"
private val SPLIT_REGEX = Regex("[、，,；;\\r\\n]+")
private val LINE_BREAK_REGEX = Regex("[\\r\\n]+")
private val STEP_TITLES = listOf("目标与定位", "首版范围", "验收与确认")
private val ERROR_TINT = Color(0xFFFF8A80)

private data class FeatureItem(val checked: Boolean, val text: String)

@Composable
internal fun PlanWizard(
    result: CollisionResultContext,
    index: Int,
    busy: Boolean,
    onCreate: (AiThemeProposalDto, String) -> Unit,
) {
    val proposal = result.proposals.getOrNull(index) ?: result.proposals.firstOrNull() ?: return
    val scopeKey = "${result.generatedKeywords}|${result.platform}|${result.durationTag}|$index|${proposal.title}"
    val (initAcceptance, initRisk) = parsePitfalls(proposal.pitfalls)

    var step by rememberSaveable(scopeKey) { mutableIntStateOf(0) }
    var title by rememberSaveable(scopeKey) { mutableStateOf(cleanLine(proposal.title).take(MAX_TITLE)) }
    var subtitle by rememberSaveable(scopeKey) { mutableStateOf(cleanLine(proposal.subtitle).take(MAX_SUBTITLE)) }
    var encodedFeatures by rememberSaveable(scopeKey) { mutableStateOf(encodeFeatures(initialFeatures(proposal.highlights))) }
    var acceptance by rememberSaveable(scopeKey) { mutableStateOf(initAcceptance) }
    var risk by rememberSaveable(scopeKey) { mutableStateOf(initRisk) }
    var mode by rememberSaveable(scopeKey) { mutableStateOf("SOLO_AGENTS") }

    val features = decodeFeatures(encodedFeatures)
    val selectedFeatures = features.filter { it.checked }.map { sanitizeFeature(it.text).trim() }
    val combinedPitfalls = buildPitfalls(acceptance, risk)

    val stepError = when (step) {
        0 -> validateStep1(title, subtitle)
        1 -> validateStep2(features)
        else -> validateStep3(acceptance, risk, combinedPitfalls)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LingGouColors.PorcelainBase)
            .imePadding(),
    ) {
        StepHeader(
            step = step,
            enabled = !busy,
            onJumpBack = { target -> if (target < step) step = target },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (step) {
                0 -> StepGoalSection(
                    proposal = proposal,
                    title = title,
                    subtitle = subtitle,
                    enabled = !busy,
                    onTitleChange = { title = cleanLine(it).take(MAX_TITLE) },
                    onSubtitleChange = { subtitle = cleanLine(it).take(MAX_SUBTITLE) },
                )
                1 -> StepScopeSection(
                    features = features,
                    enabled = !busy,
                    onChange = { encodedFeatures = encodeFeatures(it) },
                )
                else -> StepConfirmSection(
                    title = title.trim(),
                    subtitle = subtitle.trim(),
                    selectedFeatures = selectedFeatures,
                    acceptance = acceptance,
                    risk = risk,
                    combinedLength = combinedPitfalls.length,
                    mode = mode,
                    enabled = !busy,
                    onAcceptanceChange = { acceptance = cleanLine(it) },
                    onRiskChange = { risk = cleanLine(it) },
                    onModeChange = { mode = it },
                )
            }

            if (stepError != null) {
                Text(
                    text = stepError,
                    color = ERROR_TINT,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        WizardFooter(
            step = step,
            busy = busy,
            canProceed = stepError == null,
            onBack = { if (step > 0) step -= 1 },
            onNextOrCreate = {
                if (step < 2) {
                    step += 1
                } else if (!busy && stepError == null) {
                    val finalDto = proposal.copy(
                        title = title.trim().take(MAX_TITLE),
                        subtitle = subtitle.trim().take(MAX_SUBTITLE),
                        highlights = selectedFeatures,
                        pitfalls = combinedPitfalls,
                    )
                    onCreate(finalDto, mode)
                }
            },
        )
    }
}

@Composable
private fun StepHeader(step: Int, enabled: Boolean, onJumpBack: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LingGouColors.CardSolid)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = STEP_TITLES[step],
                color = LingGouColors.EspressoInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "第 ${step + 1} / 3 步",
                color = LingGouColors.JadeSignal,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            STEP_TITLES.indices.forEach { idx ->
                val active = idx <= step
                val canClick = enabled && idx < step
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (active) LingGouColors.JadeSignal else LingGouColors.HairlineInk)
                        .then(if (canClick) Modifier.clickable { onJumpBack(idx) } else Modifier),
                )
            }
        }
    }
    HorizontalDivider(thickness = 1.dp, color = LingGouColors.HairlineInk)
}

@Composable
private fun StepGoalSection(
    proposal: AiThemeProposalDto,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onTitleChange: (String) -> Unit,
    onSubtitleChange: (String) -> Unit,
) {
    WizardCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (proposal.platform.isNotBlank()) MetaChip(proposal.platform)
            MetaChip(durationLabel(proposal.durationTag))
        }
        WizardField(
            value = title,
            onValueChange = onTitleChange,
            label = "项目标题",
            placeholder = "输入清晰具体的项目名称",
            counter = "${title.length}/$MAX_TITLE",
            enabled = enabled,
            singleLine = false,
        )
        WizardField(
            value = subtitle,
            onValueChange = onSubtitleChange,
            label = "用户场景与目标",
            placeholder = "面向谁，在什么场景下解决什么问题",
            counter = "${subtitle.length}/$MAX_SUBTITLE",
            enabled = enabled,
            minLines = 2,
        )
        if (proposal.comparison.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(LingGouColors.AlmondTile)
                    .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "对比参考：${proposal.comparison.trim()}",
                    color = LingGouColors.EspressoInk,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}

@Composable
private fun StepScopeSection(
    features: List<FeatureItem>,
    enabled: Boolean,
    onChange: (List<FeatureItem>) -> Unit,
) {
    val checkedCount = features.count { it.checked }
    WizardCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "勾选首版核心功能（$checkedCount/3）",
                color = LingGouColors.EspressoInk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "禁用顿号/逗号/分号",
                color = LingGouColors.WarmTaupe,
                fontSize = 11.sp,
            )
        }
        features.forEachIndexed { idx, item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Checkbox(
                    checked = item.checked,
                    enabled = enabled && (item.checked || checkedCount < 3),
                    onCheckedChange = { next ->
                        onChange(features.mapIndexed { i, f -> if (i == idx) f.copy(checked = next) else f })
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = LingGouColors.JadeSignal,
                        uncheckedColor = LingGouColors.WarmTaupe,
                        checkmarkColor = LingGouColors.OnPrimaryInk,
                        disabledCheckedColor = LingGouColors.JadeWash,
                        disabledUncheckedColor = LingGouColors.HairlineInk,
                    ),
                )
                OutlinedTextField(
                    value = item.text,
                    onValueChange = { raw ->
                        val safe = sanitizeFeature(raw).take(MAX_FEATURE)
                        onChange(features.mapIndexed { i, f -> if (i == idx) f.copy(text = safe) else f })
                    },
                    enabled = enabled,
                    singleLine = false,
                    placeholder = { Text("输入功能（≤${MAX_FEATURE}字）", fontSize = 13.sp) },
                    supportingText = {
                        Text("${item.text.length}/$MAX_FEATURE", color = LingGouColors.WarmTaupe, fontSize = 11.sp)
                    },
                    colors = wizardFieldColors(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    enabled = enabled && features.size > 1,
                    onClick = { onChange(features.filterIndexed { i, _ -> i != idx }) },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "移除功能",
                        tint = if (features.size > 1 && enabled) LingGouColors.WarmTaupe else LingGouColors.HairlineInk,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        if (features.size < MAX_FEATURE_ITEMS) {
            OutlinedButton(
                enabled = enabled,
                onClick = { onChange(features + FeatureItem(checked = checkedCount < 3, text = "")) },
                border = BorderStroke(1.dp, LingGouColors.HairlineInk),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = LingGouColors.AlmondTile,
                    contentColor = LingGouColors.EspressoInk,
                    disabledContainerColor = LingGouColors.AlmondTile.copy(alpha = 0.5f),
                    disabledContentColor = LingGouColors.WarmTaupe,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("添加功能项", fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun StepConfirmSection(
    title: String,
    subtitle: String,
    selectedFeatures: List<String>,
    acceptance: String,
    risk: String,
    combinedLength: Int,
    mode: String,
    enabled: Boolean,
    onAcceptanceChange: (String) -> Unit,
    onRiskChange: (String) -> Unit,
    onModeChange: (String) -> Unit,
) {
    WizardCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("验收与风险", color = LingGouColors.EspressoInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(
                text = "合计 $combinedLength/$MAX_PITFALLS 字",
                color = if (combinedLength > MAX_PITFALLS) ERROR_TINT else LingGouColors.JadeSignal,
                fontSize = 12.sp,
            )
        }
        WizardField(
            value = acceptance,
            onValueChange = onAcceptanceChange,
            label = "可操作验收标准",
            placeholder = "如：主流程可离线演示并跑通",
            counter = "${acceptance.length}字",
            enabled = enabled,
            singleLine = false,
        )
        WizardField(
            value = risk,
            onValueChange = onRiskChange,
            label = "简短风险提示",
            placeholder = "如：防接口联调延期",
            counter = "${risk.length}字",
            enabled = enabled,
            singleLine = false,
        )
    }

    WizardCard {
        Text("协作方式", color = LingGouColors.EspressoInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModeCard(
                label = "单人 + AI",
                icon = Icons.Rounded.Person,
                selected = mode == "SOLO_AGENTS",
                enabled = enabled,
                onClick = { onModeChange("SOLO_AGENTS") },
                modifier = Modifier.weight(1f),
            )
            ModeCard(
                label = "小组协作",
                icon = Icons.Rounded.Groups,
                selected = mode == "HUMAN_TEAM",
                enabled = enabled,
                onClick = { onModeChange("HUMAN_TEAM") },
                modifier = Modifier.weight(1f),
            )
        }
    }

    WizardCard {
        Text("方案确认", color = LingGouColors.EspressoInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Text(
            text = title,
            color = LingGouColors.EspressoInk,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(text = subtitle, color = LingGouColors.WarmTaupe, fontSize = 13.sp, lineHeight = 18.sp)
        HorizontalDivider(thickness = 1.dp, color = LingGouColors.HairlineInk)
        selectedFeatures.forEachIndexed { idx, item ->
            Text(
                text = "${idx + 1}. $item",
                color = LingGouColors.EspressoInk,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ModeCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) LingGouColors.ActivePillFill else LingGouColors.AlmondTile
    val border = if (selected) LingGouColors.EspressoInk.copy(alpha = 0.3f) else LingGouColors.HairlineInk
    val tint = if (selected) LingGouColors.EspressoInk else LingGouColors.WarmTaupe
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .stringersTactilePress(enabled = enabled, onClick = onClick)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WizardFooter(
    step: Int,
    busy: Boolean,
    canProceed: Boolean,
    onBack: () -> Unit,
    onNextOrCreate: () -> Unit,
) {
    HorizontalDivider(thickness = 1.dp, color = LingGouColors.HairlineInk)
    Surface(color = LingGouColors.PorcelainBase, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (step > 0) {
                OutlinedButton(
                    enabled = !busy,
                    onClick = onBack,
                    border = BorderStroke(1.dp, LingGouColors.HairlineInk),
                    shape = CircleShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = LingGouColors.AlmondTile,
                        contentColor = LingGouColors.EspressoInk,
                        disabledContainerColor = LingGouColors.AlmondTile.copy(alpha = 0.5f),
                        disabledContentColor = LingGouColors.WarmTaupe,
                    ),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text("上一步", fontSize = 14.sp)
                }
            }
            Button(
                enabled = !busy && canProceed,
                onClick = onNextOrCreate,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LingGouColors.PrimaryApricot,
                    contentColor = LingGouColors.OnPrimaryInk,
                    disabledContainerColor = LingGouColors.AlmondTile,
                    disabledContentColor = LingGouColors.WarmTaupe,
                ),
                modifier = Modifier.weight(if (step > 0) 1.4f else 1f).height(48.dp),
            ) {
                if (busy && step == 2) {
                    CircularProgressIndicator(
                        color = LingGouColors.EspressoInk,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("创建中…", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                } else {
                    Text(
                        text = if (step < 2) "下一步" else "确认创建",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun WizardCard(content: @Composable () -> Unit) {
    PorcelainCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 24.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun MetaChip(text: String) {
    Text(
        text = text,
        color = LingGouColors.EspressoInk,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(CircleShape)
            .background(LingGouColors.AlmondTile)
            .border(1.dp, LingGouColors.HairlineInk, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun WizardField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    counter: String,
    enabled: Boolean,
    singleLine: Boolean = false,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        label = { Text(label, fontSize = 12.sp) },
        placeholder = { Text(placeholder, fontSize = 13.sp) },
        supportingText = { Text(counter, color = LingGouColors.WarmTaupe, fontSize = 11.sp) },
        colors = wizardFieldColors(),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun wizardFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = LingGouColors.EspressoInk,
    unfocusedTextColor = LingGouColors.EspressoInk,
    disabledTextColor = LingGouColors.WarmTaupe,
    focusedContainerColor = LingGouColors.AlmondTile,
    unfocusedContainerColor = LingGouColors.AlmondTile,
    disabledContainerColor = LingGouColors.AlmondTile,
    focusedBorderColor = LingGouColors.EspressoInk.copy(alpha = 0.45f),
    unfocusedBorderColor = LingGouColors.HairlineInk,
    disabledBorderColor = LingGouColors.HairlineInk,
    focusedLabelColor = LingGouColors.EspressoInk,
    unfocusedLabelColor = LingGouColors.WarmTaupe,
    focusedPlaceholderColor = LingGouColors.WarmTaupe,
    unfocusedPlaceholderColor = LingGouColors.WarmTaupe,
    cursorColor = LingGouColors.EspressoInk,
)

private fun cleanLine(text: String): String =
    text.replace(LINE_BREAK_REGEX, " ").replace(SEP_ITEM, "").replace(SEP_FIELD, "")

private fun sanitizeFeature(text: String): String =
    cleanLine(text).replace(SPLIT_REGEX, "·")

private fun initialFeatures(highlights: List<String>): List<FeatureItem> {
    val cleaned = highlights
        .map { sanitizeFeature(it).trim().take(MAX_FEATURE) }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .take(MAX_FEATURE_ITEMS)
    if (cleaned.isEmpty()) return listOf(FeatureItem(checked = true, text = ""))
    return cleaned.mapIndexed { idx, text -> FeatureItem(checked = idx < 3, text = text) }
}

private fun encodeFeatures(items: List<FeatureItem>): String =
    items.joinToString(SEP_ITEM) { "${if (it.checked) "1" else "0"}$SEP_FIELD${cleanLine(it.text)}" }

private fun decodeFeatures(encoded: String): List<FeatureItem> {
    if (encoded.isEmpty()) return listOf(FeatureItem(checked = true, text = ""))
    return encoded.split(SEP_ITEM).map { row ->
        val parts = row.split(SEP_FIELD, limit = 2)
        FeatureItem(checked = parts.firstOrNull() == "1", text = parts.getOrElse(1) { "" })
    }
}

private fun parsePitfalls(raw: String): Pair<String, String> {
    val cleaned = cleanLine(raw).trim()
    val defaultAcc = "核心主流程可完整演示"
    val defaultRisk = "控制首版范围防延期"
    if (cleaned.isEmpty()) return defaultAcc to defaultRisk
    val accMatch = Regex("验收[:：]?\\s*([^；;]+)").find(cleaned)?.groupValues?.getOrNull(1)?.trim()
    val riskMatch = Regex("风险[:：]?\\s*(.+)$").find(cleaned)?.groupValues?.getOrNull(1)?.trim()
    if (!accMatch.isNullOrEmpty() && !riskMatch.isNullOrEmpty()) {
        val acc = accMatch.take(26)
        val rsk = riskMatch.take((MAX_PITFALLS - 5 - acc.length).coerceAtLeast(1))
        return acc to rsk
    }
    val riskBudget = (MAX_PITFALLS - 5 - defaultAcc.length).coerceAtLeast(8)
    return defaultAcc to cleaned.take(riskBudget)
}

private fun buildPitfalls(acceptance: String, risk: String): String =
    "验收${acceptance.trim()}；风险${risk.trim()}"

private fun validateStep1(title: String, subtitle: String): String? = when {
    title.trim().isEmpty() -> "请填写项目标题"
    title.trim().length > MAX_TITLE -> "项目标题不能超过 $MAX_TITLE 字"
    subtitle.trim().isEmpty() -> "请填写用户场景与目标"
    subtitle.trim().length > MAX_SUBTITLE -> "用户场景与目标不能超过 $MAX_SUBTITLE 字"
    else -> null
}

private fun validateStep2(items: List<FeatureItem>): String? {
    val checked = items.filter { it.checked }
    if (checked.isEmpty()) return "请至少勾选 1 项首版功能"
    if (checked.size > 3) return "首版范围最多保留 3 项功能"
    val trimmed = checked.map { it.text.trim() }
    if (trimmed.any { it.isEmpty() }) return "已勾选的功能项不能为空"
    if (trimmed.any { it.length > MAX_FEATURE }) return "单条功能不能超过 $MAX_FEATURE 字"
    if (trimmed.any { SPLIT_REGEX.containsMatchIn(it) }) return "功能描述不可包含顿号、逗号或分号"
    if (trimmed.map { it.lowercase() }.distinct().size != trimmed.size) return "已勾选的功能存在重复项"
    return null
}

private fun validateStep3(acceptance: String, risk: String, combined: String): String? = when {
    acceptance.trim().isEmpty() -> "请填写可操作的验收标准"
    risk.trim().isEmpty() -> "请填写简短风险说明"
    combined.length > MAX_PITFALLS -> "验收与风险合计需在 $MAX_PITFALLS 字内，当前超出 ${combined.length - MAX_PITFALLS} 字"
    else -> null
}

