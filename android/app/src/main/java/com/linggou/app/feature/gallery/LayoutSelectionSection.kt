package com.linggou.app.feature.gallery

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.parseHexColor
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.LayoutTemplateDto
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.PatchProjectRequest
import com.linggou.app.core.network.ProjectSummaryDto
import kotlinx.coroutines.launch

private val LayoutPlatforms = listOf(
    "全部" to null,
    "Android" to "ANDROID",
    "Web" to "WEB",
    "Java" to "JAVA",
)

@Composable
fun LayoutSelectionSection(
    repo: LingGouRepository,
    session: SessionState,
    previewPaletteColors: List<String>,
    previewPaletteName: String,
    onRequireLogin: () -> Unit,
    onShowMessage: (String) -> Unit,
    headerContent: @Composable () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var selectedPlatformIdx by remember { mutableIntStateOf(0) }
    var layouts by remember { mutableStateOf<List<LayoutTemplateDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var projectPickerForLayout by remember { mutableStateOf<Pair<LayoutTemplateDto, List<ProjectSummaryDto>>?>(null) }

    LaunchedEffect(selectedPlatformIdx, session.baseUrl, session.offlineMode) {
        loading = true
        val plat = LayoutPlatforms[selectedPlatformIdx].second
        repo.fetchLayouts(plat)
            .onSuccess { layouts = it }
            .onFailure { onShowMessage(it.message ?: "加载布局模板失败") }
        loading = false
    }

    fun applyLayoutToProject(project: ProjectSummaryDto, layout: LayoutTemplateDto) {
        scope.launch {
            repo.patchProject(
                project.id,
                PatchProjectRequest(layoutTemplateId = layout.id),
            ).onSuccess {
                repo.sessionStore.setActiveProjectId(project.id)
                onShowMessage("已将「${layout.name}」设为「${project.name}」布局模板")
            }.onFailure {
                onShowMessage(it.message ?: "应用布局失败")
            }
        }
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
        item {
            Column {
                headerContent()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LayoutPlatforms.forEachIndexed { idx, (label, _) ->
                        val selected = idx == selectedPlatformIdx
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) LingGouColors.ActivePillFill else LingGouColors.ChipUnselectedBg)
                                .border(
                                    0.8.dp,
                                    if (selected) Color(0x45FFFFFF) else LingGouColors.HairlineInk,
                                    CircleShape,
                                )
                                .clickable { selectedPlatformIdx = idx }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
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
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LingGouColors.AlmondTile)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "实时预览配色：$previewPaletteName",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.EspressoInk,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        previewPaletteColors.take(4).forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(hex))
                                    .border(0.5.dp, LingGouColors.HairlineInk, CircleShape),
                            )
                        }
                    }
                }
            }
        }

        if (loading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = LingGouColors.SunsetApricot)
                }
            }
        } else {
            items(layouts, key = { it.id }) { layout ->
                LayoutTemplateCard(
                    layout = layout,
                    paletteColors = previewPaletteColors,
                    onSelectLayout = {
                        if (!session.isLoggedIn) {
                            onShowMessage("请先登录后选定项目布局")
                            onRequireLogin()
                        } else {
                            scope.launch {
                                repo.fetchProjects().onSuccess { list ->
                                    when {
                                        list.isEmpty() -> onShowMessage("暂无项目，请先去「项目」页新建")
                                        list.size == 1 -> applyLayoutToProject(list.first(), layout)
                                        else -> projectPickerForLayout = layout to list
                                    }
                                }.onFailure { onShowMessage(it.message ?: "获取项目失败") }
                            }
                        }
                    },
                )
            }
        }
    }

    projectPickerForLayout?.let { (layout, projects) ->
        AlertDialog(
            onDismissRequest = { projectPickerForLayout = null },
            title = { Text("为项目选定「${layout.name}」", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    projects.forEach { proj ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LingGouColors.AlmondTile)
                                .clickable {
                                    projectPickerForLayout = null
                                    applyLayoutToProject(proj, layout)
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(proj.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(proj.platform, fontSize = 11.sp, color = LingGouColors.WarmTaupe)
                            }
                            Text("选定", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { projectPickerForLayout = null }) {
                    Text("取消", color = LingGouColors.WarmTaupe)
                }
            },
        )
    }
}

@Composable
private fun LayoutTemplateCard(
    layout: LayoutTemplateDto,
    paletteColors: List<String>,
    onSelectLayout: () -> Unit,
) {
    val accent = parseHexColor(paletteColors.getOrNull(0) ?: "#F25A1C")
    val secondary = parseHexColor(paletteColors.getOrNull(1) ?: "#FDF9F4")
    val ink = parseHexColor(paletteColors.getOrNull(2) ?: "#1A1512")
    val surfaceTile = parseHexColor(paletteColors.getOrNull(3) ?: "#F6EFE7")

    PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(surfaceTile.copy(alpha = 0.72f))
                    .border(0.75.dp, LingGouColors.HairlineInk, RoundedCornerShape(16.dp))
                    .padding(12.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawWireframe(
                        structureCode = layout.structureCode,
                        accent = accent,
                        secondary = secondary,
                        ink = ink,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = layout.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = LingGouColors.EspressoInk,
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LingGouColors.ApricotWash)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = layout.platform,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.SunsetApricot,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(text = layout.summary, fontSize = 12.sp, color = LingGouColors.WarmTaupe)
            Spacer(Modifier.height(4.dp))
            Text(text = "适用场景：${layout.bestFor}", fontSize = 11.sp, color = LingGouColors.MutedTaupe)

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                layout.recommendedComponents.forEach { comp ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(LingGouColors.AlmondTile)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(comp, fontSize = 10.sp, color = LingGouColors.EspressoInk)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(LingGouColors.PrimaryApricot)
                    .clickable(onClick = onSelectLayout)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "选为当前项目布局",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LingGouColors.OnPrimaryInk,
                )
            }
        }
    }
}

private fun DrawScope.drawWireframe(
    structureCode: String,
    accent: Color,
    secondary: Color,
    ink: Color,
) {
    val w = size.width
    val h = size.height
    val whiteCard = Color.White.copy(alpha = 0.94f)
    val muted = ink.copy(alpha = 0.14f)
    val r = CornerRadius(18f, 18f)

    when (structureCode) {
        "BENTO_GRID" -> {
            drawRoundRect(whiteCard, Offset.Zero, Size(w * 0.62f, h * 0.44f), r)
            drawRoundRect(accent, Offset(14f, 14f), Size(w * 0.24f, 14f), CornerRadius(7f, 7f))
            drawRoundRect(whiteCard, Offset(w * 0.65f, 0f), Size(w * 0.35f, h * 0.44f), r)
            drawRoundRect(secondary.copy(alpha = 0.85f), Offset(w * 0.68f, 16f), Size(w * 0.29f, h * 0.26f), CornerRadius(12f, 12f))
            drawRoundRect(whiteCard, Offset(0f, h * 0.50f), Size(w * 0.31f, h * 0.50f), r)
            drawRoundRect(whiteCard, Offset(w * 0.34f, h * 0.50f), Size(w * 0.31f, h * 0.50f), r)
            drawRoundRect(ink, Offset(w * 0.68f, h * 0.50f), Size(w * 0.32f, h * 0.50f), r)
            drawRoundRect(accent, Offset(w * 0.72f, h * 0.64f), Size(w * 0.22f, 14f), CornerRadius(7f, 7f))
        }
        "MASONRY_2COL" -> {
            drawRoundRect(ink, Offset(0f, 0f), Size(w * 0.22f, 18f), CornerRadius(9f, 9f))
            drawRoundRect(whiteCard, Offset(w * 0.25f, 0f), Size(w * 0.22f, 18f), CornerRadius(9f, 9f))
            drawRoundRect(whiteCard, Offset(0f, 28f), Size(w * 0.48f, h * 0.54f), r)
            drawRoundRect(accent.copy(alpha = 0.85f), Offset(10f, 38f), Size(w * 0.48f - 20f, h * 0.34f), CornerRadius(12f, 12f))
            drawRoundRect(whiteCard, Offset(w * 0.52f, 28f), Size(w * 0.48f, h * 0.36f), r)
            drawRoundRect(secondary, Offset(w * 0.52f + 10f, 38f), Size(w * 0.48f - 20f, h * 0.20f), CornerRadius(12f, 12f))
            drawRoundRect(whiteCard, Offset(w * 0.52f, 28f + h * 0.40f), Size(w * 0.48f, h * 0.44f), r)
        }
        "LIQUID_4TAB" -> {
            drawRoundRect(whiteCard, Offset(0f, 0f), Size(w, h * 0.34f), r)
            drawRoundRect(whiteCard, Offset(0f, h * 0.40f), Size(w, h * 0.34f), r)
            drawRoundRect(ink.copy(alpha = 0.88f), Offset(w * 0.08f, h * 0.78f), Size(w * 0.84f, h * 0.22f), CornerRadius(30f, 30f))
            drawCircle(accent, radius = 10f, center = Offset(w * 0.22f, h * 0.89f))
            drawCircle(Color.White.copy(alpha = 0.6f), radius = 7f, center = Offset(w * 0.41f, h * 0.89f))
            drawCircle(Color.White.copy(alpha = 0.6f), radius = 7f, center = Offset(w * 0.59f, h * 0.89f))
            drawCircle(Color.White.copy(alpha = 0.6f), radius = 7f, center = Offset(w * 0.78f, h * 0.89f))
        }
        "DETAIL_PAGER_CTA" -> {
            drawRoundRect(whiteCard, Offset(0f, 0f), Size(w, h * 0.52f), r)
            drawRoundRect(secondary.copy(alpha = 0.85f), Offset(14f, 12f), Size(w - 28f, h * 0.38f), CornerRadius(12f, 12f))
            drawRoundRect(whiteCard, Offset(0f, h * 0.57f), Size(w, h * 0.18f), r)
            drawRoundRect(whiteCard, Offset(0f, h * 0.80f), Size(w * 0.32f, h * 0.20f), CornerRadius(24f, 24f))
            drawRoundRect(accent, Offset(w * 0.36f, h * 0.80f), Size(w * 0.64f, h * 0.20f), CornerRadius(24f, 24f))
        }
        "SIDEBAR_DASHBOARD" -> {
            drawRoundRect(ink, Offset(0f, 0f), Size(w * 0.22f, h), r)
            drawRoundRect(accent, Offset(12f, 16f), Size(w * 0.16f, 16f), CornerRadius(8f, 8f))
            drawRoundRect(whiteCard, Offset(w * 0.25f, 0f), Size(w * 0.23f, h * 0.28f), r)
            drawRoundRect(whiteCard, Offset(w * 0.51f, 0f), Size(w * 0.23f, h * 0.28f), r)
            drawRoundRect(whiteCard, Offset(w * 0.77f, 0f), Size(w * 0.23f, h * 0.28f), r)
            drawRoundRect(whiteCard, Offset(w * 0.25f, h * 0.34f), Size(w * 0.75f, h * 0.66f), r)
            drawRoundRect(accent.copy(alpha = 0.28f), Offset(w * 0.30f, h * 0.52f), Size(w * 0.64f, h * 0.34f), CornerRadius(10f, 10f))
        }
        "CENTER_FLASHCARD" -> {
            drawRoundRect(muted, Offset(w * 0.30f, 0f), Size(w * 0.40f, 14f), CornerRadius(7f, 7f))
            drawRoundRect(whiteCard, Offset(w * 0.16f, 24f), Size(w * 0.68f, h * 0.56f), r)
            drawRoundRect(accent, Offset(w * 0.24f, 40f), Size(w * 0.20f, 14f), CornerRadius(7f, 7f))
            drawRoundRect(muted, Offset(w * 0.24f, 68f), Size(w * 0.52f, 12f), CornerRadius(6f, 6f))
            drawRoundRect(whiteCard, Offset(w * 0.16f, h * 0.84f), Size(w * 0.20f, h * 0.16f), CornerRadius(20f, 20f))
            drawRoundRect(whiteCard, Offset(w * 0.40f, h * 0.84f), Size(w * 0.20f, h * 0.16f), CornerRadius(20f, 20f))
            drawRoundRect(accent, Offset(w * 0.64f, h * 0.84f), Size(w * 0.20f, h * 0.16f), CornerRadius(20f, 20f))
        }
        "DESKTOP_3PANE" -> {
            drawRoundRect(ink, Offset(0f, 0f), Size(w * 0.20f, h), r)
            drawRoundRect(whiteCard, Offset(w * 0.23f, 0f), Size(w * 0.28f, h), r)
            drawRoundRect(accent.copy(alpha = 0.2f), Offset(w * 0.25f, 14f), Size(w * 0.24f, 24f), CornerRadius(8f, 8f))
            drawRoundRect(whiteCard, Offset(w * 0.54f, 0f), Size(w * 0.46f, h), r)
            drawRoundRect(muted, Offset(w * 0.58f, 18f), Size(w * 0.36f, 14f), CornerRadius(6f, 6f))
            drawRoundRect(ink.copy(alpha = 0.9f), Offset(w * 0.58f, 44f), Size(w * 0.38f, h * 0.54f), CornerRadius(12f, 12f))
        }
        "TIMELINE_STACK" -> {
            val railX = w * 0.11f
            drawRoundRect(muted, Offset(railX - 2f, 8f), Size(4f, h - 16f), CornerRadius(2f, 2f))
            drawCircle(accent, radius = 9f, center = Offset(railX, h * 0.18f))
            drawCircle(secondary, radius = 7f, center = Offset(railX, h * 0.52f))
            drawCircle(ink.copy(alpha = 0.5f), radius = 7f, center = Offset(railX, h * 0.84f))
            drawRoundRect(whiteCard, Offset(w * 0.20f, 0f), Size(w * 0.80f, h * 0.32f), r)
            drawRoundRect(accent, Offset(w * 0.24f, 12f), Size(w * 0.24f, 12f), CornerRadius(6f, 6f))
            drawRoundRect(whiteCard, Offset(w * 0.20f, h * 0.37f), Size(w * 0.80f, h * 0.28f), r)
            drawRoundRect(muted, Offset(w * 0.24f, h * 0.46f), Size(w * 0.44f, 10f), CornerRadius(5f, 5f))
            drawRoundRect(whiteCard.copy(alpha = 0.78f), Offset(w * 0.20f, h * 0.70f), Size(w * 0.80f, h * 0.30f), r)
        }
        "GLASS_HERO_HUB" -> {
            drawRoundRect(ink.copy(alpha = 0.82f), Offset.Zero, Size(w, h), r)
            drawCircle(accent.copy(alpha = 0.55f), radius = h * 0.36f, center = Offset(w * 0.78f, h * 0.28f))
            drawRoundRect(Color.White.copy(alpha = 0.20f), Offset(14f, 14f), Size(w * 0.56f, h * 0.56f), r)
            drawCircle(accent, radius = 22f, center = Offset(w * 0.28f, h * 0.40f))
            drawRoundRect(Color.White.copy(alpha = 0.24f), Offset(w * 0.62f, 14f), Size(w * 0.34f, h * 0.26f), CornerRadius(14f, 14f))
            drawRoundRect(Color.White.copy(alpha = 0.18f), Offset(w * 0.62f, h * 0.44f), Size(w * 0.34f, h * 0.26f), CornerRadius(14f, 14f))
            drawRoundRect(Color.White.copy(alpha = 0.26f), Offset(14f, h * 0.76f), Size(w - 28f, h * 0.18f), CornerRadius(24f, 24f))
        }
        "COMPARE_MATRIX" -> {
            drawRoundRect(ink, Offset(w * 0.18f, 0f), Size(w * 0.28f, 18f), CornerRadius(9f, 9f))
            drawRoundRect(accent, Offset(w * 0.54f, 0f), Size(w * 0.28f, 18f), CornerRadius(9f, 9f))
            drawRoundRect(whiteCard, Offset(0f, 26f), Size(w * 0.47f, h - 26f), r)
            drawRoundRect(whiteCard, Offset(w * 0.53f, 26f), Size(w * 0.47f, h - 26f), r)
            drawRoundRect(accent.copy(alpha = 0.85f), Offset(w * 0.50f - 2f, 22f), Size(4f, h - 18f), CornerRadius(2f, 2f))
            drawCircle(accent, radius = 10f, center = Offset(w * 0.50f, h * 0.58f))
            drawRoundRect(secondary, Offset(12f, 40f), Size(w * 0.47f - 24f, h * 0.34f), CornerRadius(10f, 10f))
            drawRoundRect(accent.copy(alpha = 0.25f), Offset(w * 0.53f + 12f, 40f), Size(w * 0.47f - 24f, h * 0.34f), CornerRadius(10f, 10f))
        }
        "AI_COPILOT_WORKSPACE" -> {
            drawRoundRect(ink, Offset(0f, 0f), Size(w * 0.11f, h), r)
            drawRoundRect(whiteCard, Offset(w * 0.14f, 0f), Size(w * 0.54f, h * 0.30f), r)
            drawRoundRect(whiteCard, Offset(w * 0.14f, h * 0.36f), Size(w * 0.54f, h * 0.64f), r)
            drawRoundRect(accent.copy(alpha = 0.28f), Offset(w * 0.18f, h * 0.50f), Size(w * 0.46f, h * 0.36f), CornerRadius(10f, 10f))
            drawRoundRect(ink.copy(alpha = 0.90f), Offset(w * 0.71f, 0f), Size(w * 0.29f, h), r)
            drawCircle(accent, radius = 13f, center = Offset(w * 0.855f, h * 0.24f))
            drawRoundRect(Color.White.copy(alpha = 0.18f), Offset(w * 0.75f, h * 0.44f), Size(w * 0.21f, h * 0.26f), CornerRadius(10f, 10f))
            drawRoundRect(accent, Offset(w * 0.75f, h * 0.78f), Size(w * 0.21f, h * 0.14f), CornerRadius(12f, 12f))
        }
        "EDITORIAL_MAGAZINE" -> {
            drawRoundRect(whiteCard, Offset(0f, 0f), Size(w * 0.58f, h * 0.64f), r)
            drawRoundRect(accent.copy(alpha = 0.85f), Offset(12f, 12f), Size(w * 0.58f - 24f, h * 0.38f), CornerRadius(12f, 12f))
            drawRoundRect(whiteCard, Offset(w * 0.62f, 0f), Size(w * 0.38f, h * 0.30f), r)
            drawRoundRect(ink, Offset(w * 0.62f, h * 0.34f), Size(w * 0.38f, h * 0.30f), r)
            drawRoundRect(whiteCard, Offset(0f, h * 0.70f), Size(w * 0.31f, h * 0.30f), r)
            drawRoundRect(whiteCard, Offset(w * 0.345f, h * 0.70f), Size(w * 0.31f, h * 0.30f), r)
            drawRoundRect(whiteCard, Offset(w * 0.69f, h * 0.70f), Size(w * 0.31f, h * 0.30f), r)
        }
        "COMMAND_DOCK_STUDIO" -> {
            drawRoundRect(ink, Offset(w * 0.16f, 0f), Size(w * 0.68f, h * 0.20f), CornerRadius(20f, 20f))
            drawRoundRect(accent, Offset(w * 0.20f, h * 0.06f), Size(w * 0.16f, h * 0.08f), CornerRadius(6f, 6f))
            drawRoundRect(whiteCard, Offset(0f, h * 0.26f), Size(w * 0.48f, h * 0.50f), r)
            drawRoundRect(whiteCard, Offset(w * 0.52f, h * 0.26f), Size(w * 0.48f, h * 0.50f), r)
            drawRoundRect(ink.copy(alpha = 0.88f), Offset(w * 0.22f, h * 0.82f), Size(w * 0.56f, h * 0.18f), CornerRadius(24f, 24f))
            drawCircle(accent, radius = 8f, center = Offset(w * 0.38f, h * 0.91f))
            drawCircle(Color.White.copy(alpha = 0.65f), radius = 6f, center = Offset(w * 0.50f, h * 0.91f))
            drawCircle(Color.White.copy(alpha = 0.65f), radius = 6f, center = Offset(w * 0.62f, h * 0.91f))
        }
        else -> { // SPLIT_API_STUDIO
            drawRoundRect(whiteCard, Offset(0f, 0f), Size(w, h * 0.20f), r)
            drawRoundRect(accent, Offset(w * 0.80f, 6f), Size(w * 0.17f, h * 0.20f - 12f), CornerRadius(10f, 10f))
            drawRoundRect(whiteCard, Offset(0f, h * 0.26f), Size(w * 0.48f, h * 0.74f), r)
            drawRoundRect(ink, Offset(w * 0.52f, h * 0.26f), Size(w * 0.48f, h * 0.74f), r)
            drawRoundRect(accent, Offset(w * 0.57f, h * 0.40f), Size(w * 0.24f, 10f), CornerRadius(5f, 5f))
        }
    }
}
