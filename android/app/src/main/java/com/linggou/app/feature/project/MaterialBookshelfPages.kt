package com.linggou.app.feature.project

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun MaterialShelfHomePage(
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    scheme: ColorScheme,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val books = blueprint.preview.books.take(4)
    val activeBook = books.firstOrNull()
    val radius = blueprint.effectiveRadius
    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when (blueprint.style.id) {
                VISUAL_STYLE_EDITORIAL_PAPER -> MaterialShelfEditorialHome(
                    books = books,
                    activeBook = activeBook,
                    blueprint = blueprint,
                    palette = palette,
                    scheme = scheme,
                    darkTheme = darkTheme,
                )

                VISUAL_STYLE_CALM_UTILITY -> MaterialShelfCalmHome(
                    books = books,
                    palette = palette,
                    scheme = scheme,
                    radius = radius,
                )

                else -> MaterialShelfObsidianHome(
                    books = books,
                    activeBook = activeBook,
                    blueprint = blueprint,
                    palette = palette,
                    scheme = scheme,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaterialShelfPrimaryCta(
                label = "录入新书",
                scheme = scheme,
                radius = radius,
            )
        }
    }
}

@Composable
private fun MaterialShelfPrimaryCta(
    label: String,
    scheme: ColorScheme,
    radius: VisualRadiusTokens,
) {
    Surface(
        modifier = Modifier.height(56.dp),
        shape = RoundedCornerShape(maxOf(radius.buttonDp, 20).dp),
        color = scheme.primary,
        contentColor = scheme.onPrimary,
        shadowElevation = 3.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = scheme.onPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MaterialShelfEditorialHome(
    books: List<VisualPreviewBookItem>,
    activeBook: VisualPreviewBookItem?,
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    scheme: ColorScheme,
    darkTheme: Boolean,
) {
    val fontFamily = FontFamily.SansSerif
    val selectedHalo = scheme.secondaryContainer
    val boardColor = lerp(palette.surfaceAlt, palette.ink, if (darkTheme) 0.10f else 0.14f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(122.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            books.forEachIndexed { idx, book ->
                val selected = idx == 0
                val coverColor = palette.spines[book.spineColorIndex % palette.spines.size]
                val coverHeight = (106f * book.heightFactor).coerceIn(86f, 108f) + if (selected) 6f else 0f
                val coverHaloShape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(coverHaloShape)
                        .then(if (selected) Modifier.background(selectedHalo) else Modifier)
                        .then(
                            if (selected) {
                                Modifier.border(1.2.dp, palette.accent.copy(alpha = 0.55f), coverHaloShape)
                            } else {
                                Modifier
                            },
                        )
                        .padding(3.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    EditorialBookCoverTile(
                        book = book,
                        motifIndex = idx,
                        coverColor = coverColor,
                        fontFamily = fontFamily,
                        isHero = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(coverHeight.dp),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(boardColor),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            books.forEachIndexed { idx, _ ->
                val selected = idx == 0
                Box(
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .width(if (selected) 16.dp else 5.dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (selected) palette.accent else palette.border),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (activeBook != null) {
            val confirmedMeta = buildPreviewConfirmedBookMeta(
                book = activeBook,
                showExcerpt = blueprint.preview.showBookExcerpt,
                excerptMeta = blueprint.preview.entries.firstOrNull()?.meta,
            )
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = formatBookDisplayTitle(activeBook.title),
                    color = scheme.onBackground,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (confirmedMeta.isNotBlank()) {
                    Text(
                        text = confirmedMeta,
                        color = scheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MaterialShelfCalmHome(
    books: List<VisualPreviewBookItem>,
    palette: ResolvedPreviewPalette,
    scheme: ColorScheme,
    radius: VisualRadiusTokens,
) {
    val cardShape = RoundedCornerShape(maxOf(radius.cardDp, 14).dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            books.forEachIndexed { idx, book ->
                val selected = idx == 0
                val coverColor = palette.spines[book.spineColorIndex % palette.spines.size]
                val confirmedMeta = buildPreviewConfirmedBookMeta(book, false, null)
                val rowShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .heightIn(min = 48.dp)
                        .clip(rowShape)
                        .background(if (selected) scheme.secondaryContainer else Color.Transparent)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(22.dp)
                            .clip(CircleShape)
                            .background(if (selected) palette.accent else Color.Transparent),
                    )
                    Spacer(Modifier.width(7.dp))
                    MiniBookCoverTile(
                        motifIndex = idx,
                        coverColor = coverColor,
                        width = 24.dp,
                        height = 34.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatBookDisplayTitle(book.title),
                            color = if (selected) palette.accent else scheme.onSurface,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (confirmedMeta.isNotEmpty()) {
                            Text(
                                text = confirmedMeta,
                                color = scheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    book.progressPercent?.let { progress ->
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "$progress%",
                            color = if (selected) palette.accent else scheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
                if (idx < books.lastIndex) {
                    HorizontalDivider(
                        color = scheme.outlineVariant.copy(alpha = 0.55f),
                        thickness = 0.8.dp,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MaterialShelfObsidianHome(
    books: List<VisualPreviewBookItem>,
    activeBook: VisualPreviewBookItem?,
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    scheme: ColorScheme,
) {
    val radius = blueprint.effectiveRadius
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (activeBook != null) {
            val leadColor = palette.spines[activeBook.spineColorIndex % palette.spines.size]
            val confirmedMeta = buildPreviewConfirmedBookMeta(
                book = activeBook,
                showExcerpt = blueprint.preview.showBookExcerpt,
                excerptMeta = blueprint.preview.entries.firstOrNull()?.meta,
            )
            val heroShape = RoundedCornerShape(maxOf(radius.cardDp, 20).dp)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp),
                shape = heroShape,
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.30f)),
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .border(1.2.dp, palette.accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(2.dp),
                    ) {
                        EditorialBookCoverTile(
                            book = activeBook,
                            motifIndex = 0,
                            coverColor = leadColor,
                            fontFamily = FontFamily.SansSerif,
                            isHero = true,
                            modifier = Modifier
                                .width(70.dp)
                                .height(98.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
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
                            color = scheme.onSurface,
                            fontSize = 19.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (confirmedMeta.isNotBlank()) {
                            Text(
                                text = confirmedMeta,
                                color = scheme.onSurfaceVariant,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            books.forEachIndexed { idx, book ->
                val selected = idx == 0
                val coverColor = palette.spines[book.spineColorIndex % palette.spines.size]
                val tileShape = RoundedCornerShape(14.dp)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = tileShape,
                    color = if (selected) scheme.secondaryContainer else scheme.surface,
                    border = BorderStroke(
                        width = if (selected) 1.2.dp else 0.8.dp,
                        color = if (selected) palette.accent.copy(alpha = 0.6f) else scheme.outlineVariant.copy(alpha = 0.65f),
                    ),
                    tonalElevation = 0.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 3.dp, vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        MiniBookCoverTile(
                            motifIndex = idx,
                            coverColor = coverColor,
                            width = 18.dp,
                            height = 24.dp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = formatBookDisplayTitle(book.title),
                            color = if (selected) palette.accent else scheme.onSurfaceVariant,
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
