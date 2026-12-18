package com.linggou.app.feature.themes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.network.AiThemeProposalDto
import kotlin.math.roundToInt

private enum class ComparePref(val label: String) {
    FAST("省时落地"), SHOWCASE("展示亮点"), BALANCED("稳妥均衡")
}

private data class CompareRec(val index: Int, val bestIndices: List<Int>, val reason: String)

private data class ProposalProfile(
    val features: List<String>,
    val deps: List<String>,
    val demoTags: List<String>,
    val durationRank: Int,
    val platformMatches: Boolean
)

@Composable
internal fun ProposalCompare(result: CollisionResultContext, onPlan: (Int) -> Unit) {
    val proposals = result.proposals
    if (proposals.isEmpty()) {
        Box(Modifier.fillMaxSize().background(LingGouColors.PorcelainBase), Alignment.Center) {
            Text("暂无可对比方案", color = LingGouColors.WarmTaupe, fontSize = 14.sp)
        }
        return
    }
    val resultKey = remember(result) {
        buildString {
            append(result.durationTag).append('|').append(result.platform)
            proposals.forEach { p ->
                append('|').append(p.title).append(':').append(p.subtitle)
                    .append(':').append(p.durationTag).append(':').append(p.highlights.size)
            }
        }
    }
    val profiles = remember(result) { proposals.map { analyzeProposal(it, result) } }
    var prefName by rememberSaveable(resultKey) { mutableStateOf(ComparePref.FAST.name) }
    val pref = ComparePref.entries.firstOrNull { it.name == prefName } ?: ComparePref.FAST
    val rec = remember(result, profiles, pref) { recommendProposal(result, profiles, pref) }
    var selected by rememberSaveable(resultKey) { mutableIntStateOf(rec.index) }
    val safeSelected = selected.coerceIn(0, proposals.lastIndex)
    var scrollNonce by remember(resultKey) { mutableIntStateOf(0) }
    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize().background(LingGouColors.PorcelainBase)) {
        val bounded = constraints.hasBoundedHeight
        val labelW = 68.dp
        val viewportW = (maxWidth - 24.dp - labelW).coerceAtLeast(1.dp)
        val rightW = (maxWidth - 24.dp - labelW).coerceAtLeast(220.dp)
        val colW = when (proposals.size) {
            1 -> rightW
            2 -> (rightW / 2f).coerceAtLeast(132.dp)
            else -> (rightW * 0.58f).coerceIn(144.dp, 196.dp)
        }
        val scrollReady = hScroll.maxValue < Int.MAX_VALUE
        LaunchedEffect(resultKey, scrollNonce, scrollReady) {
            if (!scrollReady || proposals.size <= 1) return@LaunchedEffect
            val colWPx = with(density) { colW.toPx() }
            val viewportPx = with(density) { viewportW.toPx() }.roundToInt().coerceAtLeast(1)
            val colStart = (safeSelected * colWPx).roundToInt()
            val colEnd = ((safeSelected + 1) * colWPx).roundToInt()
            val current = hScroll.value
            val rawTarget = when {
                colStart < current -> colStart
                colEnd > current + viewportPx -> (colEnd - viewportPx).coerceAtMost(colStart)
                else -> current
            }
            val target = rawTarget.coerceIn(0, hScroll.maxValue)
            if (target != current) hScroll.animateScrollTo(target)
        }
        Column(if (bounded) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ComparePref.entries.forEach { item ->
                    val active = item == pref
                    Box(
                        modifier = Modifier
                            .stringersTactilePress {
                                prefName = item.name
                                selected = recommendProposal(result, profiles, item).index
                                scrollNonce++
                            }
                            .clip(CircleShape)
                            .background(if (active) LingGouColors.ActivePillFill else LingGouColors.AlmondTile)
                            .border(
                                1.dp,
                                if (active) LingGouColors.EspressoInk.copy(alpha = 0.28f) else LingGouColors.HairlineInk,
                                CircleShape
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            item.label,
                            color = if (active) LingGouColors.EspressoInk else LingGouColors.WarmTaupe,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(durationLabel(result.durationTag), color = LingGouColors.WarmTaupe, fontSize = 11.sp, maxLines = 1)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                    .stringersTactilePress {
                        selected = rec.index
                        scrollNonce++
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .background(LingGouColors.CardSolid)
                    .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(22.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TagBadge(if (proposals.size == 1) "单方案" else "规则推荐", LingGouColors.JadeSignal, LingGouColors.JadeWash)
                Text(rec.reason, color = LingGouColors.EspressoInk, fontSize = 12.sp, lineHeight = 17.sp)
            }
            Spacer(Modifier.height(8.dp))
            val tableMod = if (bounded) Modifier.weight(1f).verticalScroll(vScroll) else Modifier.fillMaxWidth()
            Column(
                tableMod.padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(22.dp))
                    .background(LingGouColors.CardSolid)
            ) {
                CompareRow(if (proposals.size > 2) "维度\n左滑看全" else "维度", labelW, colW, hScroll, proposals.size, safeSelected, true) { i ->
                    val p = proposals[i]
                    val isSel = i == safeSelected
                    Column(Modifier.fillMaxSize().clickable { selected = i }.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("方案${i + 1}", color = if (isSel) LingGouColors.EspressoInk else LingGouColors.WarmTaupe, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                if (proposals.size > 1 && i in rec.bestIndices) {
                                    TagBadge(if (rec.bestIndices.size > 1) "并列" else "优先", LingGouColors.JadeSignal, LingGouColors.JadeWash)
                                }
                            }
                            Icon(
                                if (isSel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isSel) LingGouColors.JadeSignal else LingGouColors.WarmTaupe,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(p.title.ifBlank { "未命名方案" }, color = LingGouColors.EspressoInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
                val rows: List<Pair<String, (Int) -> String>> = listOf(
                    "工期适配" to { i -> durationFitText(proposals[i], profiles[i], result.durationTag) },
                    "功能依赖" to { i -> featuresText(proposals[i], profiles[i], result.platform) },
                    "实现难点" to { i -> difficultyText(proposals[i], profiles[i], result.platform) },
                    "主要风险" to { i -> riskText(proposals[i]) }
                )
                rows.forEach { (dim, content) ->
                    HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 0.5.dp)
                    CompareRow(dim, labelW, colW, hScroll, proposals.size, safeSelected, false) { i ->
                        Text(content(i), color = LingGouColors.EspressoInk, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.fillMaxSize().clickable { selected = i }.padding(8.dp))
                    }
                }
                HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 0.5.dp)
                CompareRow("对比建议", labelW, colW, hScroll, proposals.size, safeSelected, false) { i ->
                    val p = proposals[i]
                    val isAi = result.source == CollisionSource.AI && p.comparison.isNotBlank()
                    Column(Modifier.fillMaxSize().clickable { selected = i }.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TagBadge(
                            if (isAi) "AI对比" else "规则对照",
                            if (isAi) LingGouColors.JadeSignal else LingGouColors.WarmTaupe,
                            if (isAi) LingGouColors.JadeWash else LingGouColors.AlmondTile
                        )
                        Text(if (isAi) p.comparison.trim() else localCompareText(i, result, profiles), color = LingGouColors.EspressoInk, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
            HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 0.5.dp, modifier = Modifier.padding(top = 8.dp))
            Row(
                Modifier.fillMaxWidth().background(LingGouColors.PorcelainBase).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text("已选方案${safeSelected + 1}", color = LingGouColors.JadeSignal, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Text(proposals[safeSelected].title.ifBlank { "未命名方案" }, color = LingGouColors.EspressoInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                ApricotPrimaryButton(
                    text = "进入规划",
                    onClick = { onPlan(safeSelected) }
                )
            }
        }
    }
}

@Composable
private fun CompareRow(
    label: String,
    labelW: Dp,
    colW: Dp,
    hScroll: androidx.compose.foundation.ScrollState,
    count: Int,
    selected: Int,
    header: Boolean,
    cell: @Composable (Int) -> Unit
) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(
            Modifier.width(labelW).fillMaxHeight().background(LingGouColors.AlmondTile).padding(horizontal = 6.dp, vertical = 8.dp),
            contentAlignment = if (header) Alignment.CenterStart else Alignment.TopStart
        ) {
            Text(label, color = LingGouColors.WarmTaupe, fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium)
        }
        Row(Modifier.weight(1f).horizontalScroll(hScroll)) {
            for (i in 0 until count) {
                val bg = if (i == selected) LingGouColors.ActivePillFill.copy(alpha = if (header) 0.72f else 0.46f) else LingGouColors.CardSolid
                Box(Modifier.width(colW).fillMaxHeight().background(bg).border(0.5.dp, if (i == selected) LingGouColors.EspressoInk.copy(alpha = 0.28f) else LingGouColors.HairlineInk)) {
                    cell(i)
                }
            }
        }
    }
}

@Composable
private fun TagBadge(text: String, fg: Color, bg: Color) {
    Text(text, color = fg, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(CircleShape).background(bg).padding(horizontal = 7.dp, vertical = 2.dp))
}

private val DEP_RULES: List<Pair<String, List<String>>> = listOf(
    "地图/定位" to listOf("地图", "定位", "导航", "路线", "轨迹", "坐标", "围栏", "高德", "百度地图", "腾讯地图", "lbs", "gps", "amap"),
    "多人同步" to listOf("多人", "协作", "联机", "实时同步", "实时聊天", "实时", "群组", "聊天", "私信", "弹幕", "房间", "对战", "共享", "社区", "广场", "排行", "好友", "websocket", "webrtc"),
    "外部接口" to listOf("接口", "第三方", "接入", "大模型", "ai对话", "ai生成", "ai总结", "ai分析", "ai推荐", "ai问答", "爬虫", "抓取", "天气", "支付", "微信登录", "oauth", "短信", "邮件", "翻译", "教务", "云同步", "云端", "api", "sdk", "llm"),
    "通知/定时" to listOf("通知", "提醒", "定时", "闹钟", "推送", "周期提醒", "计划任务", "后台", "保活", "cron", "workmanager"),
    "相机/扫码" to listOf("相机", "拍照", "扫码", "扫描", "二维码", "条形码", "ocr", "图像识别", "摄像头", "滤镜", "ar实景", "camera"),
    "音视频/语音" to listOf("语音", "录音", "音频", "视频", "剪辑", "配音", "转写", "白噪音", "播报", "asr", "tts"),
    "传感器/硬件" to listOf("蓝牙", "nfc", "传感器", "计步", "心率", "手环", "物联网", "硬件", "单片机", "iot"),
    "系统组件" to listOf("桌面小组件", "小组件", "悬浮窗", "无障碍", "锁屏", "widget")
)

private val DEMO_RULES: List<Pair<String, List<String>>> = listOf(
    "图表统计" to listOf("图表", "折线图", "柱状图", "饼图", "雷达图", "热力图", "曲线", "统计图", "报表", "趋势", "看板", "仪表盘", "周报", "月报", "复盘", "统计"),
    "过程回放" to listOf("回放", "时间轴", "轨迹回放", "历程", "回顾", "成长记录", "变化对比", "对比图", "时光"),
    "地图视图" to listOf("地图", "足迹", "热力分布", "路线图", "打卡地图", "轨迹", "点位", "导览"),
    "可视化" to listOf("可视化", "图谱", "关系图", "思维导图", "脑图", "日历视图", "进度环", "动效", "动画", "实时预览", "交互预览", "画布", "白板", "3d"),
    "拼图/卡片" to listOf("拼图", "海报", "长图", "分享卡", "卡片生成", "手账", "照片墙", "导出图片", "生成图片", "明信片", "徽章", "成就墙"),
    "多媒体交互" to listOf("拍照", "滤镜", "扫码", "语音", "播报", "录音", "视频", "ar实景", "图像识别")
)

private fun durationRank(tag: String): Int = when (tag.uppercase()) { "SPRINT_3D" -> 1; "COURSE_2W" -> 2; "CAPSTONE" -> 3; else -> 2 }
private fun joinLimit(items: List<String>, max: Int = 2): String = if (items.size <= max) items.joinToString("、") else "${items.take(max).joinToString("、")}等"

private fun matchRules(text: String, rules: List<Pair<String, List<String>>>): List<String> =
    rules.filter { (_, words) -> words.any { text.contains(it) } }.map { it.first }

private fun analyzeProposal(p: AiThemeProposalDto, result: CollisionResultContext): ProposalProfile {
    val features = p.highlights.map { it.trim() }.filter { it.isNotEmpty() }
    val sourceText = buildString {
        append(p.title).append(' ').append(p.subtitle).append(' ')
        features.forEach { append(it).append(' ') }
    }.lowercase()
    val pTag = p.durationTag.ifBlank { result.durationTag }
    val plat = p.platform.ifBlank { result.platform }
    return ProposalProfile(
        features = features,
        deps = matchRules(sourceText, DEP_RULES),
        demoTags = matchRules(sourceText, DEMO_RULES),
        durationRank = durationRank(pTag),
        platformMatches = result.platform.isBlank() || plat.equals(result.platform, ignoreCase = true)
    )
}

private fun durationFitText(p: AiThemeProposalDto, profile: ProposalProfile, target: String): String {
    val pTag = p.durationTag.ifBlank { target }
    val d = durationRank(pTag) - durationRank(target)
    return when {
        d > 0 -> "标为${durationLabel(pTag)}，高于当前${durationLabel(target)}，需裁减功能再推进"
        d < 0 -> "标为${durationLabel(pTag)}，体量相对较轻，实际进度仍取决于熟练度"
        profile.deps.size >= 2 -> "标为${durationLabel(target)}，含${joinLimit(profile.deps)}（${profile.deps.size}类依赖），排期偏紧，建议先做最小闭环"
        profile.deps.size == 1 -> "标为${durationLabel(target)}，含${profile.deps.first()}依赖，需预留接口或权限联调时间"
        profile.features.size >= 4 -> "标为${durationLabel(target)}，未见重型外部依赖，但功能较多（${profile.features.size}项），需控制范围"
        else -> "标为${durationLabel(target)}，以常规本地功能为主，范围相对收敛，仍需结合进度把控"
    }
}

private fun featuresText(p: AiThemeProposalDto, profile: ProposalProfile, fallbackPlatform: String): String {
    val plat = p.platform.ifBlank { fallbackPlatform }.ifBlank { "通用" }
    val depPart = if (profile.deps.isNotEmpty()) "依赖：${profile.deps.joinToString("、")}" else "依赖：常规本地能力为主"
    val featPart = if (profile.features.isNotEmpty()) profile.features.joinToString(" / ") else p.subtitle.trim().ifBlank { "基础核心流程" }
    return "$plat · $depPart\n功能：$featPart"
}

private fun difficultyText(p: AiThemeProposalDto, profile: ProposalProfile, fallbackPlatform: String): String {
    val plat = p.platform.ifBlank { fallbackPlatform }.ifBlank { "目标端" }
    return when {
        profile.deps.isNotEmpty() -> {
            val demoTail = if (profile.demoTags.isNotEmpty()) "；展示侧涉及${joinLimit(profile.demoTags)}" else ""
            "${plat}需处理${profile.deps.joinToString("、")}联调与边界状态$demoTail"
        }
        profile.demoTags.isNotEmpty() -> "${plat}重点在${profile.demoTags.joinToString("、")}的交互与展示细节"
        profile.features.isNotEmpty() -> "${plat}围绕「${profile.features.first()}」等${profile.features.size}项功能完成流程联动"
        else -> "${plat}基础核心流程搭建与数据状态维护"
    }
}

private fun riskText(p: AiThemeProposalDto): String =
    p.pitfalls.trim().ifEmpty { "未提供专项风险说明，建议结合具体功能核查范围与依赖" }

private fun localCompareText(index: Int, result: CollisionResultContext, profiles: List<ProposalProfile>): String {
    val list = result.proposals
    val p = list[index]
    val cur = profiles[index]
    if (list.size <= 1) {
        val depNote = if (cur.deps.isEmpty()) "未见重型外部依赖" else "含${joinLimit(cur.deps)}依赖"
        val demoNote = if (cur.demoTags.isEmpty()) "未见明显可演示特征" else "具备${joinLimit(cur.demoTags)}可演示特征"
        return "仅1个方案，不作横向对比。${depNote}；${demoNote}"
    }
    val minDep = profiles.minOf { it.deps.size }
    val maxDep = profiles.maxOf { it.deps.size }
    val maxDemo = profiles.maxOf { it.demoTags.size }
    val minDemo = profiles.minOf { it.demoTags.size }
    val targetRank = durationRank(result.durationTag)
    val notes = buildList {
        if (cur.deps.size == minDep && minDep < maxDep) {
            add(if (minDep == 0) "同组依赖最少（常规本地为主），落地门槛相对较低" else "同组依赖较少（含${joinLimit(cur.deps)}），集成负担相对更轻")
        } else if (cur.deps.size == maxDep && minDep < maxDep) {
            add("涉及${joinLimit(cur.deps)}（${cur.deps.size}类依赖），开发与联调投入相对更高")
        }
        if (cur.demoTags.size == maxDemo && maxDemo > minDemo) {
            add("可演示特征更丰富（${joinLimit(cur.demoTags)}），答辩展示更直观")
        } else if (cur.demoTags.isEmpty() && maxDemo > 0) {
            add("偏向实用流程，直观演示元素相对较少")
        }
        if (cur.durationRank == targetRank && profiles.any { it.durationRank != targetRank }) {
            add("工期标注与当前${durationLabel(result.durationTag)}一致")
        }
        if (isEmpty()) {
            val focus = cur.features.firstOrNull() ?: p.subtitle.trim().ifBlank { p.title.ifBlank { "核心流程" } }
            add("与同组在依赖数量和展示特征上接近，可按对「$focus」的熟悉度选择")
        }
    }
    return notes.take(2).joinToString("；")
}

private fun recommendProposal(
    result: CollisionResultContext,
    profiles: List<ProposalProfile>,
    pref: ComparePref
): CompareRec {
    val list = result.proposals
    if (list.size == 1) {
        val title = list[0].title.ifBlank { "未命名方案" }
        val cur = profiles[0]
        val depDesc = if (cur.deps.isEmpty()) "未见重型外部依赖" else "含${joinLimit(cur.deps)}依赖"
        val demoDesc = if (cur.demoTags.isEmpty()) "未见明显可演示特征" else "具备${joinLimit(cur.demoTags)}可演示特征"
        val reason = when (pref) {
            ComparePref.FAST -> "仅1个方案「$title」，无需对比：${depDesc}，建议结合实际进度控范围"
            ComparePref.SHOWCASE -> "仅1个方案「$title」，无需对比：${demoDesc}"
            ComparePref.BALANCED -> "仅1个方案「$title」，无需对比：${depDesc}；${demoDesc}"
        }
        return CompareRec(0, listOf(0), reason)
    }
    return when (pref) {
        ComparePref.FAST -> recommendFast(result, profiles)
        ComparePref.SHOWCASE -> recommendShowcase(list, profiles)
        ComparePref.BALANCED -> recommendBalanced(result, profiles)
    }
}

private fun recommendFast(result: CollisionResultContext, profiles: List<ProposalProfile>): CompareRec {
    val list = result.proposals
    val tRank = durationRank(result.durationTag)
    val keys = profiles.map { p ->
        Triple(
            if (p.durationRank > tRank) 1 else 0,
            p.deps.size,
            if (p.features.isNotEmpty()) p.features.size else Int.MAX_VALUE
        )
    }
    val keyCmp = compareBy<Triple<Int, Int, Int>>({ it.first }, { it.second }, { it.third })
    val minKey = keys.minWith(keyCmp)
    val best = keys.indices.filter { keys[it] == minKey }
    val idx = best.first()
    val b = profiles[idx]
    val title = list[idx].title.ifBlank { "未命名方案" }
    if (best.size > 1) {
        val tied = best.joinToString("、") { "方案${it + 1}" }
        val depNote = if (b.deps.isEmpty()) "均未见重型外部依赖" else "均涉及${b.deps.size}类依赖"
        val scopeNote = if (b.features.isNotEmpty()) "，功能项数均为${b.features.size}项" else ""
        return CompareRec(idx, best, "${tied}在省时落地并列（${depNote}${scopeNote}），暂选方案${idx + 1}，可按熟悉度自选")
    }
    val sameFitOthers = list.indices.filter { it != idx && keys[it].first == minKey.first }.map { profiles[it] }
    val sameDepOthers = sameFitOthers.filter { it.deps.size == b.deps.size }
    val reason = when {
        sameFitOthers.isEmpty() ->
            "偏向方案${idx + 1}「$title」：工期标注未超出${durationLabel(result.durationTag)}，范围相对更易控制"
        sameDepOthers.isEmpty() ->
            if (b.deps.isEmpty()) "偏向方案${idx + 1}「$title」：未识别出重型外部依赖，集成负担相对同组更轻"
            else "偏向方案${idx + 1}「$title」：外部/系统依赖相对更少（含${joinLimit(b.deps)}），联调成本更低"
        else -> {
            val depNote = if (b.deps.isEmpty()) "未见重型外部依赖" else "依赖较少（含${joinLimit(b.deps)}）"
            val scopePart = if (sameDepOthers.all { it.features.isEmpty() }) "列出了明确功能点（${b.features.size}项）" else "功能点相对更精简（${b.features.size}项）"
            "偏向方案${idx + 1}「$title」：${depNote}，且${scopePart}"
        }
    }
    return CompareRec(idx, best, reason)
}

private fun recommendShowcase(list: List<AiThemeProposalDto>, profiles: List<ProposalProfile>): CompareRec {
    val keys = profiles.map { p -> Pair(p.demoTags.size, p.features.size) }
    val keyCmp = compareBy<Pair<Int, Int>>({ it.first }, { it.second })
    val maxKey = keys.maxWith(keyCmp)
    val best = keys.indices.filter { keys[it] == maxKey }
    val idx = best.first()
    val b = profiles[idx]
    val title = list[idx].title.ifBlank { "未命名方案" }
    if (best.size > 1) {
        val tied = best.joinToString("、") { "方案${it + 1}" }
        val demoNote = if (b.demoTags.isEmpty()) "均未识别出明显可演示特征" else "各有${b.demoTags.size}类可演示特征"
        val featNote = if (b.features.isNotEmpty()) "，功能项数均为${b.features.size}项" else ""
        return CompareRec(idx, best, "${tied}在展示亮点并列（${demoNote}${featNote}），暂选方案${idx + 1}")
    }
    val sameDemoExists = list.indices.any { it != idx && profiles[it].demoTags.size == b.demoTags.size }
    val reason = when {
        !sameDemoExists -> {
            val demoPart = if (b.demoTags.size == 1) "具备${b.demoTags.first()}可演示特征" else "具备${joinLimit(b.demoTags)}（${b.demoTags.size}类可演示特征）"
            "偏向方案${idx + 1}「$title」：${demoPart}，现场展示更直观"
        }
        b.demoTags.isNotEmpty() ->
            "偏向方案${idx + 1}「$title」：具备${joinLimit(b.demoTags)}可演示特征，且列出功能点更多（${b.features.size}项）"
        else ->
            "偏向方案${idx + 1}「$title」：各方案均少见明显可视化演示特征，该方案列出功能点更多（${b.features.size}项）"
    }
    return CompareRec(idx, best, reason)
}

private fun recommendBalanced(result: CollisionResultContext, profiles: List<ProposalProfile>): CompareRec {
    val list = result.proposals
    val tRank = durationRank(result.durationTag)
    val hasPlatform = result.platform.isNotBlank()
    val keys = profiles.map { p ->
        val overTarget = if (p.durationRank > tRank) 1 else 0
        val platformPenalty = if (hasPlatform && !p.platformMatches) 1 else 0
        val demoGain = (if (p.demoTags.isNotEmpty()) 2 else 0) + p.demoTags.size
        val score = demoGain - p.deps.size * 2 - overTarget * 3 - platformPenalty
        Triple(score, -p.deps.size, p.demoTags.size)
    }
    val keyCmp = compareBy<Triple<Int, Int, Int>>({ it.first }, { it.second }, { it.third })
    val maxKey = keys.maxWith(keyCmp)
    val best = keys.indices.filter { keys[it] == maxKey }
    val idx = best.first()
    val b = profiles[idx]
    val title = list[idx].title.ifBlank { "未命名方案" }
    if (best.size > 1) {
        val tied = best.joinToString("、") { "方案${it + 1}" }
        val depNote = if (b.deps.isEmpty()) "无重型外部依赖" else "${b.deps.size}类依赖"
        val demoNote = if (b.demoTags.isEmpty()) "无明显可演示特征" else "${b.demoTags.size}类可演示特征"
        return CompareRec(idx, best, "${tied}在稳妥均衡并列（均为${depNote}、${demoNote}），暂选方案${idx + 1}")
    }
    val others = list.indices.filter { it != idx }.map { profiles[it] }
    val minOtherDep = others.minOf { it.deps.size }
    val maxOtherDemo = others.maxOf { it.demoTags.size }
    val sameTraitOthers = others.filter { it.deps.size == b.deps.size && it.demoTags.size == b.demoTags.size }
    val depDesc = if (b.deps.isEmpty()) "未见重型外部依赖" else "含${joinLimit(b.deps)}依赖"
    val demoDesc = if (b.demoTags.isEmpty()) "无明显可演示特征" else "具备${joinLimit(b.demoTags)}可演示特征"
    val summary = when {
        sameTraitOthers.isNotEmpty() && b.durationRank <= tRank && sameTraitOthers.any { it.durationRank > tRank } -> "工期标注未超目标，整体更稳妥"
        sameTraitOthers.isNotEmpty() && hasPlatform && b.platformMatches && sameTraitOthers.any { !it.platformMatches } -> "目标平台更贴合，整体更稳妥"
        b.deps.size < minOtherDep && b.demoTags.size >= maxOtherDemo && b.demoTags.isNotEmpty() -> "依赖更轻且保留展示点，整体较均衡"
        b.deps.size <= minOtherDep && b.demoTags.isNotEmpty() -> "在依赖负担与展示效果间更均衡"
        b.deps.size < minOtherDep -> "依赖负担相对更轻，整体更稳妥"
        else -> "展示点与依赖负担综合更均衡"
    }
    return CompareRec(idx, best, "偏向方案${idx + 1}「$title」：${depDesc}，${demoDesc}，${summary}")
}
