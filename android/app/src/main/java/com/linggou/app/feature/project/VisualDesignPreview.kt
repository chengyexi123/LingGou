package com.linggou.app.feature.project

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linggou.app.core.designsystem.parseHexColor

internal data class ResolvedPreviewPalette(
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val ink: Color,
    val secondary: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val border: Color,
    val success: Color,
    val error: Color,
    val spines: List<Color>,
)

internal fun resolveStaticPreviewPageIndex(pageIndex: Int, pageCount: Int): Int =
    pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))

@Composable
internal fun VisualDesignStaticPreview(
    blueprint: VisualDesignBlueprint,
    pageIndex: Int,
    modifier: Modifier = Modifier,
) {
    val style = blueprint.style
    val skill = blueprint.skill
    val safePageIndex = resolveStaticPreviewPageIndex(pageIndex, blueprint.pages.size)
    if (skill.kind == VisualSkillKind.MATERIAL_3 && blueprint.domain == VisualDomain.BOOKSHELF) {
        MaterialBookshelfStaticPreview(
            blueprint = blueprint,
            pageIndex = safePageIndex,
            modifier = modifier,
        )
        return
    }
    val spacing = blueprint.effectiveSpacing
    val radius = blueprint.effectiveRadius
    val palette = remember(style) { resolvePreviewPalette(style) }
    val fontFamily = if (style.typography.fontKind == VisualFontKind.SERIF) {
        FontFamily.Serif
    } else {
        FontFamily.SansSerif
    }
    val isIos = skill.kind == VisualSkillKind.STRINGERS_IOS
    val frameCorner = radius.cardDp.coerceIn(12, 26).dp
    val hPad = spacing.pageHorizontalDp.coerceIn(14, 22).dp
    val resultTabLabel = blueprint.pages.getOrNull(2)?.tabLabel ?: "结果"
    val frameShape = RoundedCornerShape(frameCorner)
    val frameBorderModifier = if (isIos) {
        Modifier.border(1.2.dp, iosGlassRimBrush(palette, style.isDarkCanvas), frameShape)
    } else {
        Modifier.border(1.dp, palette.border, frameShape)
    }
    val currentPage = blueprint.pages.getOrNull(safePageIndex) ?: blueprint.pages.firstOrNull()

    PreviewCanvasShell(
        isMaterial = skill.kind == VisualSkillKind.MATERIAL_3,
        palette = palette,
        darkTheme = style.isDarkCanvas,
        modifier = modifier
            .fillMaxWidth()
            .clip(frameShape)
            .background(palette.bg)
            .then(frameBorderModifier),
    ) {
        PreviewCanvasHeader(
            blueprint = blueprint,
            palette = palette,
            fontFamily = fontFamily,
            activeTab = safePageIndex,
            hPad = hPad,
        )

        if (currentPage != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(
                        min = if (skill.navigationChrome == VisualNavigationChrome.M3_BOTTOM_INDICATOR_BAR) {
                            274.dp
                        } else {
                            310.dp
                        },
                    )
                    .padding(horizontal = hPad, vertical = if (isIos) 16.dp else 13.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.itemGapDp.dp),
            ) {
                when (safePageIndex) {
                    0 -> PreviewHomePage(
                        blueprint = blueprint,
                        palette = palette,
                        fontFamily = fontFamily,
                    )

                    1 -> PreviewActionPage(
                        blueprint = blueprint,
                        page = currentPage,
                        resultTabLabel = resultTabLabel,
                        palette = palette,
                        fontFamily = fontFamily,
                    )

                    else -> PreviewResultPage(
                        blueprint = blueprint,
                        page = currentPage,
                        palette = palette,
                        fontFamily = fontFamily,
                    )
                }
            }
        }

        PreviewBottomChrome(
            blueprint = blueprint,
            palette = palette,
            fontFamily = fontFamily,
            activeTab = safePageIndex,
        )
    }
}

@Composable
private fun PreviewCanvasShell(
    isMaterial: Boolean,
    palette: ResolvedPreviewPalette,
    darkTheme: Boolean,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (isMaterial) {
        MaterialPreviewTheme(palette = palette, darkTheme = darkTheme) {
            CompositionLocalProvider(LocalContentColor provides palette.ink) {
                Column(modifier = modifier, content = content)
            }
        }
    } else {
        Column(modifier = modifier, content = content)
    }
}

@Composable
private fun PreviewCanvasHeader(
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    fontFamily: FontFamily,
    activeTab: Int,
    hPad: Dp,
) {
    val style = blueprint.style
    val skill = blueprint.skill
    val showHeaderSubline = blueprint.domain != VisualDomain.BOOKSHELF
    val isIos = skill.kind == VisualSkillKind.STRINGERS_IOS

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = hPad,
                end = hPad,
                top = if (isIos) 16.dp else 13.dp,
                bottom = if (skill.navigationChrome == VisualNavigationChrome.M3_BOTTOM_INDICATOR_BAR) 10.dp else 4.dp,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(end = 8.dp)) {
            val isMaterialTitle = skill.kind == VisualSkillKind.MATERIAL_3
            Text(
                text = blueprint.preview.homeHeader,
                color = palette.ink,
                fontFamily = fontFamily,
                fontSize = when {
                    isIos -> 20.sp
                    isMaterialTitle && style.id == VISUAL_STYLE_CALM_UTILITY -> 21.sp
                    isMaterialTitle -> 23.sp
                    style.id == VISUAL_STYLE_CALM_UTILITY -> 17.sp
                    else -> 18.5.sp
                },
                fontWeight = if (isIos || style.id == VISUAL_STYLE_OBSIDIAN_FOCUS || isMaterialTitle) {
                    FontWeight.Bold
                } else {
                    FontWeight.SemiBold
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showHeaderSubline && blueprint.preview.homeSubline.isNotBlank()) {
                Text(
                    text = blueprint.preview.homeSubline,
                    color = palette.secondary,
                    fontFamily = fontFamily,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        when (skill.navigationChrome) {
            VisualNavigationChrome.M3_BOTTOM_INDICATOR_BAR -> {
                // M3 TopAppBar stays clean; navigation lives in docked bottom bar with active indicator
            }

            VisualNavigationChrome.IOS_FLOATING_GLASS_SEGMENT -> {
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(iosGlassTrackBrush(palette, style.isDarkCanvas))
                        .border(1.1.dp, iosGlassRimBrush(palette, style.isDarkCanvas), CircleShape)
                        .padding(3.5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        blueprint.pages.forEachIndexed { idx, page ->
                            val selected = idx == activeTab
                            val thumbBorder = if (style.isDarkCanvas) {
                                palette.accent.copy(alpha = 0.72f)
                            } else {
                                Color.White.copy(alpha = 0.96f)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 34.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (selected) {
                                            Modifier
                                                .background(iosGlassThumbBrush(palette, style.isDarkCanvas))
                                                .border(1.dp, thumbBorder, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(palette.accent),
                                        )
                                    }
                                    Text(
                                        text = page.tabLabel,
                                        color = if (selected) palette.ink else palette.secondary,
                                        fontFamily = fontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            VisualNavigationChrome.PRESET_NATIVE -> {
                Spacer(Modifier.height(10.dp))
                when (style.id) {
                    VISUAL_STYLE_EDITORIAL_PAPER -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(22.dp),
                        ) {
                            blueprint.pages.forEachIndexed { idx, page ->
                                val selected = idx == activeTab
                                Column(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.Start,
                                ) {
                                    Text(
                                        text = page.tabLabel,
                                        color = if (selected) palette.ink else palette.muted,
                                        fontFamily = fontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(24.dp)
                                            .height(2.dp)
                                            .background(if (selected) palette.accent else Color.Transparent),
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.9.dp)
                    }

                    VISUAL_STYLE_CALM_UTILITY -> {
                        val calmIsMaterial = skill.kind == VisualSkillKind.MATERIAL_3
                        val calmTrackShape = if (calmIsMaterial) CircleShape else RoundedCornerShape(10.dp)
                        val calmItemShape = if (calmIsMaterial) CircleShape else RoundedCornerShape(8.dp)
                        val calmSelectedFill = if (calmIsMaterial) {
                            lerp(palette.surface, palette.accent, if (style.isDarkCanvas) 0.30f else 0.14f)
                        } else {
                            palette.surface
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(calmTrackShape)
                                .background(palette.surfaceAlt)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            blueprint.pages.forEachIndexed { idx, page ->
                                val selected = idx == activeTab
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 34.dp)
                                        .clip(calmItemShape)
                                        .background(if (selected) calmSelectedFill else Color.Transparent)
                                        .then(
                                            if (selected && calmIsMaterial) {
                                                Modifier.border(0.8.dp, palette.accent.copy(alpha = 0.28f), calmItemShape)
                                            } else if (selected) {
                                                Modifier.border(0.8.dp, palette.border, calmItemShape)
                                            } else {
                                                Modifier
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = page.tabLabel,
                                        color = if (selected) {
                                            if (calmIsMaterial) palette.accent else palette.ink
                                        } else {
                                            palette.secondary
                                        },
                                        fontFamily = fontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(palette.surface)
                                .border(1.dp, palette.border, CircleShape)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            blueprint.pages.forEachIndexed { idx, page ->
                                val selected = idx == activeTab
                                val tabIsMaterial = skill.kind == VisualSkillKind.MATERIAL_3
                                val selectedTabFill = if (tabIsMaterial) {
                                    lerp(palette.surface, palette.accent, if (style.isDarkCanvas) 0.30f else 0.14f)
                                } else {
                                    palette.accent
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 34.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) selectedTabFill else Color.Transparent)
                                        .then(
                                            if (selected && tabIsMaterial) {
                                                Modifier.border(0.8.dp, palette.accent.copy(alpha = 0.28f), CircleShape)
                                            } else {
                                                Modifier
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = page.tabLabel,
                                        color = if (selected) {
                                            if (tabIsMaterial) palette.accent else palette.onAccent
                                        } else {
                                            palette.secondary
                                        },
                                        fontFamily = fontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (skill.navigationChrome == VisualNavigationChrome.M3_BOTTOM_INDICATOR_BAR) {
        HorizontalDivider(color = palette.border.copy(alpha = 0.72f), thickness = 0.9.dp)
    }
}

@Composable
private fun PreviewBottomChrome(
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    fontFamily: FontFamily,
    activeTab: Int,
) {
    when (blueprint.skill.navigationChrome) {
        VisualNavigationChrome.M3_BOTTOM_INDICATOR_BAR -> {
            HorizontalDivider(color = palette.border, thickness = 0.9.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val isDarkNav = blueprint.style.isDarkCanvas
                val indicatorBg = lerp(palette.surface, palette.accent, if (isDarkNav) 0.30f else 0.14f)
                blueprint.pages.forEachIndexed { idx, page ->
                    val selected = idx == activeTab
                    val icon = when (idx) {
                        0 -> Icons.Rounded.GridView
                        1 -> Icons.Rounded.Edit
                        else -> if (blueprint.preview.resultMode == VisualResultMode.SEARCH) {
                            Icons.Rounded.Search
                        } else {
                            Icons.Rounded.Description
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(28.dp)
                                .clip(CircleShape)
                                .background(if (selected) indicatorBg else Color.Transparent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) palette.accent else palette.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = page.tabLabel,
                            color = if (selected) palette.ink else palette.secondary,
                            fontFamily = fontFamily,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        VisualNavigationChrome.IOS_FLOATING_GLASS_SEGMENT -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(palette.ink.copy(alpha = 0.22f)),
                )
            }
        }

        VisualNavigationChrome.PRESET_NATIVE -> Unit
    }
}

@Composable
private fun PreviewHomePage(
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    fontFamily: FontFamily,
) {
    val style = blueprint.style
    val radius = blueprint.effectiveRadius
    if (blueprint.domain == VisualDomain.BOOKSHELF) {
        PreviewBookshelfHome(
            blueprint = blueprint,
            palette = palette,
            fontFamily = fontFamily,
        )
        return
    }

    val cardShape = RoundedCornerShape(radius.cardDp.dp)
    if (style.id == VISUAL_STYLE_OBSIDIAN_FOCUS) {
        val lead = blueprint.preview.entries.firstOrNull()
        if (lead != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.surface)
                    .border(1.dp, palette.border, cardShape)
                    .padding(blueprint.effectiveSpacing.cardPaddingDp.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = lead.status,
                        color = palette.accent,
                        fontFamily = fontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = lead.value,
                        color = palette.ink,
                        fontFamily = fontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = lead.title,
                    color = palette.ink,
                    fontFamily = fontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = lead.meta,
                    color = palette.secondary,
                    fontFamily = fontFamily,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    val listEntries = if (style.id == VISUAL_STYLE_OBSIDIAN_FOCUS) {
        blueprint.preview.entries.drop(1)
    } else {
        blueprint.preview.entries
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (style.id == VISUAL_STYLE_EDITORIAL_PAPER) 2.dp else 8.dp),
    ) {
        listEntries.forEachIndexed { idx, entry ->
            if (style.id == VISUAL_STYLE_EDITORIAL_PAPER) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = entry.title,
                            color = palette.ink,
                            fontFamily = fontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Text(
                            text = entry.value,
                            color = palette.accent,
                            fontFamily = fontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = entry.meta,
                        color = palette.secondary,
                        fontFamily = fontFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (idx < listEntries.lastIndex) {
                    HorizontalDivider(color = palette.border, thickness = 0.8.dp)
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(palette.surface)
                        .border(0.8.dp, palette.border, cardShape)
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = entry.title,
                            color = palette.ink,
                            fontFamily = fontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = entry.meta,
                            color = palette.secondary,
                            fontFamily = fontFamily,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = entry.value,
                        color = palette.accent,
                        fontFamily = fontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    PreviewStyledPrimaryAction(
        blueprint = blueprint,
        palette = palette,
        fontFamily = fontFamily,
        label = blueprint.pages.getOrNull(1)?.tabLabel?.let { "去$it" } ?: "开始操作",
    )
}

@Composable
private fun PreviewBookshelfHome(
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    fontFamily: FontFamily,
) {
    val style = blueprint.style
    val radius = blueprint.effectiveRadius
    val isIos = blueprint.skill.kind == VisualSkillKind.STRINGERS_IOS
    val books = blueprint.preview.books
    val safeSelected = 0.coerceIn(0, (books.size - 1).coerceAtLeast(0))
    val activeBook = books.getOrNull(safeSelected)

    when (style.id) {
        VISUAL_STYLE_EDITORIAL_PAPER -> {
            // Editorial publication shelf: geometric covers with staggered heights and generous whitespace
            Text(
                text = "${books.size} 本藏书",
                color = palette.muted,
                fontFamily = fontFamily,
                fontSize = 11.sp,
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    books.forEachIndexed { idx, book ->
                        val coverColor = palette.spines[book.spineColorIndex % palette.spines.size]
                        val coverHeight = (134 * book.heightFactor).dp
                        EditorialBookCoverTile(
                            book = book,
                            motifIndex = idx,
                            coverColor = coverColor,
                            fontFamily = fontFamily,
                            isHero = false,
                            modifier = Modifier
                                .weight(1f)
                                .height(coverHeight),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(Color(0xFFBFB09A)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(Color(0xFF1B1714).copy(alpha = 0.14f)),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    books.forEachIndexed { idx, _ ->
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (idx == safeSelected) 5.dp else 0.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent),
                            )
                        }
                    }
                }
            }

            if (activeBook != null) {
                val confirmedMeta = buildPreviewConfirmedBookMeta(
                    book = activeBook,
                    showExcerpt = blueprint.preview.showBookExcerpt,
                    excerptMeta = blueprint.preview.entries.firstOrNull()?.meta,
                )
                val spotlightTitle = if (blueprint.preview.showBookExcerpt) {
                    blueprint.preview.entries.firstOrNull()?.title ?: formatBookDisplayTitle(activeBook.title)
                } else {
                    formatBookDisplayTitle(activeBook.title)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(38.dp)
                            .background(palette.accent),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = spotlightTitle,
                            color = palette.ink,
                            fontFamily = fontFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = confirmedMeta.ifBlank { "当前选中" },
                            color = if (confirmedMeta.isNotBlank()) palette.secondary else palette.muted,
                            fontFamily = fontFamily,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        VISUAL_STYLE_CALM_UTILITY -> {
            // Compact scannable row list with miniature book covers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "全部书目",
                    color = palette.secondary,
                    fontFamily = fontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${books.size} 本",
                    color = palette.muted,
                    fontFamily = fontFamily,
                    fontSize = 11.sp,
                )
            }

            val listShape = RoundedCornerShape(radius.cardDp.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(listShape)
                    .background(palette.surface)
                    .then(
                        if (isIos) {
                            Modifier.border(1.dp, iosGlassRimBrush(palette, false), listShape)
                        } else {
                            Modifier.border(0.9.dp, palette.border, listShape)
                        },
                    ),
            ) {
                books.forEachIndexed { idx, book ->
                    val isSelected = idx == safeSelected
                    val coverColor = palette.spines[book.spineColorIndex % palette.spines.size]
                    val confirmedMeta = buildPreviewConfirmedBookMeta(book, false, null)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSelected) Color(0xFFEEF4FC) else Color.Transparent)
                            .padding(end = 12.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(26.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(if (isSelected) palette.accent else Color.Transparent),
                        )
                        Spacer(Modifier.width(9.dp))
                        MiniBookCoverTile(
                            motifIndex = idx,
                            coverColor = coverColor,
                            width = 28.dp,
                            height = 38.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = formatBookDisplayTitle(book.title),
                                color = palette.ink,
                                fontFamily = fontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (confirmedMeta.isNotEmpty()) {
                                Text(
                                    text = confirmedMeta,
                                    color = palette.secondary,
                                    fontFamily = fontFamily,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = book.progressPercent?.let { "$it%" } ?: "›",
                            color = if (isSelected) palette.accent else palette.muted,
                            fontFamily = fontFamily,
                            fontSize = if (book.progressPercent != null) 11.sp else 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (idx < books.lastIndex) {
                        HorizontalDivider(
                            color = palette.border,
                            thickness = 0.8.dp,
                            modifier = Modifier.padding(start = 52.dp, end = 12.dp),
                        )
                    }
                }
            }
        }

        else -> {
            // Obsidian focus: Hero large cover stage + compact mini cover switcher strip
            val stageShape = RoundedCornerShape(radius.cardDp.dp)
            if (activeBook != null) {
                val leadColor = palette.spines[activeBook.spineColorIndex % palette.spines.size]
                val confirmedMeta = buildPreviewConfirmedBookMeta(
                    book = activeBook,
                    showExcerpt = blueprint.preview.showBookExcerpt,
                    excerptMeta = blueprint.preview.entries.firstOrNull()?.meta,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(stageShape)
                        .background(palette.surface)
                        .then(
                            if (isIos) {
                                Modifier.border(1.dp, iosGlassRimBrush(palette, true), stageShape)
                            } else {
                                Modifier.border(1.dp, palette.border, stageShape)
                            },
                        )
                        .padding(blueprint.effectiveSpacing.cardPaddingDp.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .border(1.2.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(2.dp),
                    ) {
                        EditorialBookCoverTile(
                            book = activeBook,
                            motifIndex = safeSelected,
                            coverColor = leadColor,
                            fontFamily = fontFamily,
                            isHero = true,
                            modifier = Modifier
                                .width(92.dp)
                                .height(138.dp),
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(palette.accent),
                        )
                        Text(
                            text = formatBookDisplayTitle(activeBook.title),
                            color = palette.ink,
                            fontFamily = fontFamily,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (confirmedMeta.isNotEmpty()) {
                            Text(
                                text = confirmedMeta,
                                color = palette.secondary,
                                fontFamily = fontFamily,
                                fontSize = 11.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(radius.chipDp.dp))
                                    .background(palette.surfaceAlt)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "${books.size} 本藏书",
                                    color = palette.secondary,
                                    fontFamily = fontFamily,
                                    fontSize = 10.5.sp,
                                )
                            }
                        }
                    }
                }
            }

            val tileShape = RoundedCornerShape(if (isIos) 16.dp else 10.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                books.forEachIndexed { idx, book ->
                    val isSelected = idx == safeSelected
                    val coverColor = palette.spines[book.spineColorIndex % palette.spines.size]
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(tileShape)
                            .background(palette.surface)
                            .border(
                                width = if (isSelected) 1.5.dp else 0.9.dp,
                                color = if (isSelected) palette.accent else palette.border,
                                shape = tileShape,
                            )
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        MiniBookCoverTile(
                            motifIndex = idx,
                            coverColor = coverColor,
                            width = 22.dp,
                            height = 30.dp,
                        )
                        Text(
                            text = book.title,
                            color = if (isSelected) palette.ink else palette.secondary,
                            fontFamily = fontFamily,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    PreviewStyledPrimaryAction(
        blueprint = blueprint,
        palette = palette,
        fontFamily = fontFamily,
        label = "录入新书",
    )
}

@Composable
internal fun EditorialBookCoverTile(
    book: VisualPreviewBookItem,
    motifIndex: Int,
    coverColor: Color,
    fontFamily: FontFamily,
    isHero: Boolean,
    modifier: Modifier = Modifier,
) {
    val corner = if (isHero) 6.dp else 3.5.dp
    val titleLines = splitPreviewCoverTitle(book.title)
    val isLightBandTitle = motifIndex % 4 == 2
    val titleColor = if (isLightBandTitle) Color(0xFF1C2E47) else Color(0xFFFFFDF8)
    val titleSize = when {
        isHero -> 15.sp
        titleLines.any { it.length >= 4 && it.all { ch -> ch.code < 128 } } -> 10.5.sp
        else -> 11.5.sp
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(coverColor),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val spineX = if (isHero) w * 0.09f else w * 0.11f
            val innerX = spineX + w * 0.06f
            val innerW = (w - innerX - w * 0.06f).coerceAtLeast(10f)
            val centerX = innerX + innerW / 2f

            drawLine(
                color = Color(0xFFFFFDF9).copy(alpha = 0.24f),
                start = Offset(spineX, h * 0.04f),
                end = Offset(spineX, h * 0.96f),
                strokeWidth = 1.2f,
            )

            when (motifIndex % 4) {
                0 -> {
                    val horizonY = h * 0.64f
                    drawLine(
                        color = Color(0xFFF5E5C8).copy(alpha = 0.45f),
                        start = Offset(innerX, h * 0.09f),
                        end = Offset(innerX + innerW, h * 0.09f),
                        strokeWidth = 1f,
                    )
                    drawCircle(
                        color = Color(0xFFF4DFC0).copy(alpha = 0.88f),
                        radius = innerW * 0.30f,
                        center = Offset(centerX, horizonY - 2f),
                    )
                    drawRect(
                        color = Color(0xFF4A170D).copy(alpha = 0.64f),
                        topLeft = Offset(spineX, horizonY),
                        size = Size(w - spineX, h - horizonY),
                    )
                    drawLine(
                        color = Color(0xFFF4DFC0).copy(alpha = 0.42f),
                        start = Offset(innerX, horizonY + h * 0.06f),
                        end = Offset(innerX + innerW, horizonY + h * 0.06f),
                        strokeWidth = 1f,
                    )
                    drawLine(
                        color = Color(0xFFF4DFC0).copy(alpha = 0.28f),
                        start = Offset(innerX + innerW * 0.12f, horizonY + h * 0.12f),
                        end = Offset(innerX + innerW * 0.88f, horizonY + h * 0.12f),
                        strokeWidth = 1f,
                    )
                }

                1 -> {
                    drawRoundRect(
                        color = Color(0xFFEDE4D2).copy(alpha = 0.42f),
                        topLeft = Offset(innerX, h * 0.07f),
                        size = Size(innerW, h * 0.86f),
                        cornerRadius = CornerRadius(2f, 2f),
                        style = Stroke(width = 1.1f),
                    )
                    val blockSize = innerW * 0.40f
                    val blockY = h * 0.56f
                    drawRect(
                        color = Color(0xFFD8C9AA).copy(alpha = 0.74f),
                        topLeft = Offset(innerX + innerW * 0.14f, blockY),
                        size = Size(blockSize, blockSize),
                    )
                    drawLine(
                        color = Color(0xFFEDE4D2).copy(alpha = 0.55f),
                        start = Offset(innerX + innerW * 0.14f, blockY + blockSize + h * 0.06f),
                        end = Offset(innerX + innerW * 0.86f, blockY + blockSize + h * 0.06f),
                        strokeWidth = 1.5f,
                    )
                    drawLine(
                        color = Color(0xFFEDE4D2).copy(alpha = 0.34f),
                        start = Offset(innerX + innerW * 0.14f, blockY + blockSize + h * 0.11f),
                        end = Offset(innerX + innerW * 0.68f, blockY + blockSize + h * 0.11f),
                        strokeWidth = 1.2f,
                    )
                }

                2 -> {
                    val bandH = h * 0.31f
                    drawRoundRect(
                        color = Color(0xFFF4ECE0).copy(alpha = 0.93f),
                        topLeft = Offset(innerX, h * 0.09f),
                        size = Size(innerW, bandH),
                        cornerRadius = CornerRadius(2f, 2f),
                    )
                    val emY = h * 0.68f
                    val dr = innerW * 0.22f
                    val diamond = Path().apply {
                        moveTo(centerX, emY - dr)
                        lineTo(centerX + dr, emY)
                        lineTo(centerX, emY + dr)
                        lineTo(centerX - dr, emY)
                        close()
                    }
                    drawPath(
                        path = diamond,
                        color = Color(0xFFE8DEC8).copy(alpha = 0.68f),
                        style = Stroke(width = 1.2f),
                    )
                    drawCircle(
                        color = Color(0xFFE8DEC8).copy(alpha = 0.78f),
                        radius = (dr * 0.28f).coerceAtLeast(2f),
                        center = Offset(centerX, emY),
                    )
                }

                else -> {
                    val splitY = h * 0.62f
                    drawRect(
                        color = Color(0xFF231B15).copy(alpha = 0.88f),
                        topLeft = Offset(spineX, splitY),
                        size = Size(w - spineX, h - splitY),
                    )
                    drawLine(
                        color = Color(0xFFF4E7CF).copy(alpha = 0.65f),
                        start = Offset(spineX, splitY),
                        end = Offset(w, splitY),
                        strokeWidth = 1.2f,
                    )
                    val emY = splitY + (h - splitY) * 0.5f
                    val dr = innerW * 0.16f
                    val diamond = Path().apply {
                        moveTo(centerX, emY - dr)
                        lineTo(centerX + dr, emY)
                        lineTo(centerX, emY + dr)
                        lineTo(centerX - dr, emY)
                        close()
                    }
                    drawPath(
                        path = diamond,
                        color = Color(0xFFE8C88A).copy(alpha = 0.86f),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (isHero) 12.dp else 7.dp,
                    end = if (isHero) 6.dp else 4.dp,
                    top = if (isHero) 18.dp else 14.dp,
                    bottom = 8.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                titleLines.forEach { line ->
                    Text(
                        text = line,
                        color = titleColor,
                        fontFamily = fontFamily,
                        fontSize = titleSize,
                        lineHeight = if (isHero) 19.sp else 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            book.progressPercent?.let { pct ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.25f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((pct / 100f).coerceIn(0.08f, 1f))
                            .fillMaxHeight()
                            .background(Color(0xFFFFFDF9)),
                    )
                }
            }
        }
    }
}

@Composable
internal fun MiniBookCoverTile(
    motifIndex: Int,
    coverColor: Color,
    width: Dp,
    height: Dp,
) {
    Canvas(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(3.dp))
            .background(coverColor),
    ) {
        val w = size.width
        val h = size.height
        val creaseX = w * 0.16f
        drawLine(
            color = Color.White.copy(alpha = 0.28f),
            start = Offset(creaseX, h * 0.08f),
            end = Offset(creaseX, h * 0.92f),
            strokeWidth = 1f,
        )
        when (motifIndex % 4) {
            0 -> drawCircle(
                color = Color(0xFFF4DFC0).copy(alpha = 0.85f),
                radius = w * 0.19f,
                center = Offset(w * 0.58f, h * 0.58f),
            )

            1 -> drawRoundRect(
                color = Color.White.copy(alpha = 0.48f),
                topLeft = Offset(w * 0.26f, h * 0.18f),
                size = Size(w * 0.58f, h * 0.64f),
                cornerRadius = CornerRadius(1.5f, 1.5f),
                style = Stroke(width = 1f),
            )

            2 -> drawRoundRect(
                color = Color(0xFFF4ECE0).copy(alpha = 0.88f),
                topLeft = Offset(w * 0.24f, h * 0.16f),
                size = Size(w * 0.62f, h * 0.28f),
                cornerRadius = CornerRadius(1.5f, 1.5f),
            )

            else -> drawRect(
                color = Color(0xFF1E1814).copy(alpha = 0.65f),
                topLeft = Offset(creaseX, h * 0.66f),
                size = Size(w - creaseX, h * 0.34f),
            )
        }
    }
}

private fun splitPreviewCoverTitle(title: String): List<String> {
    val clean = cleanDesignLine(title)
    if (clean.isEmpty()) return listOf("")
    val words = clean.split(" ").filter { it.isNotBlank() }
    if (words.size >= 2) return words.take(2)
    return listOf(clean)
}

internal fun buildPreviewConfirmedBookMeta(
    book: VisualPreviewBookItem,
    showExcerpt: Boolean,
    excerptMeta: String?,
): String {
    if (showExcerpt && !excerptMeta.isNullOrBlank()) return excerptMeta
    return buildList {
        book.author?.let { add(it) }
        book.tag?.let { add(it) }
        book.progressPercent?.let { add("进度 $it%") }
    }.joinToString(" · ")
}

@Composable
private fun PreviewStyledInputField(
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    fontFamily: FontFamily,
    label: String,
    placeholder: String,
) {
    val radius = blueprint.effectiveRadius
    when (blueprint.skill.inputChrome) {
        VisualInputChrome.M3_OUTLINED_FIELD -> {
            val inputShape = RoundedCornerShape(maxOf(radius.inputDp, 12).dp)
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 9.dp)
                        .heightIn(min = 54.dp)
                        .clip(inputShape)
                        .border(1.dp, palette.border, inputShape)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = placeholder,
                        color = palette.muted,
                        fontFamily = fontFamily,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.bg)
                        .padding(horizontal = 5.dp),
                ) {
                    Text(
                        text = label,
                        color = palette.accent,
                        fontFamily = fontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }

        VisualInputChrome.IOS_FROSTED_INSET_FIELD -> {
            val inputShape = RoundedCornerShape(radius.inputDp.dp)
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    text = label,
                    color = palette.secondary,
                    fontFamily = fontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 4.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(inputShape)
                        .background(iosGlassTrackBrush(palette, blueprint.style.isDarkCanvas))
                        .border(1.dp, iosGlassRimBrush(palette, blueprint.style.isDarkCanvas), inputShape)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = placeholder,
                        color = palette.muted,
                        fontFamily = fontFamily,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        VisualInputChrome.PRESET_NATIVE -> {
            val inputShape = RoundedCornerShape(radius.inputDp.dp)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = label,
                    color = palette.secondary,
                    fontFamily = fontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(inputShape)
                        .background(palette.surface)
                        .border(1.dp, palette.border, inputShape)
                        .padding(horizontal = 13.dp, vertical = 13.dp),
                ) {
                    Text(
                        text = placeholder,
                        color = palette.muted,
                        fontFamily = fontFamily,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewActionPage(
    blueprint: VisualDesignBlueprint,
    page: VisualPageSpec,
    resultTabLabel: String,
    palette: ResolvedPreviewPalette,
    fontFamily: FontFamily,
) {
    val style = blueprint.style
    val radius = blueprint.effectiveRadius
    val isBookshelf = blueprint.domain == VisualDomain.BOOKSHELF
    val isIos = blueprint.skill.kind == VisualSkillKind.STRINGERS_IOS

    Text(
        text = blueprint.preview.actionPrompt,
        color = palette.ink,
        fontFamily = fontFamily,
        fontSize = if (isBookshelf && style.id != VISUAL_STYLE_CALM_UTILITY) 18.sp else 16.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )

    PreviewStyledInputField(
        blueprint = blueprint,
        palette = palette,
        fontFamily = fontFamily,
        label = blueprint.preview.actionInputLabel,
        placeholder = blueprint.preview.actionInputPlaceholder,
    )

    if (blueprint.preview.showQuickTags && blueprint.preview.quickTags.isNotEmpty()) {
        val isMaterialChip = blueprint.skill.kind == VisualSkillKind.MATERIAL_3
        val chipShape = if (isIos) CircleShape else RoundedCornerShape(maxOf(radius.chipDp, 10).dp)
        val chipSelectedFill = if (isMaterialChip) {
            lerp(palette.surface, palette.accent, if (style.isDarkCanvas) 0.30f else 0.14f)
        } else {
            palette.accent
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            blueprint.preview.quickTags.take(3).forEachIndexed { idx, tag ->
                val selected = idx == 0
                val chipModifier = when {
                    selected && isMaterialChip -> Modifier
                        .background(chipSelectedFill, chipShape)
                        .border(1.dp, palette.accent.copy(alpha = 0.4f), chipShape)

                    selected -> Modifier.background(palette.accent, chipShape)
                    isIos -> Modifier
                        .background(iosGlassTrackBrush(palette, style.isDarkCanvas), chipShape)
                        .border(0.9.dp, iosGlassRimBrush(palette, style.isDarkCanvas), chipShape)

                    isMaterialChip -> Modifier
                        .background(palette.surface, chipShape)
                        .border(1.dp, palette.border, chipShape)

                    else -> Modifier.background(palette.surfaceAlt, chipShape)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = if (isMaterialChip) 40.dp else 36.dp)
                        .clip(chipShape)
                        .then(chipModifier)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tag,
                        color = when {
                            !selected -> palette.ink
                            isMaterialChip -> palette.accent
                            else -> palette.onAccent
                        },
                        fontFamily = fontFamily,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    } else if (!isBookshelf) {
        Text(
            text = "仅保留已确认字段 · 空白输入就地提示",
            color = palette.muted,
            fontFamily = fontFamily,
            fontSize = 11.sp,
        )
    }

    if (!isBookshelf && page.featureRefs.isNotEmpty()) {
        Text(
            text = "关联功能：${page.featureRefs.joinToString(" · ") { "${it.id} ${it.title}" }}",
            color = palette.muted,
            fontFamily = fontFamily,
            fontSize = 11.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }

    if (isBookshelf) {
        Spacer(Modifier.height(14.dp))
    }

    PreviewStyledPrimaryAction(
        blueprint = blueprint,
        palette = palette,
        fontFamily = fontFamily,
        label = blueprint.preview.actionSubmitLabel,
        secondaryText = if (isBookshelf) null else "去$resultTabLabel",
    )
}

@Composable
private fun PreviewStyledSearchBar(
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    fontFamily: FontFamily,
    queryText: String,
) {
    val style = blueprint.style
    val radius = blueprint.effectiveRadius
    val isIos = blueprint.skill.inputChrome == VisualInputChrome.IOS_FROSTED_INSET_FIELD
    val isM3 = blueprint.skill.inputChrome == VisualInputChrome.M3_OUTLINED_FIELD
    val barShape = if (isIos || isM3) CircleShape else RoundedCornerShape(radius.inputDp.dp)
    val m3BarBg = if (isM3) {
        lerp(palette.surface, palette.accent, if (style.isDarkCanvas) 0.22f else 0.08f)
    } else {
        palette.surface
    }
    val barBgModifier = when {
        isIos -> Modifier
            .background(iosGlassTrackBrush(palette, style.isDarkCanvas), barShape)
            .border(1.1.dp, iosGlassRimBrush(palette, style.isDarkCanvas), barShape)

        isM3 -> Modifier
            .background(m3BarBg, barShape)
            .border(1.dp, palette.accent.copy(alpha = 0.22f), barShape)

        else -> Modifier
            .background(palette.surface, barShape)
            .border(1.dp, palette.border, barShape)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (isM3) 46.dp else 0.dp)
            .clip(barShape)
            .then(barBgModifier)
            .padding(horizontal = if (isIos || isM3) 14.dp else 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = if (isM3) palette.accent else palette.muted,
            modifier = Modifier.size(if (isM3) 18.dp else 16.dp),
        )
        Spacer(Modifier.width(if (isM3) 8.dp else 6.dp))
        Text(
            text = queryText,
            color = palette.ink,
            fontFamily = fontFamily,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PreviewResultPage(
    blueprint: VisualDesignBlueprint,
    page: VisualPageSpec,
    palette: ResolvedPreviewPalette,
    fontFamily: FontFamily,
) {
    val style = blueprint.style
    val radius = blueprint.effectiveRadius
    val isBookshelf = blueprint.domain == VisualDomain.BOOKSHELF
    val cardShape = RoundedCornerShape(radius.cardDp.dp)

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = blueprint.preview.resultHeadline,
            color = palette.ink,
            fontFamily = fontFamily,
            fontSize = if (isBookshelf && style.id != VISUAL_STYLE_CALM_UTILITY) 18.sp else 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (blueprint.preview.resultSummary.isNotBlank()) {
            Text(
                text = blueprint.preview.resultSummary,
                color = palette.secondary,
                fontFamily = fontFamily,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    when (blueprint.preview.resultMode) {
        VisualResultMode.SEARCH -> {
            val demo = blueprint.preview.searchDemo
            PreviewStyledSearchBar(
                blueprint = blueprint,
                palette = palette,
                fontFamily = fontFamily,
                queryText = demo?.sampleQuery.orEmpty(),
            )

            val matches = demo?.matchedTitles.orEmpty().ifEmpty { listOf("示例匹配项") }
            if (isBookshelf) {
                Text(
                    text = "找到 ${matches.size} 本",
                    color = palette.muted,
                    fontFamily = fontFamily,
                    fontSize = 11.sp,
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                matches.forEachIndexed { idx, matchedTitle ->
                    val bookIdx = blueprint.preview.books.indexOfFirst { it.title == matchedTitle }.coerceAtLeast(idx)
                    val book = blueprint.preview.books.getOrNull(bookIdx)
                    val coverColor = palette.spines[bookIdx % palette.spines.size]
                    val displayTitle = if (isBookshelf) formatBookDisplayTitle(matchedTitle) else matchedTitle
                    val confirmedMeta = if (isBookshelf && book != null) {
                        buildPreviewConfirmedBookMeta(book, false, null)
                    } else {
                        ""
                    }

                    if (style.id == VISUAL_STYLE_EDITORIAL_PAPER) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.5.dp)
                                    .height(38.dp)
                                    .background(palette.accent),
                            )
                            Spacer(Modifier.width(10.dp))
                            if (isBookshelf) {
                                MiniBookCoverTile(
                                    motifIndex = bookIdx,
                                    coverColor = coverColor,
                                    width = 24.dp,
                                    height = 34.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayTitle,
                                    color = palette.ink,
                                    fontFamily = fontFamily,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (confirmedMeta.isNotEmpty()) {
                                    Text(
                                        text = confirmedMeta,
                                        color = palette.secondary,
                                        fontFamily = fontFamily,
                                        fontSize = 11.sp,
                                    )
                                } else if (!isBookshelf) {
                                    Text(
                                        text = "匹配结果",
                                        color = palette.secondary,
                                        fontFamily = fontFamily,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.8.dp)
                    } else {
                        val borderColor = if (style.id == VISUAL_STYLE_OBSIDIAN_FOCUS) {
                            palette.accent.copy(alpha = 0.5f)
                        } else {
                            palette.border
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(palette.surface)
                                .border(0.9.dp, borderColor, cardShape)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isBookshelf) {
                                MiniBookCoverTile(
                                    motifIndex = bookIdx,
                                    coverColor = coverColor,
                                    width = 26.dp,
                                    height = 36.dp,
                                )
                                Spacer(Modifier.width(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayTitle,
                                    color = palette.ink,
                                    fontFamily = fontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (confirmedMeta.isNotEmpty()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = confirmedMeta,
                                        color = palette.secondary,
                                        fontFamily = fontFamily,
                                        fontSize = 11.sp,
                                    )
                                } else if (!isBookshelf) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "匹配结果",
                                        color = palette.secondary,
                                        fontFamily = fontFamily,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            if (style.id == VISUAL_STYLE_OBSIDIAN_FOCUS) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent),
                                )
                            } else {
                                Text(
                                    text = "›",
                                    color = palette.accent,
                                    fontFamily = fontFamily,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        VisualResultMode.STATS -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.surface)
                    .border(0.8.dp, palette.border, cardShape)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                blueprint.preview.metricBars.forEach { (label, ratio) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = label,
                                color = palette.ink,
                                fontFamily = fontFamily,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${(ratio * 100).toInt()}%",
                                color = palette.secondary,
                                fontFamily = fontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceAlt),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio.coerceIn(0.08f, 1f))
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(palette.accent),
                            )
                        }
                    }
                }
            }
        }

        VisualResultMode.RECORDS -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                blueprint.preview.entries.take(2).forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(palette.surface)
                            .border(0.8.dp, palette.border, cardShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = entry.title,
                                color = palette.ink,
                                fontFamily = fontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (entry.meta.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = entry.meta,
                                    color = palette.secondary,
                                    fontFamily = fontFamily,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (entry.value.isNotBlank()) {
                            Text(
                                text = entry.value,
                                color = palette.accent,
                                fontFamily = fontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }

    if (!isBookshelf && page.featureRefs.isNotEmpty()) {
        Text(
            text = "关联功能：${page.featureRefs.joinToString("、") { "${it.id} ${it.title}" }}",
            color = palette.muted,
            fontFamily = fontFamily,
            fontSize = 11.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }

    if (!isBookshelf) {
        PreviewStyledPrimaryAction(
            blueprint = blueprint,
            palette = palette,
            fontFamily = fontFamily,
            label = "返回${blueprint.pages.first().tabLabel}",
        )
    }
}

@Composable
private fun PreviewStyledPrimaryAction(
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    fontFamily: FontFamily,
    label: String,
    secondaryText: String? = null,
) {
    val style = blueprint.style
    val radius = blueprint.effectiveRadius

    when (blueprint.skill.buttonChrome) {
        VisualButtonChrome.M3_FILLED_ROUNDED_RECT -> {
            // Material 3 large-radius filled & tonal action buttons (>= 48dp touch height)
            val btnShape = RoundedCornerShape(maxOf(radius.buttonDp, 16).dp)
            val tonalFill = lerp(palette.surface, palette.accent, if (style.isDarkCanvas) 0.30f else 0.14f)
            if (style.id == VISUAL_STYLE_CALM_UTILITY) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (secondaryText != null) {
                        Box(
                            modifier = Modifier
                                .weight(0.75f)
                                .height(48.dp)
                                .clip(btnShape)
                                .background(tonalFill)
                                .border(1.dp, palette.accent.copy(alpha = 0.28f), btnShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = secondaryText,
                                color = palette.accent,
                                fontFamily = fontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(btnShape)
                            .background(palette.accent)
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = palette.onAccent,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = label,
                            color = palette.onAccent,
                            fontFamily = fontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (secondaryText != null) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(btnShape)
                                .background(tonalFill)
                                .border(1.dp, palette.accent.copy(alpha = 0.28f), btnShape)
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = secondaryText,
                                color = palette.accent,
                                fontFamily = fontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(btnShape)
                            .background(palette.accent)
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = palette.onAccent,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = label,
                            color = palette.onAccent,
                            fontFamily = fontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        VisualButtonChrome.IOS_GLASS_CAPSULE -> {
            // iOS floating high-contrast liquid-glass capsule button with specular top sheen & rim
            val rimBrush = iosGlassRimBrush(palette, style.isDarkCanvas)
            if (style.id == VISUAL_STYLE_CALM_UTILITY) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (secondaryText != null) {
                        Box(
                            modifier = Modifier
                                .weight(0.75f)
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(iosGlassTrackBrush(palette, style.isDarkCanvas))
                                .border(1.dp, rimBrush, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = secondaryText,
                                color = palette.ink,
                                fontFamily = fontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                            .background(iosGlassSheenBrush())
                            .border(1.2.dp, rimBrush, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = palette.onAccent,
                            fontFamily = fontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (secondaryText != null) {
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(iosGlassTrackBrush(palette, style.isDarkCanvas))
                                .border(1.dp, rimBrush, CircleShape)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = secondaryText,
                                color = palette.ink,
                                fontFamily = fontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Box(
                        modifier = Modifier
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                            .background(iosGlassSheenBrush())
                            .border(1.2.dp, rimBrush, CircleShape)
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = palette.onAccent,
                            fontFamily = fontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        VisualButtonChrome.PRESET_NATIVE -> {
            when (style.id) {
                VISUAL_STYLE_EDITORIAL_PAPER -> {
                    HorizontalDivider(color = palette.border, thickness = 0.8.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (secondaryText != null) {
                            Text(
                                text = secondaryText,
                                color = palette.secondary,
                                fontFamily = fontFamily,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = palette.onAccent,
                                fontFamily = fontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }

                VISUAL_STYLE_CALM_UTILITY -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (secondaryText != null) {
                            Box(
                                modifier = Modifier
                                    .weight(0.75f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(radius.buttonDp.dp))
                                    .background(palette.surfaceAlt)
                                    .border(0.8.dp, palette.border, RoundedCornerShape(radius.buttonDp.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = secondaryText,
                                    color = palette.ink,
                                    fontFamily = fontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(radius.buttonDp.dp))
                                .background(palette.accent)
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = palette.onAccent,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = label,
                                color = palette.onAccent,
                                fontFamily = fontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (secondaryText != null) {
                            Text(
                                text = secondaryText,
                                color = palette.secondary,
                                fontFamily = fontFamily,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }
                        Row(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = palette.onAccent,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = label,
                                color = palette.onAccent,
                                fontFamily = fontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun iosGlassTrackBrush(palette: ResolvedPreviewPalette, isDark: Boolean): Brush =
    if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                palette.surfaceAlt.copy(alpha = 0.78f),
                palette.surface.copy(alpha = 0.88f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.78f),
                palette.surfaceAlt.copy(alpha = 0.72f),
            ),
        )
    }

private fun iosGlassThumbBrush(palette: ResolvedPreviewPalette, isDark: Boolean): Brush =
    if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                palette.surfaceAlt.copy(alpha = 0.98f),
                palette.surface.copy(alpha = 0.92f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                palette.surface.copy(alpha = 0.92f),
            ),
        )
    }

private fun iosGlassRimBrush(palette: ResolvedPreviewPalette, isDark: Boolean): Brush =
    Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.34f else 0.92f),
            palette.border.copy(alpha = if (isDark) 0.65f else 0.62f),
        ),
    )

private fun iosGlassSheenBrush(): Brush =
    Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.28f),
            Color.White.copy(alpha = 0.04f),
            Color.Transparent,
        ),
    )

internal fun resolvePreviewPalette(style: VisualStylePreset): ResolvedPreviewPalette =
    ResolvedPreviewPalette(
        bg = parseHexColor(style.colors.background),
        surface = parseHexColor(style.colors.surface),
        surfaceAlt = parseHexColor(style.colors.surfaceAlt),
        ink = parseHexColor(style.colors.textPrimary),
        secondary = parseHexColor(style.colors.textSecondary),
        muted = parseHexColor(style.colors.textMuted),
        accent = parseHexColor(style.colors.accent),
        onAccent = parseHexColor(style.colors.onAccent),
        border = parseHexColor(style.colors.border),
        success = parseHexColor(style.colors.success),
        error = parseHexColor(style.colors.error, fallback = Color(0xFFB3261E)),
        spines = style.colors.spinePalette.map { parseHexColor(it) },
    )
