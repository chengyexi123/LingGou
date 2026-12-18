package com.linggou.app.feature.themes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.network.AiThemeProposalDto

internal const val MAX_INSPIRATIONS = 8
internal const val MAX_INSPIRATION_LENGTH = 32
internal const val MAX_KEYWORDS_LENGTH = 280
internal const val COLLAB_MODE_SOLO = "SOLO_AGENTS"
internal const val COLLAB_MODE_TEAM = "HUMAN_TEAM"

private const val PRESET_PAGE_SIZE = 6

internal val PlatformOptions = listOf(
    "ANDROID" to "Android",
    "WEB" to "Web",
    "JAVA" to "Java",
    "DESKTOP" to "桌面",
)

internal fun platformOptionLabel(platform: String): String {
    val normalized = platform.trim().uppercase()
    return PlatformOptions.firstOrNull { it.first == normalized }?.second ?: platform
}

internal val CrossDomainPresets = listOf(
    "夜跑声景",
    "宿舍断电",
    "像素手账",
    "社恐破冰",
    "植物情绪",
    "旧物漂流",
    "自习盲盒",
    "方言寻宝",
    "非遗纹样",
    "食堂拼桌",
    "气味日记",
    "胶片慢社交",
    "错题养成",
    "声音标本",
    "节气食谱",
    "猫狗地图",
    "失眠电台",
    "纸上剧本杀",
    "课间五分钟",
    "雨天限定",
    "城市微探险",
    "电子木鱼",
    "反内卷时钟",
    "废话翻译器",
)

internal enum class CollisionSource(val label: String) {
    AI("AI 生成"),
    LOCAL("本地构思"),
}

internal data class CollisionResultContext(
    val generatedKeywords: String,
    val source: CollisionSource,
    val platform: String,
    val durationTag: String,
    val reverseMode: Boolean,
    val alternate: Boolean,
    val proposals: List<AiThemeProposalDto>,
)

internal fun buildCollisionKeywords(
    inspirations: List<String>,
    reverseMode: Boolean,
): String {
    val joined = inspirations.joinToString(" × ")
    val raw = if (reverseMode && joined.isNotBlank()) "反向：$joined" else joined
    return raw.take(MAX_KEYWORDS_LENGTH)
}

@Composable
internal fun CollisionPreviewStrip(
    inspirations: List<String>,
    onExpand: () -> Unit,
) {
    PorcelainCard(
        cornerRadius = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = LingGouColors.SunsetApricot,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = inspirations.joinToString(" × "),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = LingGouColors.EspressoInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "编辑灵感",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LingGouColors.SunsetApricot,
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "展开创意生成",
                    tint = LingGouColors.SunsetApricot,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CollisionPanel(
    inspirations: List<String>,
    selectedPlatform: String,
    activeDurationLabel: String,
    reverseMode: Boolean,
    colliding: Boolean,
    onAddInspiration: (String) -> Unit,
    onRemoveInspiration: (String) -> Unit,
    onRandomBoost: () -> Unit,
    onSelectPlatform: (String) -> Unit,
    onToggleReverseMode: () -> Unit,
    onCollide: () -> Unit,
    onCollapse: () -> Unit,
) {
    var customInput by rememberSaveable { mutableStateOf("") }
    var presetPage by remember { mutableIntStateOf(0) }
    val pageCount = (CrossDomainPresets.size + PRESET_PAGE_SIZE - 1) / PRESET_PAGE_SIZE
    val visiblePresets = remember(presetPage) {
        val start = (presetPage % pageCount) * PRESET_PAGE_SIZE
        CrossDomainPresets.drop(start).take(PRESET_PAGE_SIZE)
    }
    val isFull = inspirations.size >= MAX_INSPIRATIONS

    fun submitCustomInput() {
        val cleaned = customInput.trim()
        if (cleaned.isEmpty()) return
        val shouldClear = !isFull && cleaned !in inspirations
        onAddInspiration(cleaned)
        if (shouldClear) {
            customInput = ""
        }
    }

    PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CollisionPanelHeader(
                count = inspirations.size,
                isFull = isFull,
                onRandomBoost = onRandomBoost,
                onCollapse = onCollapse,
            )

            BasketChipSection(
                inspirations = inspirations,
                onRemove = onRemoveInspiration,
            )

            CustomInputRow(
                value = customInput,
                isFull = isFull,
                onValueChange = { next ->
                    if (next.length <= MAX_INSPIRATION_LENGTH) {
                        customInput = next
                    }
                },
                onSubmit = ::submitCustomInput,
            )

            PresetPickerSection(
                presets = visiblePresets,
                selectedInspirations = inspirations,
                onShufflePage = { presetPage = (presetPage + 1) % pageCount },
                onTogglePreset = { preset ->
                    if (preset in inspirations) {
                        onRemoveInspiration(preset)
                    } else {
                        onAddInspiration(preset)
                    }
                },
            )

            CollisionConfigRow(
                selectedPlatform = selectedPlatform,
                reverseMode = reverseMode,
                onSelectPlatform = onSelectPlatform,
                onToggleReverseMode = onToggleReverseMode,
            )

            CollisionFooterBar(
                activeDurationLabel = activeDurationLabel,
                canCollide = inspirations.isNotEmpty() && !colliding,
                colliding = colliding,
                hasInspirations = inspirations.isNotEmpty(),
                onCollide = onCollide,
            )
        }
    }
}

@Composable
private fun CollisionPanelHeader(
    count: Int,
    isFull: Boolean,
    onRandomBoost: () -> Unit,
    onCollapse: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "创意生成",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = LingGouColors.EspressoInk,
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isFull) LingGouColors.ApricotWash else LingGouColors.AlmondTile)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "$count/$MAX_INSPIRATIONS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isFull) LingGouColors.SunsetApricot else LingGouColors.WarmTaupe,
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .stringersTactilePress(onClick = onRandomBoost)
                    .clip(CircleShape)
                    .background(LingGouColors.ApricotWash)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        tint = LingGouColors.SunsetApricot,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "随机添加",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.SunsetApricot,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .stringersTactilePress(onClick = onCollapse)
                    .clip(CircleShape)
                    .background(LingGouColors.AlmondTile)
                    .padding(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "收起面板",
                    tint = LingGouColors.WarmTaupe,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BasketChipSection(
    inspirations: List<String>,
    onRemove: (String) -> Unit,
) {
    if (inspirations.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(LingGouColors.AlmondTile)
                .border(0.8.dp, LingGouColors.HairlineInk, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            Text(
                text = "从下面选一个灵感，或写下自己的想法。",
                fontSize = 12.sp,
                color = LingGouColors.WarmTaupe,
            )
        }
        return
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        inspirations.forEach { item ->
            Row(
                modifier = Modifier
                    .stringersTactilePress { onRemove(item) }
                    .clip(CircleShape)
                    .background(LingGouColors.ActivePillFill)
                    .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "移除 $item",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun CustomInputRow(
    value: String,
    isFull: Boolean,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val canAdd = value.trim().isNotEmpty() && !isFull
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = {
                Text(
                    text = if (isFull) "已满 8 项，先删掉一个再加" else "输入自定义灵感（32字内）",
                    fontSize = 13.sp,
                    color = LingGouColors.MutedTaupe,
                )
            },
            enabled = !isFull,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (canAdd) onSubmit() }),
        )
        Box(
            modifier = Modifier
                .stringersTactilePress(enabled = canAdd, onClick = onSubmit)
                .clip(CircleShape)
                .background(if (canAdd) LingGouColors.PrimaryApricot else LingGouColors.ChipUnselectedBg)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "添加灵感",
                tint = if (canAdd) LingGouColors.OnPrimaryInk else LingGouColors.MutedTaupe,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetPickerSection(
    presets: List<String>,
    selectedInspirations: List<String>,
    onShufflePage: () -> Unit,
    onTogglePreset: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "跨界灵感",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = LingGouColors.WarmTaupe,
            )
            Row(
                modifier = Modifier
                    .stringersTactilePress(onClick = onShufflePage)
                    .clip(CircleShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = LingGouColors.WarmTaupe,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "换一批",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = LingGouColors.WarmTaupe,
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            presets.forEach { preset ->
                val selected = preset in selectedInspirations
                Box(
                    modifier = Modifier
                        .stringersTactilePress { onTogglePreset(preset) }
                        .clip(CircleShape)
                        .background(if (selected) LingGouColors.ApricotWash else LingGouColors.ChipUnselectedBg)
                        .border(
                            width = 0.8.dp,
                            color = if (selected) LingGouColors.SunsetApricot.copy(alpha = 0.6f) else LingGouColors.HairlineInk,
                            shape = CircleShape,
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (selected) "✓ $preset" else "+ $preset",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (selected) LingGouColors.SunsetApricot else LingGouColors.EspressoInk,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollisionConfigRow(
    selectedPlatform: String,
    reverseMode: Boolean,
    onSelectPlatform: (String) -> Unit,
    onToggleReverseMode: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PlatformOptions.forEach { (code, label) ->
            val selected = selectedPlatform == code
            Box(
                modifier = Modifier
                    .stringersTactilePress { onSelectPlatform(code) }
                    .clip(CircleShape)
                    .background(if (selected) LingGouColors.ActivePillFill else LingGouColors.AlmondTile)
                    .border(
                        width = 0.8.dp,
                        color = if (selected) Color(0x45FFFFFF) else LingGouColors.HairlineInk,
                        shape = CircleShape,
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) Color.White else LingGouColors.WarmTaupe,
                )
            }
        }

        Box(
            modifier = Modifier
                .stringersTactilePress(onClick = onToggleReverseMode)
                .clip(CircleShape)
                .background(if (reverseMode) LingGouColors.ActivePillFill else LingGouColors.AlmondTile)
                .border(
                    width = 0.8.dp,
                    color = if (reverseMode) Color(0x45FFFFFF) else LingGouColors.HairlineInk,
                    shape = CircleShape,
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    tint = if (reverseMode) LingGouColors.JadeSignal else LingGouColors.WarmTaupe,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "反向构思",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (reverseMode) LingGouColors.EspressoInk else LingGouColors.WarmTaupe,
                )
            }
        }
    }
}

@Composable
private fun CollisionFooterBar(
    activeDurationLabel: String,
    canCollide: Boolean,
    colliding: Boolean,
    hasInspirations: Boolean,
    onCollide: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "工期：$activeDurationLabel",
            fontSize = 12.sp,
            color = LingGouColors.MutedTaupe,
        )
        Box(
            modifier = Modifier
                .stringersTactilePress(enabled = canCollide, onClick = onCollide)
                .clip(CircleShape)
                .background(if (canCollide) LingGouColors.PrimaryApricot else LingGouColors.ChipUnselectedBg)
                .padding(horizontal = 18.dp, vertical = 9.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (colliding) {
                    CircularProgressIndicator(
                        color = LingGouColors.SunsetApricot,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "生成中...",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = LingGouColors.SunsetApricot,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (hasInspirations) LingGouColors.OnPrimaryInk else LingGouColors.MutedTaupe,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "生成选题",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (hasInspirations) LingGouColors.OnPrimaryInk else LingGouColors.MutedTaupe,
                    )
                }
            }
        }
    }
}

@Composable
internal fun CollisionResultsHeader(
    result: CollisionResultContext,
    errorNotice: String?,
    errorActionLabel: String = "重试 AI",
    colliding: Boolean,
    onReroll: () -> Unit,
    onErrorAction: () -> Unit,
    onClear: () -> Unit,
) {
    val isAi = result.source == CollisionSource.AI
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isAi) LingGouColors.ApricotWash else LingGouColors.JadeWash)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = result.source.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isAi) LingGouColors.SunsetApricot else LingGouColors.JadeSignal,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = result.generatedKeywords,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LingGouColors.EspressoInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .stringersTactilePress(enabled = !colliding, onClick = onReroll)
                        .clip(CircleShape)
                        .background(LingGouColors.ChipUnselectedBg)
                        .border(0.8.dp, LingGouColors.HairlineInk, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (colliding) "生成中" else "换一组",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.WarmTaupe,
                    )
                }
                Box(
                    modifier = Modifier
                        .stringersTactilePress(onClick = onClear)
                        .clip(CircleShape)
                        .background(LingGouColors.ChipUnselectedBg)
                        .padding(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清空结果",
                        tint = LingGouColors.WarmTaupe,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        if (!errorNotice.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LingGouColors.JadeWash)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = errorNotice,
                    fontSize = 12.sp,
                    color = LingGouColors.JadeSignal,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = errorActionLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = LingGouColors.SunsetApricot,
                    modifier = Modifier.clickable(enabled = !colliding, onClick = onErrorAction),
                )
            }
        }
    }
}

@Composable
internal fun CollisionProposalCard(
    proposal: AiThemeProposalDto,
    source: CollisionSource,
    creating: Boolean,
    onCreateProject: (collabMode: String) -> Unit,
) {
    var collabMode by rememberSaveable(proposal.title, proposal.platform) {
        mutableStateOf(COLLAB_MODE_SOLO)
    }
    val isAi = source == CollisionSource.AI

    PorcelainCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = proposal.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = LingGouColors.EspressoInk,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isAi) LingGouColors.ApricotWash else LingGouColors.JadeWash)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = platformOptionLabel(proposal.platform),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isAi) LingGouColors.SunsetApricot else LingGouColors.JadeSignal,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = proposal.subtitle,
                fontSize = 13.sp,
                color = LingGouColors.WarmTaupe,
            )

            if (proposal.highlights.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                proposal.highlights.forEach { highlight ->
                    Text(
                        text = "• $highlight",
                        fontSize = 12.sp,
                        color = LingGouColors.EspressoInk,
                    )
                }
            }

            if (proposal.pitfalls.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "避坑：${proposal.pitfalls}",
                    fontSize = 12.sp,
                    color = LingGouColors.WarmTaupe,
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CollabModeToggle(
                    selectedMode = collabMode,
                    onSelect = { collabMode = it },
                )
                Box(
                    modifier = Modifier
                        .stringersTactilePress(enabled = !creating) { onCreateProject(collabMode) }
                        .clip(CircleShape)
                        .background(LingGouColors.PrimaryApricot)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = if (creating) "创建中..." else "创建项目 →",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.OnPrimaryInk,
                    )
                }
            }
        }
    }
}

@Composable
private fun CollabModeToggle(
    selectedMode: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(LingGouColors.AlmondTile)
            .border(0.8.dp, LingGouColors.HairlineInk, CircleShape)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        CollabModeOption(
            label = "单人 + AI",
            selected = selectedMode == COLLAB_MODE_SOLO,
            onClick = { onSelect(COLLAB_MODE_SOLO) },
        )
        CollabModeOption(
            label = "小组协作",
            selected = selectedMode == COLLAB_MODE_TEAM,
            onClick = { onSelect(COLLAB_MODE_TEAM) },
        )
    }
}

@Composable
private fun CollabModeOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .stringersTactilePress(onClick = onClick)
            .clip(CircleShape)
            .background(if (selected) LingGouColors.ActivePillFill else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else LingGouColors.WarmTaupe,
        )
    }
}
