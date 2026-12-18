package com.linggou.app.feature.project

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Size
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.network.DynamicDraft
import com.linggou.app.core.network.DynamicPage
import com.linggou.app.core.network.ProjectDetailDto
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

/**
 * 手机端「AI 生成设计稿」主操作与生成前确认面板。
 * 未配置 AI 时只给出指向「我的」的提示，不会发起请求。
 */
@Composable
internal fun DynamicDraftEntrySection(
    modelLabel: String,
    disclosure: String,
    skillName: String,
    styleName: String,
    layoutName: String,
    palette: List<String>,
    isAiConfigured: Boolean,
    showUnconfiguredGuide: Boolean,
    showConsent: Boolean,
    loading: Boolean,
    enabled: Boolean,
    hasGeneratedDraft: Boolean,
    notice: String?,
    noticeIsError: Boolean,
    onPrimaryClick: () -> Unit,
    onConsentCancel: () -> Unit,
    onConsentConfirm: () -> Unit,
    onCancelLoading: () -> Unit,
    onDismissUnconfigured: () -> Unit,
    paletteName: String = "",
    skillRuleSummary: String = "",
    presetBadge: String = "",
    compact: Boolean = false,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
    ) {
        if (compact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                CompactTextAction(
                    label = if (hasGeneratedDraft) "重新生成 AI 设计稿" else "AI 生成设计稿",
                    enabled = enabled && !loading,
                    onClick = onPrimaryClick,
                )
            }
        } else {
            ApricotPrimaryButton(
                text = when {
                    loading -> "正在生成设计稿…"
                    hasGeneratedDraft -> "重新生成 AI 设计稿"
                    else -> "AI 生成设计稿"
                },
                leadingIcon = if (loading) null else Icons.Rounded.AutoAwesome,
                enabled = enabled && !loading,
                modifier = Modifier.fillMaxWidth(),
                onClick = onPrimaryClick,
            )
        }

        if (!isAiConfigured && showUnconfiguredGuide) {
            DynamicDraftUnconfiguredCard(onDismissUnconfigured = onDismissUnconfigured)
        }

        if (isAiConfigured && showConsent) {
            DynamicDraftConsentCard(
                modelLabel = modelLabel,
                disclosure = disclosure,
                skillName = skillName,
                skillRuleSummary = skillRuleSummary,
                styleName = styleName,
                presetBadge = presetBadge,
                layoutName = layoutName,
                paletteName = paletteName,
                palette = palette,
                enabled = enabled,
                onConsentCancel = onConsentCancel,
                onConsentConfirm = onConsentConfirm,
            )
        }

        if (loading) {
            PorcelainCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = LingGouColors.JadeSignal,
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = "正在请求 $modelLabel 生成专属设计稿…",
                        color = LingGouColors.EspressoInk,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f),
                    )
                    CompactTextAction(
                        label = "取消",
                        enabled = true,
                        onClick = onCancelLoading,
                    )
                }
            }
        }

        if (!notice.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (noticeIsError) VisualErrorBg else LingGouColors.AlmondTile,
                    )
                    .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = notice,
                    color = if (noticeIsError) VisualErrorText else LingGouColors.EspressoInk,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}

@Composable
private fun DynamicDraftUnconfiguredCard(onDismissUnconfigured: () -> Unit) {
    PorcelainCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceBadge(label = "本地来源", isLiveAi = false)
                Spacer(Modifier.weight(1f))
                CompactTextAction(
                    label = "收起",
                    enabled = true,
                    onClick = onDismissUnconfigured,
                )
            }
            Text(
                text = "暂未配置 AI 接口。请前往「$AI_SETTINGS_ENTRY_PATH」配置模型后再生成；当前本地风格示意仍可使用。",
                color = LingGouColors.WarmTaupe,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun DynamicDraftConsentCard(
    modelLabel: String,
    disclosure: String,
    skillName: String,
    skillRuleSummary: String,
    styleName: String,
    presetBadge: String,
    layoutName: String,
    paletteName: String,
    palette: List<String>,
    enabled: Boolean,
    onConsentCancel: () -> Unit,
    onConsentConfirm: () -> Unit,
) {
    val safeLayout = layoutName.trim().ifBlank { DYNAMIC_DRAFT_LAYOUT_AI_ARRANGED }
    val safePreset = styleName.trim().ifBlank { "沿用原方案" }
    val presetValue = if (presetBadge.isBlank()) safePreset else "$safePreset（${presetBadge.trim()}）"
    val fallbackPaletteText = dynamicDraftPaletteFallbackText(
        presetName = if (safePreset == "沿用原方案") null else safePreset,
    )
    PorcelainCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "确认生成 AI 设计稿",
                color = LingGouColors.EspressoInk,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            DesignTraitRow("模型", modelLabel)
            DesignTraitRow("实际 Skill", skillName.ifBlank { "默认规范" })
            if (skillRuleSummary.isNotBlank()) {
                DesignTraitRow("Skill 规则", skillRuleSummary)
            }
            DesignTraitRow("布局", safeLayout)
            DesignTraitRow("视觉预设", presetValue)
            DynamicDraftPaletteRow(
                paletteName = paletteName,
                palette = palette,
                fallbackText = fallbackPaletteText,
            )
            DesignTraitRow("发送内容", disclosure)
            Text(
                text = "确认后才会请求模型；生成期间底部确认已锁定，取消或失败会保留现有稿，点底部确认才保存新稿。",
                color = LingGouColors.MutedTaupe,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CompactPillButton(
                    label = "取消",
                    primary = false,
                    enabled = enabled,
                    modifier = Modifier.weight(0.8f),
                    onClick = onConsentCancel,
                )
                CompactPillButton(
                    label = "确认生成",
                    primary = true,
                    enabled = enabled,
                    modifier = Modifier.weight(1.2f),
                    onClick = onConsentConfirm,
                )
            }
        }
    }
}

@Composable
private fun DynamicDraftPaletteRow(
    paletteName: String,
    palette: List<String>,
    fallbackText: String,
) {
    val safePalette = palette.map { it.trim().uppercase() }.filter { it.isNotBlank() }
    val safeName = paletteName.trim()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "配色",
            color = LingGouColors.WarmTaupe,
            fontSize = 12.sp,
            modifier = Modifier.width(64.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (safePalette.isNotEmpty()) {
                DynamicDraftPaletteDots(palette = safePalette, dotSize = 14.dp)
                Text(
                    text = buildString {
                        if (safeName.isNotEmpty()) append(safeName).append(" · ")
                        append(safePalette.joinToString("  "))
                    },
                    color = LingGouColors.EspressoInk,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            } else {
                Text(
                    text = if (safeName.isNotEmpty()) "$safeName · $fallbackText" else fallbackText,
                    color = LingGouColors.EspressoInk,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}

@Composable
internal fun DynamicDraftPaletteDots(
    palette: List<String>,
    dotSize: Dp = 12.dp,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        palette.filter { it.isNotBlank() }.take(6).forEach { hex ->
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(parseHexColorSafely(hex))
                    .border(0.75.dp, LingGouColors.HairlineInk, CircleShape),
            )
        }
    }
}

private fun parseHexColorSafely(hex: String) =
    com.linggou.app.core.designsystem.parseHexColor(hex)

/**
 * AI 设计稿预览外框：与本地静态设计稿一致的外层暗色壳体、
 * 切页胶囊与静态参考说明，图片按 viewBox 保持比例。
 */
@Composable
internal fun DynamicDraftPreviewCard(
    project: ProjectDetailDto,
    blueprint: VisualDesignBlueprint,
    draft: DynamicDraft,
    selectedPageIndex: Int,
    imageLoader: ImageLoader?,
    enabled: Boolean,
    onSelectPage: (Int) -> Unit,
    onBackToLocal: () -> Unit,
    onZoomPage: (Int) -> Unit,
) {
    val pages = draft.pages
    if (pages.isEmpty()) return
    val safePageIndex = selectedPageIndex.coerceIn(0, pages.size - 1)
    val page = pages[safePageIndex]
    val aspectRatio = dynamicDraftAspectRatio(project.platform)
    val svgBytes = remember(project.id, project.platform, blueprint, page) {
        renderDynamicSvg(project, blueprint, page).toByteArray()
    }
    val resolvedImageLoader = rememberDraftImageLoader(imageLoader)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(LingGouColors.CardSolid)
            .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(24.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "AI 设计稿",
                color = LingGouColors.EspressoInk,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            SourceBadge(label = "AI 生成", isLiveAi = true)
            Spacer(Modifier.weight(1f))
            CompactTextAction(
                label = "回到本地稿",
                enabled = enabled,
                onClick = onBackToLocal,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            pages.forEachIndexed { idx, pageItem ->
                val selected = idx == safePageIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .stringersTactilePress(enabled = enabled) { onSelectPage(idx) },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) LingGouColors.ActivePillFill else LingGouColors.AlmondTile,
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) {
                                    LingGouColors.EspressoInk.copy(alpha = 0.42f)
                                } else {
                                    LingGouColors.HairlineInk
                                },
                                shape = CircleShape,
                            )
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = pageItem.title,
                            color = if (selected) LingGouColors.EspressoInk else LingGouColors.WarmTaupe,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(LingGouColors.PorcelainBase)
                .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(18.dp)),
        ) {
            AsyncImage(
                model = svgBytes,
                imageLoader = resolvedImageLoader,
                contentDescription = "${page.title}设计稿静态预览",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "第 ${safePageIndex + 1}/${pages.size} 页 · 静态参考，不含业务交互",
                color = LingGouColors.WarmTaupe,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f),
            )
            CompactTextAction(
                label = "放大查看",
                enabled = enabled,
                onClick = { onZoomPage(safePageIndex) },
            )
        }
    }
}

@Composable
internal fun DynamicDraftInfoStrip(
    skillName: String,
    palette: List<String>,
    layoutLabel: String,
    paletteName: String = "",
    paletteFallbackText: String = "",
) {
    val safePalette = palette.map { it.trim().uppercase() }.filter { it.isNotBlank() }
    val safePaletteName = paletteName.trim()
    val paletteSummary = when {
        safePalette.isNotEmpty() -> safePaletteName.ifBlank { "自定义色板" }
        paletteFallbackText.isNotBlank() -> paletteFallbackText.trim()
        else -> "沿用预设配色"
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Skill · ${skillName.ifBlank { "默认规范" }}",
            color = LingGouColors.EspressoInk,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "布局 · ${dynamicDraftLayoutDisplayName(layoutLabel)}",
            color = LingGouColors.WarmTaupe,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "配色 · $paletteSummary",
                color = LingGouColors.WarmTaupe,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.weight(1f),
            )
            if (safePalette.isNotEmpty()) {
                DynamicDraftPaletteDots(
                    palette = safePalette,
                    dotSize = 14.dp,
                )
            }
        }
    }
}

@Composable
internal fun DynamicDraftZoomDialog(
    project: ProjectDetailDto,
    blueprint: VisualDesignBlueprint,
    page: DynamicPage,
    imageLoader: ImageLoader?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val aspectRatio = dynamicDraftAspectRatio(project.platform)
    val maxZoom = remember(project.platform) { dynamicDraftMaxZoom(project.platform) }
    val svgBytes = remember(project.id, project.platform, blueprint, page) {
        renderDynamicSvg(project, blueprint, page).toByteArray()
    }
    val resolvedImageLoader = rememberDraftImageLoader(imageLoader)
    val zoomStateKey = remember(project.id, project.platform, page) {
        "${project.id}|${project.platform}|${page.title}|${page.blocks.size}"
    }
    var scale by remember(zoomStateKey) { mutableFloatStateOf(DYNAMIC_DRAFT_MIN_ZOOM) }
    var offset by remember(zoomStateKey) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember(zoomStateKey) { mutableStateOf(IntSize.Zero) }

    // 使用 Coil SVG 解码原始尺寸，而不是放大预览时已压缩的位图。
    val zoomImageRequest = remember(svgBytes, resolvedImageLoader) {
        ImageRequest.Builder(context)
            .data(svgBytes)
            .size(Size.ORIGINAL)
            .allowHardware(false)
            .build()
    }
    val decodedImage by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = zoomImageRequest,
        key2 = resolvedImageLoader,
    ) {
        value = null
        try {
            val result = resolvedImageLoader.execute(zoomImageRequest)
            if (result is SuccessResult) {
                val drawable = result.drawable
                val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 1200
                val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 800
                val softwareBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(softwareBitmap)
                drawable.setBounds(0, 0, width, height)
                drawable.draw(canvas)
                value = softwareBitmap.asImageBitmap()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            value = null
        }
    }

    val viewportWidthPx = viewportSize.width.toFloat()
    val viewportHeightPx = viewportSize.height.toFloat()
    val fit = dynamicDraftFitSize(viewportSize.width, viewportSize.height, aspectRatio)
    val fitWidthDp = with(density) { fit.widthPx.toDp() }
    val fitHeightDp = with(density) { fit.heightPx.toDp() }
    val minZoomEpsilon = DYNAMIC_DRAFT_MIN_ZOOM + 0.001f

    fun applyScale(targetScale: Float) {
        val nextScale = targetScale.coerceIn(DYNAMIC_DRAFT_MIN_ZOOM, maxZoom)
        val clamped = clampDynamicDraftOffset(
            offsetX = offset.x,
            offsetY = offset.y,
            scale = nextScale,
            fitWidthPx = fit.widthPx,
            fitHeightPx = fit.heightPx,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
        )
        scale = nextScale
        offset = Offset(clamped.first, clamped.second)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = LingGouColors.PorcelainBase,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                    ) {
                        Text(
                            text = "放大查看",
                            color = LingGouColors.EspressoInk,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Text(
                            text = page.title,
                            color = LingGouColors.WarmTaupe,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .stringersTactilePress(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(LingGouColors.AlmondTile)
                                .border(1.dp, LingGouColors.HairlineInk, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭放大查看",
                                tint = LingGouColors.EspressoInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 1.dp)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(LingGouColors.CardSolid)
                        .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(18.dp))
                        .clipToBounds()
                        .onSizeChanged { viewportSize = it }
                        .pointerInput(zoomStateKey, viewportSize, maxZoom) {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                val oldScale = scale
                                val nextScale = (oldScale * zoom).coerceIn(DYNAMIC_DRAFT_MIN_ZOOM, maxZoom)
                                val ratio = if (oldScale > 0f) nextScale / oldScale else 1f
                                val halfWidth = viewportWidthPx / 2f
                                val halfHeight = viewportHeightPx / 2f
                                val centerX = centroid.x - halfWidth
                                val centerY = centroid.y - halfHeight
                                val rawX = centerX - (centerX - offset.x) * ratio + pan.x
                                val rawY = centerY - (centerY - offset.y) * ratio + pan.y
                                val clamped = clampDynamicDraftOffset(
                                    offsetX = rawX,
                                    offsetY = rawY,
                                    scale = nextScale,
                                    fitWidthPx = fit.widthPx,
                                    fitHeightPx = fit.heightPx,
                                    viewportWidthPx = viewportWidthPx,
                                    viewportHeightPx = viewportHeightPx,
                                )
                                scale = nextScale
                                offset = Offset(clamped.first, clamped.second)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (fit.widthPx > 0f && fit.heightPx > 0f) {
                        Box(
                            modifier = Modifier
                                .size(fitWidthDp, fitHeightDp)
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin.Center
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            val bitmap = decodedImage
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap,
                                    contentDescription = "${page.title}设计稿放大图",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = LingGouColors.JadeSignal,
                                    strokeWidth = 2.dp,
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CompactPillButton(
                            label = "缩小",
                            primary = false,
                            enabled = scale > minZoomEpsilon,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                applyScale(dynamicDraftNextZoom(scale, zoomIn = false, maxZoom = maxZoom))
                            },
                        )
                        CompactPillButton(
                            label = "适应",
                            primary = false,
                            enabled = scale > minZoomEpsilon || offset != Offset.Zero,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                scale = DYNAMIC_DRAFT_MIN_ZOOM
                                offset = Offset.Zero
                            },
                        )
                        CompactPillButton(
                            label = "放大",
                            primary = false,
                            enabled = scale < maxZoom - 0.001f,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                applyScale(dynamicDraftNextZoom(scale, zoomIn = true, maxZoom = maxZoom))
                            },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${(scale * 100f).roundToInt()}% · 最大 ${maxZoom.toInt()} 倍",
                            color = LingGouColors.WarmTaupe,
                            fontSize = 11.sp,
                        )
                        Text(
                            text = "拖动平移 · 双指缩放",
                            color = LingGouColors.WarmTaupe,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberDraftImageLoader(provided: ImageLoader?): ImageLoader {
    val context = LocalContext.current
    val fallback = remember(context) {
        lazy {
            ImageLoader.Builder(context)
                .components { add(SvgDecoder.Factory()) }
                .build()
        }
    }
    return provided ?: fallback.value
}
