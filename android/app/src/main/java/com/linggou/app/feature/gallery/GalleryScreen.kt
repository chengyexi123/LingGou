package com.linggou.app.feature.gallery

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.LiquidGlassCircleButton
import com.linggou.app.core.designsystem.LiquidGlassSegmentedBar
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.StringersMotion
import com.linggou.app.core.designsystem.parseHexColor
import com.linggou.app.core.designsystem.rememberReducedMotion
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.UiExampleDto
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val InspirationModes = listOf("界面案例", "配色库", "布局模板")

private val PlatformTabs = listOf(
    "全部" to null,
    "Android" to "ANDROID",
    "Web" to "WEB",
    "Java" to "JAVA",
)

private val CategoryChips = listOf(
    "全部页面" to null,
    "数据看板" to "DASHBOARD",
    "移动端首页" to "MOBILE_HOME",
    "登录页" to "LOGIN",
    "极简桌面" to "DESKTOP",
    "整套界面" to "FULL_KIT",
)

@Composable
fun GalleryScreen(
    repo: LingGouRepository,
    session: SessionState,
    hazeState: HazeState,
    onOpenDetail: (Int) -> Unit,
    onRequireLogin: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var activeModeIdx by remember { mutableIntStateOf(0) } // 0: 界面案例, 1: 配色库, 2: 布局模板
    var selectedPlatformIdx by remember { mutableIntStateOf(0) }
    var selectedCategoryIdx by remember { mutableIntStateOf(0) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<UiExampleDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var uiExamplesRequestJob by remember { mutableStateOf<Job?>(null) }
    var uiExamplesRequestId by remember { mutableIntStateOf(0) }
    var uiReloadNonce by remember { mutableIntStateOf(0) }

    // Shared palette preview state between "配色库" and "布局模板"
    var previewPaletteColors by remember {
        mutableStateOf(listOf("#C84B24", "#1F6E7A", "#E5B567", "#F7F1E5"))
    }
    var previewPaletteName by remember { mutableStateOf("貂蝉 · 遇见胡旋") }
    var paletteRefreshNonce by remember { mutableIntStateOf(0) }

    // Upload dialogs
    var pendingUiUploadUri by remember { mutableStateOf<Uri?>(null) }
    var pendingPaletteUri by remember { mutableStateOf<Uri?>(null) }
    var uploadTitle by remember { mutableStateOf("") }
    var uploadPlatform by remember { mutableStateOf("ANDROID") }
    var uploadTech by remember { mutableStateOf("Android · Compose") }
    var uploading by remember { mutableStateOf(false) }

    val uiImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) pendingUiUploadUri = uri
    }

    val paletteImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) pendingPaletteUri = uri
    }

    fun reloadUiExamples() {
        uiExamplesRequestJob?.cancel()
        val requestId = ++uiExamplesRequestId
        loading = true
        errorMsg = null
        val platform = PlatformTabs[selectedPlatformIdx].second
        val category = CategoryChips[selectedCategoryIdx].second
        val q = searchQuery.trim().ifBlank { null }
        uiExamplesRequestJob = scope.launch {
            val result = repo.fetchGallery(platform, category, q)
            if (requestId != uiExamplesRequestId) return@launch
            result.fold(
                onSuccess = { items = it },
                onFailure = { error ->
                    if (error !is CancellationException) errorMsg = error.message
                },
            )
            loading = false
        }
    }

    fun switchMode(index: Int) {
        if (index == activeModeIdx) return
        searchVisible = false
        searchQuery = ""
        activeModeIdx = index
        if (index == 0) reloadUiExamples()
    }

    LaunchedEffect(selectedPlatformIdx, selectedCategoryIdx, uiReloadNonce, session.baseUrl, session.offlineMode) {
        reloadUiExamples()
    }

    val reducedMotion = rememberReducedMotion()

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = LingGouColors.EspressoInk)) { append("灵构 ") }
                        withStyle(SpanStyle(color = LingGouColors.WarmTaupe)) { append("灵感") }
                    },
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (activeModeIdx != 2) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassCircleButton(
                        hazeState = hazeState,
                        icon = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "搜索",
                        onClick = {
                            searchVisible = !searchVisible
                            if (!searchVisible && searchQuery.isNotBlank()) {
                                searchQuery = ""
                                if (activeModeIdx == 0) reloadUiExamples()
                            }
                        },
                    )
                    LiquidGlassCircleButton(
                        hazeState = hazeState,
                        icon = Icons.Rounded.Add,
                        contentDescription = when (activeModeIdx) {
                            1 -> "导入海报取色"
                            else -> "上传参考图"
                        },
                        onClick = {
                            if (!session.isLoggedIn) {
                                onShowMessage("请先在「我的」页面登录后再上传")
                                onRequireLogin()
                            } else if (activeModeIdx == 1) {
                                paletteImagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            } else {
                                uiImagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            }
                        },
                    )
                }
            }

            AnimatedVisibility(
                visible = searchVisible && activeModeIdx != 2,
                enter = expandVertically(StringersMotion.ContentSizeSpring) + fadeIn(StringersMotion.PageSlideSpringFloat),
                exit = shrinkVertically(StringersMotion.ContentSizeSpring) + fadeOut(StringersMotion.PageSlideSpringFloat),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = when (activeModeIdx) {
                                    1 -> "搜王者荣耀英雄或画家名，如 梵高"
                                    else -> "搜标题或技术栈，如 Compose"
                                },
                                fontSize = 13.sp,
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(18.dp),
                    )
                    TextButton(onClick = {
                        when (activeModeIdx) {
                            0 -> reloadUiExamples()
                            1 -> paletteRefreshNonce++
                        }
                    }) {
                        Text("搜索", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.Bold)
                    }
                }
            }

            LiquidGlassSegmentedBar(
                hazeState = hazeState,
                options = InspirationModes,
                selectedIndex = activeModeIdx,
                onSelect = { switchMode(it) },
            )
        }

        AnimatedContent(
            targetState = activeModeIdx,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            transitionSpec = {
                if (reducedMotion) {
                    ContentTransform(fadeIn(), fadeOut())
                } else {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(StringersMotion.PageSlideSpringIntOffset) { dir * (it * 0.25f).toInt() } +
                        fadeIn(StringersMotion.PageSlideSpringFloat))
                        .togetherWith(
                            slideOutHorizontally(StringersMotion.PageSlideSpringIntOffset) { -dir * (it * 0.16f).toInt() } +
                                fadeOut(StringersMotion.PageSlideSpringFloat),
                        )
                }
            },
            label = "inspirationModeSlide",
        ) { modeIdx ->
            when (modeIdx) {
                1 -> {
                    PaletteSelectionSection(
                        repo = repo,
                        session = session,
                        searchQuery = searchQuery,
                        refreshNonce = paletteRefreshNonce,
                        onPreviewInLayout = { palette ->
                            if (palette.colors.size >= 4) {
                                previewPaletteColors = palette.colors.take(4)
                            }
                            previewPaletteName = palette.name
                            switchMode(2)
                            onShowMessage("已套用「${palette.name}」配色预览布局")
                        },
                        onRequireLogin = onRequireLogin,
                        onShowMessage = onShowMessage,
                    )
                }

                2 -> {
                    LayoutSelectionSection(
                        repo = repo,
                        session = session,
                        previewPaletteColors = previewPaletteColors,
                        previewPaletteName = previewPaletteName,
                        onRequireLogin = onRequireLogin,
                        onShowMessage = onShowMessage,
                    )
                }


                else -> {
                    val presentations = remember(items) { presentGalleryExamples(items) }
                    val hasActiveFilters = selectedPlatformIdx != 0 ||
                        selectedCategoryIdx != 0 ||
                        searchQuery.isNotBlank()

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 112.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    PlatformTabs.forEachIndexed { idx, (label, _) ->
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
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CategoryChips.drop(1).forEachIndexed { offsetIdx, (label, _) ->
                                        val idx = offsetIdx + 1
                                        val selected = idx == selectedCategoryIdx
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (selected) LingGouColors.ApricotWash else LingGouColors.ChipUnselectedBg)
                                                .border(
                                                    width = 0.8.dp,
                                                    color = if (selected) Color(0x55FFFFFF) else LingGouColors.HairlineInk,
                                                    shape = CircleShape,
                                                )
                                                .clickable {
                                                    selectedCategoryIdx = if (selected) 0 else idx
                                                }
                                                .padding(horizontal = 13.dp, vertical = 6.dp),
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
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = LingGouColors.SunsetApricot)
                            }
                        }
                    } else if (errorMsg != null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            PorcelainCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text("暂未连接到后端服务", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = errorMsg ?: "",
                                        fontSize = 13.sp,
                                        color = LingGouColors.WarmTaupe,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = if (session.offlineMode) "请重试，或重新打开应用。" else "请检查服务地址，或改用本机模式。",
                                        fontSize = 12.sp,
                                        color = LingGouColors.MutedTaupe,
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        ApricotPrimaryButton(
                                            text = "重新连接",
                                            modifier = Modifier.weight(1f),
                                            onClick = { reloadUiExamples() },
                                        )
                                        if (!session.offlineMode) Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(52.dp)
                                                .clip(CircleShape)
                                                .background(LingGouColors.AlmondTile)
                                                .border(0.8.dp, LingGouColors.HairlineInk, CircleShape)
                                                .clickable {
                                                    scope.launch {
                                                        repo.sessionStore.setOfflineMode(true)
                                                        onShowMessage("已切换为本机模式")
                                                    }
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "本机模式",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LingGouColors.EspressoInk,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (presentations.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            PorcelainCard(
                                cornerRadius = 14.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = if (hasActiveFilters) "当前筛选下暂无匹配案例" else "暂无界面案例",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = LingGouColors.EspressoInk,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (hasActiveFilters) {
                                            "可以切换平台、页面分类或清除筛选查看全部案例。"
                                        } else {
                                            "点击右上角 + 可上传你的界面参考图。"
                                        },
                                        fontSize = 12.sp,
                                        color = LingGouColors.WarmTaupe,
                                    )
                                    if (hasActiveFilters) {
                                        Spacer(Modifier.height(14.dp))
                                        Box(
                                            modifier = Modifier
                                                .height(40.dp)
                                                .clip(CircleShape)
                                                .background(LingGouColors.ActivePillFill)
                                                .border(0.8.dp, LingGouColors.HairlineInk, CircleShape)
                                                .stringersTactilePress(pressedScale = 0.95f, onClick = {
                                                    selectedPlatformIdx = 0
                                                    selectedCategoryIdx = 0
                                                    searchQuery = ""
                                                    uiReloadNonce++
                                                })
                                                .padding(horizontal = 20.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "清除筛选",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LingGouColors.EspressoInk,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(presentations, key = { it.example.id }) { presentation ->
                            GalleryExampleCard(
                                presentation = presentation,
                                imageUrl = repo.resolveAssetUrl(presentation.coverImageUrl, session.baseUrl),
                                imageLoader = repo.imageLoader,
                                onClick = { onOpenDetail(presentation.example.id) },
                            )
                        }
                    }
                }
            }
        }
    }
    }

    if (pendingUiUploadUri != null) {
        AlertDialog(
            onDismissRequest = { if (!uploading) pendingUiUploadUri = null },
            title = { Text("上传 UI 参考截图", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = uploadTitle,
                        onValueChange = { uploadTitle = it },
                        label = { Text("案例名称") },
                        placeholder = { Text("如：极简校园二手主页") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = uploadTech,
                        onValueChange = { uploadTech = it },
                        label = { Text("推荐技术栈") },
                        singleLine = true,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("ANDROID", "WEB", "JAVA").forEach { p ->
                            val sel = uploadPlatform == p
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) LingGouColors.ActivePillFill else LingGouColors.AlmondTile)
                                    .border(0.8.dp, if (sel) Color(0x45FFFFFF) else LingGouColors.HairlineInk, CircleShape)
                                    .clickable { uploadPlatform = p }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = p,
                                    fontSize = 12.sp,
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
                    enabled = !uploading,
                    onClick = {
                        val uri = pendingUiUploadUri ?: return@TextButton
                        scope.launch {
                            uploading = true
                            repo.uploadGalleryImage(
                                uri = uri,
                                title = uploadTitle.ifBlank { "我的 UI 灵感截图" },
                                platform = uploadPlatform,
                                category = "MOBILE_HOME",
                                techStack = uploadTech.ifBlank { uploadPlatform },
                            ).onSuccess {
                                onShowMessage("上传成功，已加入 界面案例库！")
                                pendingUiUploadUri = null
                                uploadTitle = ""
                                reloadUiExamples()
                            }.onFailure {
                                onShowMessage(it.message ?: "上传失败")
                            }
                            uploading = false
                        }
                    },
                ) {
                    Text(if (uploading) "上传中..." else "确认上传", color = LingGouColors.SunsetApricot)
                }
            },
            dismissButton = {
                TextButton(enabled = !uploading, onClick = { pendingUiUploadUri = null }) {
                    Text("取消", color = LingGouColors.WarmTaupe)
                }
            },
        )
    }

    pendingPaletteUri?.let { uri ->
        ImportPaletteDialog(
            uri = uri,
            repo = repo,
            onDismiss = { pendingPaletteUri = null },
            onSuccess = { created ->
                pendingPaletteUri = null
                if (created.colors.size >= 4) {
                    previewPaletteColors = created.colors.take(4)
                    previewPaletteName = created.name
                }
                paletteRefreshNonce++
            },
            onShowMessage = onShowMessage,
        )
    }

}

@Composable
private fun GalleryExampleCard(
    presentation: GalleryCardPresentation,
    imageUrl: String,
    imageLoader: coil.ImageLoader,
    onClick: () -> Unit,
) {
    val paletteHexes = remember(presentation.example.palette) {
        presentation.example.palette
            .filter { it.isNotBlank() }
            .take(4)
    }
    PorcelainCard(
        cornerRadius = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .stringersTactilePress(pressedScale = 0.965f, onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(5.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(5f / 3f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(LingGouColors.AlmondTile),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = imageUrl,
                    imageLoader = imageLoader,
                    contentDescription = presentation.displayTitle,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 5.dp, end = 5.dp, top = 7.dp, bottom = 5.dp),
            ) {
                if (paletteHexes.isEmpty()) {
                    Text(
                        text = presentation.displayTitle,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = LingGouColors.EspressoInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isCompactWidth = maxWidth < 132.dp
                        val dotSize = if (maxWidth >= 148.dp) 11.dp else 10.dp
                        val step = when {
                            isCompactWidth -> 6.dp
                            maxWidth >= 148.dp -> 7.5.dp
                            else -> 6.5.dp
                        }
                        val rowGap = when {
                            isCompactWidth -> 3.dp
                            maxWidth >= 148.dp -> 6.dp
                            else -> 4.dp
                        }
                        val visibleHexes = if (isCompactWidth) paletteHexes.take(3) else paletteHexes

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(rowGap),
                        ) {
                            Text(
                                text = presentation.displayTitle,
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = LingGouColors.EspressoInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Box(contentAlignment = Alignment.CenterStart) {
                                visibleHexes.forEachIndexed { index, hex ->
                                    Box(
                                        modifier = Modifier
                                            .padding(start = step * index)
                                            .size(dotSize)
                                            .clip(CircleShape)
                                            .background(LingGouColors.CardSolid)
                                            .padding(1.dp)
                                            .clip(CircleShape)
                                            .background(parseHexColor(hex))
                                            .border(0.6.dp, LingGouColors.RimHighlightTop, CircleShape),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = presentation.displayTechStack,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Normal,
                    color = LingGouColors.WarmTaupe,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
