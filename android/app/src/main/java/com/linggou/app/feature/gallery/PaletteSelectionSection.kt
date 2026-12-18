package com.linggou.app.feature.gallery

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ColorLens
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.parseHexColor
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.ColorPaletteDto
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.PatchProjectRequest
import com.linggou.app.core.network.ProjectSummaryDto
import com.linggou.app.core.util.ColorExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PaletteSources = listOf(
    "全部" to null,
    "潮流色卡" to "UI_TREND",
    "王者荣耀海报" to "HOK_POSTER",
    "世界名画" to "MASTER_PAINTING",
    "我的取色" to "USER_UPLOAD",
)

@Composable
fun PaletteSelectionSection(
    repo: LingGouRepository,
    session: SessionState,
    searchQuery: String,
    refreshNonce: Int,
    onPreviewInLayout: (ColorPaletteDto) -> Unit,
    onRequireLogin: () -> Unit,
    onShowMessage: (String) -> Unit,
    headerContent: @Composable () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var selectedSourceIdx by remember { mutableIntStateOf(0) }
    var palettes by remember { mutableStateOf<List<ColorPaletteDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var projectPickerForPalette by remember { mutableStateOf<Pair<ColorPaletteDto, List<ProjectSummaryDto>>?>(null) }

    fun reload() {
        scope.launch {
            loading = true
            val src = PaletteSources[selectedSourceIdx].second
            val q = searchQuery.trim().ifBlank { null }
            repo.fetchPalettes(src, q)
                .onSuccess { palettes = it }
                .onFailure { onShowMessage(it.message ?: "加载配色库失败") }
            loading = false
        }
    }

    LaunchedEffect(selectedSourceIdx, searchQuery, session.baseUrl, session.offlineMode, refreshNonce) {
        reload()
    }

    fun applyPaletteToProject(project: ProjectSummaryDto, palette: ColorPaletteDto) {
        scope.launch {
            repo.patchProject(
                project.id,
                PatchProjectRequest(
                    palette = palette.colors.take(4),
                    paletteName = palette.name,
                ),
            ).onSuccess {
                repo.sessionStore.setActiveProjectId(project.id)
                onShowMessage("已将「${palette.name}」配色应用到「${project.name}」")
            }.onFailure {
                onShowMessage(it.message ?: "应用配色失败")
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
                    PaletteSources.forEachIndexed { idx, (label, _) ->
                        val selected = idx == selectedSourceIdx
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) LingGouColors.ActivePillFill else LingGouColors.ChipUnselectedBg)
                                .border(
                                    0.8.dp,
                                    if (selected) Color(0x45FFFFFF) else LingGouColors.HairlineInk,
                                    CircleShape,
                                )
                                .clickable { selectedSourceIdx = idx }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) Color.White else LingGouColors.WarmTaupe,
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
        } else if (palettes.isEmpty()) {
            item {
                PorcelainCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("暂无匹配配色", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "点击右上角「+」可从相册导入任意王者荣耀海报或画作自动提取配色。",
                            fontSize = 13.sp,
                            color = LingGouColors.WarmTaupe,
                        )
                    }
                }
            }
        } else {
            items(palettes, key = { it.id }) { palette ->
                PaletteMasterCard(
                    palette = palette,
                    imageUrl = repo.resolveAssetUrl(palette.coverImageUrl, session.baseUrl),
                    imageLoader = repo.imageLoader,
                    onCopyHex = { hex ->
                        clipboard.setText(AnnotatedString(hex))
                        onShowMessage("已复制色号 $hex")
                    },
                    onPreviewLayout = { onPreviewInLayout(palette) },
                    onApplyToProject = {
                        if (!session.isLoggedIn) {
                            onShowMessage("请先登录后将配色应用到项目")
                            onRequireLogin()
                        } else {
                            scope.launch {
                                repo.fetchProjects().onSuccess { list ->
                                    when {
                                        list.isEmpty() -> onShowMessage("暂无项目，请先去「项目」页新建")
                                        list.size == 1 -> applyPaletteToProject(list.first(), palette)
                                        else -> projectPickerForPalette = palette to list
                                    }
                                }.onFailure {
                                    onShowMessage(it.message ?: "获取项目失败")
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    projectPickerForPalette?.let { (palette, projects) ->
        AlertDialog(
            onDismissRequest = { projectPickerForPalette = null },
            title = { Text("应用「${palette.name}」到项目", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    projects.forEach { proj ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LingGouColors.AlmondTile)
                                .clickable {
                                    projectPickerForPalette = null
                                    applyPaletteToProject(proj, palette)
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(proj.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(proj.platform, fontSize = 11.sp, color = LingGouColors.WarmTaupe)
                            }
                            Text("应用", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { projectPickerForPalette = null }) {
                    Text("取消", color = LingGouColors.WarmTaupe)
                }
            },
        )
    }
}

@Composable
private fun PaletteMasterCard(
    palette: ColorPaletteDto,
    imageUrl: String,
    imageLoader: coil.ImageLoader,
    onCopyHex: (String) -> Unit,
    onPreviewLayout: () -> Unit,
    onApplyToProject: () -> Unit,
) {
    val badgeLabel = when (palette.sourceCategory) {
        "UI_TREND" -> "潮流色卡"
        "HOK_POSTER" -> "王者海报"
        "MASTER_PAINTING" -> "世界名画"
        else -> "我的取色"
    }

    PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(LingGouColors.AlmondTile),
            ) {
                AsyncImage(
                    model = imageUrl,
                    imageLoader = imageLoader,
                    contentDescription = palette.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xBF0E1013))
                        .border(0.6.dp, Color(0x33FFFFFF), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(badgeLabel, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xBF0E1013))
                        .border(0.6.dp, Color(0x33FFFFFF), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = palette.artistOrHero,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Proportional color ratio bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(CircleShape)
                    .border(0.5.dp, LingGouColors.HairlineInk, CircleShape),
            ) {
                palette.colors.take(4).forEachIndexed { idx, hex ->
                    val weight = (palette.ratios.getOrNull(idx) ?: 25).coerceAtLeast(8).toFloat()
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .height(14.dp)
                            .background(parseHexColor(hex)),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                palette.colors.take(4).forEach { hex ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(LingGouColors.AlmondTile)
                            .clickable { onCopyHex(hex) }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex))
                                .border(0.5.dp, LingGouColors.HairlineInk, CircleShape),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = hex,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                            color = LingGouColors.EspressoInk,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = palette.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = LingGouColors.EspressoInk,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = palette.subtitle,
                fontSize = 12.sp,
                color = LingGouColors.WarmTaupe,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(LingGouColors.AlmondTile)
                        .clickable(onClick = onPreviewLayout)
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "套入布局预览",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.EspressoInk,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(LingGouColors.PrimaryApricot)
                        .clickable(onClick = onApplyToProject)
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "应用到项目",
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
fun ImportPaletteDialog(
    uri: Uri,
    repo: LingGouRepository,
    onDismiss: () -> Unit,
    onSuccess: (ColorPaletteDto) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf("") }
    var artistOrHero by remember { mutableStateOf("") }
    var sourceCategory by remember { mutableStateOf("HOK_POSTER") }
    var extractedColors by remember { mutableStateOf(listOf("#F25A1C", "#FDF9F4", "#1A1512", "#F6EFE7")) }
    var extractedRatios by remember { mutableStateOf(listOf(40, 25, 20, 15)) }
    var extracting by remember { mutableStateOf(true) }
    var uploading by remember { mutableStateOf(false) }

    LaunchedEffect(uri) {
        extracting = true
        val res = withContext(Dispatchers.Default) {
            ColorExtractor.extract(context, uri)
        }
        extractedColors = res.colors
        extractedRatios = res.ratios
        extracting = false
    }

    AlertDialog(
        onDismissRequest = { if (!uploading) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = LingGouColors.SunsetApricot)
                Spacer(Modifier.width(8.dp))
                Text("海报/名画自动取色", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (extracting) "正在提取主色..." else "已自动提取 4 个主色：",
                    fontSize = 12.sp,
                    color = LingGouColors.WarmTaupe,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    extractedColors.forEach { hex ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(parseHexColor(hex))
                                    .border(0.5.dp, LingGouColors.HairlineInk, RoundedCornerShape(8.dp)),
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(hex, fontSize = 9.sp, color = LingGouColors.WarmTaupe)
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("配色名称") },
                    placeholder = { Text("如：海月 · 浮梦罗烟 / 莫奈日出") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = artistOrHero,
                    onValueChange = { artistOrHero = it },
                    label = { Text("角色或画家") },
                    placeholder = { Text("如：王者荣耀·海月 / 莫奈") },
                    singleLine = true,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "HOK_POSTER" to "王者海报",
                        "MASTER_PAINTING" to "名画",
                        "USER_UPLOAD" to "其他",
                    ).forEach { (code, label) ->
                        val sel = sourceCategory == code
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (sel) LingGouColors.ActivePillFill else LingGouColors.AlmondTile)
                                .border(0.8.dp, if (sel) Color(0x45FFFFFF) else LingGouColors.HairlineInk, CircleShape)
                                .clickable { sourceCategory = code }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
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
            }
        },
        confirmButton = {
            TextButton(
                enabled = !extracting && !uploading,
                onClick = {
                    scope.launch {
                        uploading = true
                        repo.uploadCustomPalette(
                            uri = uri,
                            name = title.ifBlank { "相册提取配色" },
                            subtitle = "相册图片端侧量化自动取色",
                            sourceCategory = sourceCategory,
                            artistOrHero = artistOrHero.ifBlank { "个人收藏" },
                            colors = extractedColors,
                            ratios = extractedRatios,
                        ).onSuccess {
                            onShowMessage("取色入库成功！")
                            onSuccess(it)
                        }.onFailure {
                            onShowMessage(it.message ?: "上传配色失败")
                        }
                        uploading = false
                    }
                },
            ) {
                Text(if (uploading) "保存中..." else "保存配色", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(enabled = !uploading, onClick = onDismiss) {
                Text("取消", color = LingGouColors.WarmTaupe)
            }
        },
    )
}
