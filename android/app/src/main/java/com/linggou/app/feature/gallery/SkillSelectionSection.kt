package com.linggou.app.feature.gallery

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.CreatePageSkillRequest
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.PageSkillDto
import kotlinx.coroutines.launch

private val RelayChannels = listOf(
    "头条全部" to null,
    "Web 前端" to "WEB",
    "Android" to "ANDROID",
    "桌面 / 标准" to "JAVA",
)

private fun openExternalSkillUrl(
    context: Context,
    url: String,
    onShowMessage: (String) -> Unit,
) {
    val clean = url.trim()
    if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
        onShowMessage("该条目暂未配置有效跳转链接")
        return
    }
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onShowMessage("未找到可打开网页的浏览器应用")
    }
}

private fun hasCopyableInstallCmd(skill: PageSkillDto): Boolean {
    val cmd = skill.installCmd.trim()
    return cmd.isNotEmpty() && !cmd.equals(skill.targetUrl.trim(), ignoreCase = true)
}

private fun publisherMonogram(skill: PageSkillDto): String {
    val slug = skill.slug.lowercase()
    if (slug == DesignSkillCatalog.MATERIAL_3_SLUG) return "M3"
    if (slug == DesignSkillCatalog.STRINGERS_IOS_SLUG) return "ST"
    val src = skill.sourceRef.lowercase()
    return when {
        src.contains("skills.sh") -> "SH"
        src.contains("anthropic") -> "AN"
        src.contains("vercel") -> "VC"
        src.contains("android") -> "AD"
        src.contains("skillsmp") -> "MP"
        src.contains("agentskills") -> "AS"
        src.contains("nextlevel") -> "UX"
        else -> skill.name.take(2).uppercase()
    }
}

private fun publisherAccentColor(skill: PageSkillDto): Color {
    val slug = skill.slug.lowercase()
    if (slug == DesignSkillCatalog.MATERIAL_3_SLUG) return LingGouColors.JadeSignal
    if (slug == DesignSkillCatalog.STRINGERS_IOS_SLUG) return Color(0xFF60A5FA)
    val src = skill.sourceRef.lowercase()
    return when {
        src.contains("skills.sh") || src.contains("vercel") -> LingGouColors.JadeSignal
        src.contains("anthropic") -> Color(0xFFE5A46B)
        src.contains("android") -> Color(0xFF4ADE80)
        src.contains("nextlevel") -> Color(0xFF60A5FA)
        src.contains("skillsmp") -> Color(0xFFC084FC)
        else -> Color(0xFF94A3B8)
    }
}

private fun platformShortLabel(platform: String): String = when (platform.uppercase()) {
    "WEB" -> "WEB"
    "ANDROID" -> "AND"
    else -> "STD"
}

@Composable
fun SkillSelectionSection(
    repo: LingGouRepository,
    session: SessionState,
    searchQuery: String,
    refreshNonce: Int,
    onOpenImportDialog: () -> Unit,
    onRequireLogin: () -> Unit,
    onShowMessage: (String) -> Unit,
    activeProjectSkillId: Int? = null,
    applyingSkillId: Int? = null,
    onApplyToCurrentProject: ((PageSkillDto) -> Unit)? = null,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var selectedChannelIdx by remember { mutableIntStateOf(0) }
    var skills by remember { mutableStateOf<List<PageSkillDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var inspectedSkill by remember { mutableStateOf<PageSkillDto?>(null) }

    LaunchedEffect(selectedChannelIdx, refreshNonce, session.baseUrl, session.offlineMode) {
        loading = true
        val plat = RelayChannels[selectedChannelIdx].second
        val q = searchQuery.trim().ifBlank { null }
        repo.fetchSkills(plat, q)
            .onSuccess { skills = it }
            .onFailure { onShowMessage(it.message ?: "加载 Skill 聚合列表失败") }
        loading = false
    }

    val featuredItem = remember(skills, selectedChannelIdx, searchQuery) {
        if (selectedChannelIdx == 0 && searchQuery.isBlank()) {
            skills.firstOrNull { it.isFeatured } ?: skills.firstOrNull()
        } else {
            null
        }
    }
    val feedItems = remember(skills, featuredItem) {
        if (featuredItem != null) skills.filterNot { it.id == featuredItem.id } else skills
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Channel filter bar (Google News style) + Submit Link button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RelayChannels.forEachIndexed { idx, (label, _) ->
                        val selected = idx == selectedChannelIdx
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) LingGouColors.ActivePillFill else LingGouColors.ChipUnselectedBg)
                                .border(
                                    0.8.dp,
                                    if (selected) Color(0x45FFFFFF) else LingGouColors.HairlineInk,
                                    CircleShape,
                                )
                                .clickable { selectedChannelIdx = idx }
                                .padding(horizontal = 13.dp, vertical = 6.dp),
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
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LingGouColors.AlmondTile)
                        .border(0.8.dp, LingGouColors.HairlineInk, CircleShape)
                        .clickable { onOpenImportDialog() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = LingGouColors.JadeSignal,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "收录链接",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.EspressoInk,
                    )
                }
            }
        }

        if (loading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = LingGouColors.SunsetApricot)
                }
            }
        } else if (skills.isEmpty()) {
            item {
                PorcelainCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("暂无匹配的 Skill 中转资讯", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "点击右上角「收录链接」添加你常用的 GitHub Skill 仓库或导航站。",
                            fontSize = 12.sp,
                            color = LingGouColors.WarmTaupe,
                        )
                    }
                }
            }
        } else {
            // Featured Top Story (Google News Hero Digest Card)
            featuredItem?.let { hero ->
                item(key = "hero_${hero.id}") {
                    SkillHeroDigestCard(
                        skill = hero,
                        isApplied = activeProjectSkillId == hero.id,
                        isApplying = applyingSkillId == hero.id,
                        onOpenSite = { openExternalSkillUrl(context, hero.targetUrl, onShowMessage) },
                        onCopyCmd = {
                            if (hasCopyableInstallCmd(hero)) {
                                val toCopy = hero.installCmd.trim()
                                clipboard.setText(AnnotatedString(toCopy))
                                onShowMessage("已复制：$toCopy")
                            }
                        },
                        onInspect = { inspectedSkill = hero },
                        onApply = onApplyToCurrentProject?.let { apply -> { apply(hero) } },
                    )
                }
            }

            // Editorial section header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = LingGouColors.JadeSignal,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Skill 资源库",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = LingGouColors.EspressoInk,
                        )
                    }
                    Text(
                        text = "${skills.size} 条来源 · 含内置设计规范",
                        fontSize = 11.sp,
                        color = LingGouColors.WarmTaupe,
                    )
                }
            }

            // Compact Google-News-style feed cards
            items(feedItems, key = { it.id }) { skill ->
                SkillNewsRowCard(
                    skill = skill,
                    isApplied = activeProjectSkillId == skill.id,
                    isApplying = applyingSkillId == skill.id,
                    onClickCard = { inspectedSkill = skill },
                    onOpenSite = { openExternalSkillUrl(context, skill.targetUrl, onShowMessage) },
                    onCopyCmd = {
                        if (hasCopyableInstallCmd(skill)) {
                            val toCopy = skill.installCmd.trim()
                            clipboard.setText(AnnotatedString(toCopy))
                            onShowMessage("已复制：$toCopy")
                        }
                    },
                    onApply = onApplyToCurrentProject?.let { apply -> { apply(skill) } },
                )
            }
        }
    }

    // Relay Detail Modal (Editorial digest + source URL + CLI copy + Jump to original site)
    inspectedSkill?.let { sk ->
        val accent = publisherAccentColor(sk)
        AlertDialog(
            onDismissRequest = { inspectedSkill = null },
            title = {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.2f))
                                .border(0.8.dp, accent.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = publisherMonogram(sk),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                            )
                        }
                        Text(
                            text = sk.sourceRef,
                            fontSize = 12.sp,
                            color = LingGouColors.WarmTaupe,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(sk.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = sk.summary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = LingGouColors.EspressoInk,
                    )

                    if (sk.rules.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LingGouColors.AlmondTile)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (DesignSkillCatalog.isBuiltInDesignSkill(sk)) "核心设计规则" else "看点速览",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = LingGouColors.JadeSignal,
                            )
                            sk.rules.forEach { point ->
                                Text(
                                    text = "• $point",
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = LingGouColors.WarmTaupe,
                                )
                            }
                        }
                    }

                    if (sk.antiPatterns.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LingGouColors.AlmondTile)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "需避免的反模式",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = LingGouColors.DangerSignal,
                            )
                            sk.antiPatterns.forEach { anti ->
                                Text(
                                    text = "• $anti",
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = LingGouColors.WarmTaupe,
                                )
                            }
                        }
                    }

                    if (sk.targetUrl.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LingGouColors.AlmondTile)
                                .clickable {
                                    clipboard.setText(AnnotatedString(sk.targetUrl))
                                    onShowMessage("已复制参考来源链接")
                                }
                                .padding(10.dp),
                        ) {
                            Text("参考来源（点击复制）", fontSize = 10.sp, color = LingGouColors.MutedTaupe)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = sk.targetUrl,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = LingGouColors.JadeSignal,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (hasCopyableInstallCmd(sk)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LingGouColors.AlmondTile)
                                .clickable {
                                    clipboard.setText(AnnotatedString(sk.installCmd.trim()))
                                    onShowMessage("已复制安装命令")
                                }
                                .padding(10.dp),
                        ) {
                            Text("CLI 安装命令（点击复制）", fontSize = 10.sp, color = LingGouColors.MutedTaupe)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = sk.installCmd,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = LingGouColors.EspressoInk,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (onApplyToCurrentProject != null) {
                        val isApplied = activeProjectSkillId == sk.id
                        val isBusy = applyingSkillId == sk.id
                        TextButton(
                            enabled = !isBusy,
                            modifier = Modifier.heightIn(min = 48.dp),
                            onClick = {
                                onApplyToCurrentProject(sk)
                                inspectedSkill = null
                            },
                        ) {
                            Text(
                                text = when {
                                    isBusy -> "应用中…"
                                    isApplied -> "当前已用"
                                    else -> "应用到作品"
                                },
                                color = LingGouColors.EspressoInk,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (hasCopyableInstallCmd(sk)) {
                        TextButton(
                            modifier = Modifier.heightIn(min = 48.dp),
                            onClick = {
                                val cmd = sk.installCmd.trim()
                                clipboard.setText(AnnotatedString(cmd))
                                onShowMessage("已复制：$cmd")
                            },
                        ) {
                            Text("复制命令", color = LingGouColors.EspressoInk, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    TextButton(
                        modifier = Modifier.heightIn(min = 48.dp),
                        onClick = {
                            val target = sk.targetUrl
                            inspectedSkill = null
                            openExternalSkillUrl(context, target, onShowMessage)
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = LingGouColors.JadeSignal,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("前往原站", color = LingGouColors.JadeSignal, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = { inspectedSkill = null },
                ) {
                    Text("关闭", color = LingGouColors.WarmTaupe)
                }
            },
        )
    }
}

@Composable
private fun SkillHeroDigestCard(
    skill: PageSkillDto,
    isApplied: Boolean,
    isApplying: Boolean,
    onOpenSite: () -> Unit,
    onCopyCmd: () -> Unit,
    onInspect: () -> Unit,
    onApply: (() -> Unit)?,
) {
    val accent = publisherAccentColor(skill)
    PorcelainCard(
        cornerRadius = 26.dp,
        modifier = Modifier
            .fillMaxWidth()
            .stringersTactilePress(pressedScale = 0.985f, onClick = onInspect),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.10f), Color.Transparent),
                    ),
                )
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.22f))
                            .border(0.8.dp, accent.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = publisherMonogram(skill),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                        )
                    }
                    Text(
                        text = skill.sourceRef,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.EspressoInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LingGouColors.JadeWash)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = if (isApplied) "当前已用 · ${skill.sourceBadge}" else skill.sourceBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = LingGouColors.JadeSignal,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = skill.name,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                color = LingGouColors.EspressoInk,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = skill.summary,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = LingGouColors.WarmTaupe,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            if (hasCopyableInstallCmd(skill)) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LingGouColors.AlmondTile)
                        .clickable { onCopyCmd() }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$ ${skill.installCmd}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = LingGouColors.EspressoInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "复制命令",
                        tint = LingGouColors.WarmTaupe,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(LingGouColors.AlmondTile)
                        .border(0.8.dp, LingGouColors.HairlineInk, CircleShape)
                        .stringersTactilePress(pressedScale = 0.96f, onClick = onInspect),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "查看规则",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.EspressoInk,
                    )
                }

                if (onApply != null) {
                    Row(
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(if (isApplied) LingGouColors.JadeWash else LingGouColors.PrimaryApricot)
                            .border(
                                width = if (isApplied) 0.8.dp else 0.dp,
                                color = if (isApplied) LingGouColors.JadeSignal.copy(alpha = 0.45f) else Color.Transparent,
                                shape = CircleShape,
                            )
                            .stringersTactilePress(
                                enabled = !isApplying,
                                pressedScale = 0.96f,
                                onClick = onApply,
                            ),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when {
                                isApplying -> "应用中…"
                                isApplied -> "当前作品已用"
                                else -> "应用到当前作品"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isApplied) LingGouColors.JadeSignal else LingGouColors.OnPrimaryInk,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(LingGouColors.PrimaryApricot)
                            .stringersTactilePress(pressedScale = 0.96f, onClick = onOpenSite),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "直达原站",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = LingGouColors.OnPrimaryInk,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = LingGouColors.OnPrimaryInk,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillNewsRowCard(
    skill: PageSkillDto,
    isApplied: Boolean,
    isApplying: Boolean,
    onClickCard: () -> Unit,
    onOpenSite: () -> Unit,
    onCopyCmd: () -> Unit,
    onApply: (() -> Unit)?,
) {
    val accent = publisherAccentColor(skill)
    val isBuiltIn = DesignSkillCatalog.isBuiltInDesignSkill(skill)
    PorcelainCard(
        cornerRadius = 22.dp,
        modifier = Modifier
            .fillMaxWidth()
            .stringersTactilePress(pressedScale = 0.985f, onClick = onClickCard),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Top source masthead (Google News style)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = publisherMonogram(skill).take(1),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                        )
                    }
                    Text(
                        text = skill.sourceRef,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = LingGouColors.WarmTaupe,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (skill.isCustom || isBuiltIn || isApplied) LingGouColors.JadeWash else LingGouColors.AlmondTile)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = when {
                            isApplied -> "当前已用"
                            skill.isCustom -> "自建收录"
                            else -> skill.sourceBadge
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (skill.isCustom || isBuiltIn || isApplied) LingGouColors.JadeSignal else LingGouColors.WarmTaupe,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Main Google-News split: Headline + Digest on left, Publisher Tile on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = skill.name,
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = LingGouColors.EspressoInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = skill.summary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = LingGouColors.WarmTaupe,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Right editorial monogram badge (Google News thumbnail slot)
                Column(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(LingGouColors.AlmondTile)
                        .border(0.8.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .clickable { onOpenSite() },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = publisherMonogram(skill),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${platformShortLabel(skill.platform)} ↗",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.WarmTaupe,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Bottom quick action bar: topic pills + Apply / Copy CLI + Direct Jump
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    skill.triggers.take(2).forEach { tag ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(LingGouColors.AlmondTile)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = tag,
                                fontSize = 10.sp,
                                color = LingGouColors.MutedTaupe,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onApply != null && (isBuiltIn || skill.isCustom)) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(enabled = !isApplying) { onApply() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isApplied) LingGouColors.JadeWash else LingGouColors.PrimaryApricot)
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = when {
                                        isApplying -> "应用中…"
                                        isApplied -> "已用"
                                        else -> "应用到作品"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isApplied) LingGouColors.JadeSignal else LingGouColors.OnPrimaryInk,
                                )
                            }
                        }
                    } else if (hasCopyableInstallCmd(skill)) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { onCopyCmd() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(LingGouColors.AlmondTile)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "复制命令",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LingGouColors.WarmTaupe,
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { onOpenSite() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(LingGouColors.JadeWash)
                                .border(0.7.dp, LingGouColors.JadeSignal.copy(alpha = 0.45f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "原站",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = LingGouColors.JadeSignal,
                            )
                            Spacer(Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = LingGouColors.JadeSignal,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImportSkillDialog(
    repo: LingGouRepository,
    onDismiss: () -> Unit,
    onSuccess: (PageSkillDto) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var targetUrl by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf("WEB") }
    var installCmd by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("收录 Skill 外部链接", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("标题 / Skill 名称") },
                    placeholder = { Text("如：Awesome Tailwind UI Skills") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetUrl,
                    onValueChange = { targetUrl = it },
                    label = { Text("原站链接 (https://...)") },
                    placeholder = { Text("https://github.com/...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("WEB" to "Web 前端", "ANDROID" to "Android", "JAVA" to "桌面/标准").forEach { (code, label) ->
                        val sel = platform == code
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (sel) LingGouColors.ActivePillFill else LingGouColors.AlmondTile)
                                .border(0.8.dp, if (sel) Color(0x45FFFFFF) else LingGouColors.HairlineInk, CircleShape)
                                .clickable { platform = code }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                color = if (sel) Color.White else LingGouColors.WarmTaupe,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = installCmd,
                    onValueChange = { installCmd = it },
                    label = { Text("CLI 安装命令（可选）") },
                    placeholder = { Text("npx skills add owner/repo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("一句话速览说明（可选）") },
                    placeholder = { Text("说明它适合什么页面风格或场景") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    val cleanUrl = targetUrl.trim()
                    if (name.isBlank() || (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://"))) {
                        onShowMessage("请填写标题和以 http(s):// 开头的有效原站链接")
                        return@TextButton
                    }
                    scope.launch {
                        saving = true
                        repo.createSkill(
                            CreatePageSkillRequest(
                                name = name.trim(),
                                platform = platform,
                                sourceRef = "",
                                sourceBadge = "自建收录",
                                targetUrl = cleanUrl,
                                installCmd = installCmd.trim(),
                                summary = summary.trim(),
                            ),
                        ).onSuccess { created ->
                            onShowMessage("已收录「${created.name}」到 Skill 中转流")
                            onSuccess(created)
                        }.onFailure {
                            onShowMessage(it.message ?: "收录失败")
                        }
                        saving = false
                    }
                },
            ) {
                Text(if (saving) "收录中..." else "确认收录", color = LingGouColors.JadeSignal, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) {
                Text("取消", color = LingGouColors.WarmTaupe)
            }
        },
    )
}
