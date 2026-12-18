package com.linggou.app.feature.gallery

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.LiquidGlassCircleButton
import com.linggou.app.core.designsystem.LiquidGlassPillButton
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.parseHexColor
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.PatchProjectRequest
import com.linggou.app.core.network.ProjectSummaryDto
import com.linggou.app.core.network.UiExampleDetailDto
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

@Composable
fun ExampleDetailScreen(
    exampleId: Int,
    repo: LingGouRepository,
    session: SessionState,
    hazeState: HazeState,
    onBack: () -> Unit,
    onRequireLogin: () -> Unit,
    onCollectedToProject: (Int) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var detail by remember { mutableStateOf<UiExampleDetailDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var analyzing by remember { mutableStateOf(false) }
    var projectPickerList by remember { mutableStateOf<List<ProjectSummaryDto>?>(null) }

    LaunchedEffect(exampleId) {
        loading = true
        repo.fetchExampleDetail(exampleId)
            .onSuccess { detail = it }
            .onFailure { onShowMessage(it.message ?: "加载详情失败") }
        loading = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = LingGouColors.SunsetApricot)
            }
        } else {
            val item = detail
            if (item != null) {
                val pagerState = rememberPagerState(pageCount = { item.screens.size.coerceAtLeast(1) })
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 74.dp,
                        bottom = 110.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                                    .height(270.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(LingGouColors.AlmondTile),
                            ) {
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier.fillMaxSize(),
                                ) { page ->
                                    val screen = item.screens.getOrNull(page)
                                    val rawUrl = screen?.imageUrl ?: item.coverImageUrl
                                    val mappedUrl = resolveDetailScreenImageUrl(
                                        rawUrl = rawUrl,
                                        pageIndex = page,
                                        sourceType = item.sourceType,
                                    )
                                    val imgUrl = repo.resolveAssetUrl(
                                        mappedUrl,
                                        session.baseUrl,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                if (mappedUrl != rawUrl) Color(0xFFF4F5F7) else Color.Transparent,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AsyncImage(
                                            model = imgUrl,
                                            imageLoader = repo.imageLoader,
                                            contentDescription = screen?.caption ?: item.title,
                                            contentScale = ContentScale.Fit,
                                            alignment = Alignment.Center,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }

                                // Caption + 1 / N indicator
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                                            ),
                                        )
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = item.screens.getOrNull(pagerState.currentPage)?.caption ?: item.title,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.25f))
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "${pagerState.currentPage + 1} / ${item.screens.size.coerceAtLeast(1)}",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                val idea = item.title.trim().take(32).dropLastWhile { it.isHighSurrogate() }
                                val saved = session.inspirations.firstOrNull { it.equals(idea, ignoreCase = true) }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.title,
                                        modifier = Modifier.weight(1f),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LingGouColors.EspressoInk,
                                    )
                                    TextButton(onClick = {
                                        scope.launch {
                                            if (saved != null) {
                                                repo.sessionStore.removeInspiration(saved)
                                                onShowMessage("已移出灵感篮")
                                            } else if (repo.sessionStore.addInspiration(idea)) {
                                                onShowMessage("已收集标题，去「选题」生成方案")
                                            } else {
                                                onShowMessage("灵感已存在或已满 8 项")
                                            }
                                        }
                                    }) {
                                        Text(if (saved == null) "加入灵感篮" else "移出灵感篮",
                                            color = LingGouColors.SunsetApricot)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MetaTagChip(item.techStack)
                                    val stars = "★".repeat(item.difficulty) + "☆".repeat((3 - item.difficulty).coerceAtLeast(0))
                                    MetaTagChip("难度 $stars")
                                }
                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    val palette = (item.aiBreakdown?.extractedPalette?.takeIf { it.isNotEmpty() } ?: item.palette).take(4)
                                    palette.forEach { hex ->
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(LingGouColors.AlmondTile)
                                                .clickable {
                                                    clipboard.setText(AnnotatedString(hex))
                                                    onShowMessage("已复制色号 $hex")
                                                }
                                                .padding(8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(26.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(parseHexColor(hex))
                                                    .border(0.5.dp, LingGouColors.HairlineInk, RoundedCornerShape(8.dp)),
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = hex,
                                                fontSize = 10.sp,
                                                color = LingGouColors.WarmTaupe,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(LingGouColors.CoralOrbStart, LingGouColors.CoralOrbEnd),
                                                    ),
                                                ),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "界面分析",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = LingGouColors.EspressoInk,
                                        )
                                    }

                                }

                                Spacer(Modifier.height(12.dp))

                                val bd = item.aiBreakdown
                                if (bd == null) {
                                    Text(
                                        text = "点击左下角「分析界面」，即可从当前设计图提取布局骨架、推荐组件库与课设精简建议。",
                                        fontSize = 13.sp,
                                        color = LingGouColors.WarmTaupe,
                                    )
                                } else {
                                    BreakdownLine("布局骨架", bd.layoutSkeleton)
                                    Spacer(Modifier.height(8.dp))
                                    BreakdownLine("推荐组件", bd.recommendedComponents.joinToString(" · "))
                                    Spacer(Modifier.height(8.dp))
                                    BreakdownLine("课设适配", bd.courseAdaptation)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top floating bar
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LiquidGlassCircleButton(
                hazeState = hazeState,
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                onClick = onBack,
            )
            LiquidGlassCircleButton(
                hazeState = hazeState,
                icon = Icons.Rounded.Share,
                contentDescription = "复制配色",
                onClick = {
                    val colors = detail?.palette?.joinToString(", ") ?: ""
                    if (colors.isNotBlank()) {
                        clipboard.setText(AnnotatedString(colors))
                        onShowMessage("已复制全套色号：$colors")
                    }
                },
            )
        }

        // Bottom floating action bar
        if (detail != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiquidGlassPillButton(
                    hazeState = hazeState,
                    text = if (analyzing) "分析中..." else "分析界面",
                    leadingIcon = Icons.Rounded.AutoAwesome,
                    height = 52.dp,
                    onClick = {
                        if (!session.isLoggedIn) {
                            onShowMessage("请先登录后调用 AI 辅助解析")
                            onRequireLogin()
                            return@LiquidGlassPillButton
                        }
                        if (!analyzing) {
                            scope.launch {
                                analyzing = true
                                repo.aiAnalyzeExample(exampleId)
                                    .onSuccess { res ->
                                        detail = detail?.copy(aiBreakdown = res.aiBreakdown)
                                        val modeTag = if (res.mode == "live") "界面分析完成" else "已使用本地分析结果"
                                        onShowMessage(modeTag)
                                    }
                                    .onFailure { onShowMessage(it.message ?: "解析失败") }
                                analyzing = false
                            }
                        }
                    },
                )

                ApricotPrimaryButton(
                    text = "添加到项目",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!session.isLoggedIn) {
                            onShowMessage("请先登录后收藏进项目设计参考")
                            onRequireLogin()
                            return@ApricotPrimaryButton
                        }
                        scope.launch {
                            repo.fetchProjects()
                                .onSuccess { list ->
                                    if (list.isEmpty()) {
                                        onShowMessage("暂无项目，请先在「项目」页新建一个项目")
                                    } else if (list.size == 1) {
                                        val targetId = list.first().id
                                        repo.addToMoodboard(targetId, exampleId)
                                            .onSuccess {
                                                repo.sessionStore.setActiveProjectId(targetId)
                                                onShowMessage("已收入「${list.first().name}」设计参考")
                                                onCollectedToProject(targetId)
                                            }
                                            .onFailure { onShowMessage(it.message ?: "添加失败") }
                                    } else {
                                        projectPickerList = list
                                    }
                                }
                                .onFailure { onShowMessage(it.message ?: "获取项目列表失败") }
                        }
                    },
                )
            }
        }
    }

    projectPickerList?.let { projects ->
        AlertDialog(
            onDismissRequest = { projectPickerList = null },
            title = { Text("选择要收入的项目设计参考", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    projects.forEach { proj ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LingGouColors.AlmondTile)
                                .clickable {
                                    scope.launch {
                                        repo.addToMoodboard(proj.id, exampleId)
                                            .onSuccess {
                                                repo.sessionStore.setActiveProjectId(proj.id)
                                                projectPickerList = null
                                                onShowMessage("已收入「${proj.name}」设计参考")
                                                onCollectedToProject(proj.id)
                                            }
                                            .onFailure { onShowMessage(it.message ?: "添加失败") }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(proj.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    text = "${proj.platform} · 已收藏 ${proj.moodboardCount} 张",
                                    fontSize = 11.sp,
                                    color = LingGouColors.WarmTaupe,
                                )
                            }
                            Text("选择", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { projectPickerList = null }) {
                    Text("取消", color = LingGouColors.WarmTaupe)
                }
            },
        )
    }
}

@Composable
private fun MetaTagChip(text: String) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(LingGouColors.AlmondTile)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text = text, fontSize = 11.sp, color = LingGouColors.WarmTaupe, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun BreakdownLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "• $label：",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = LingGouColors.EspressoInk,
        )
        Text(
            text = value,
            fontSize = 13.sp,
            color = LingGouColors.WarmTaupe,
        )
    }
}
