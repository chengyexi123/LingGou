package com.linggou.app.feature.project

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun MaterialShelfResultPage(
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    scheme: ColorScheme,
    radius: VisualRadiusTokens,
    modifier: Modifier = Modifier,
) {
    when (blueprint.preview.resultMode) {
        VisualResultMode.SEARCH -> MaterialShelfSearchContent(
            blueprint = blueprint,
            palette = palette,
            scheme = scheme,
            radius = radius,
            modifier = modifier,
        )

        VisualResultMode.STATS -> MaterialShelfStatsContent(
            blueprint = blueprint,
            palette = palette,
            scheme = scheme,
            radius = radius,
            modifier = modifier,
        )

        VisualResultMode.RECORDS -> MaterialShelfRecordsContent(
            blueprint = blueprint,
            palette = palette,
            scheme = scheme,
            radius = radius,
            modifier = modifier,
        )
    }
}

@Composable
private fun MaterialShelfSearchContent(
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    scheme: ColorScheme,
    radius: VisualRadiusTokens,
    modifier: Modifier = Modifier,
) {
    val searchDemo = blueprint.preview.searchDemo
    val books = blueprint.preview.books
    val sampleQuery = searchDemo?.sampleQuery
        ?.trim()
        .orEmpty()
        .ifBlank { books.firstOrNull()?.title?.trim().orEmpty() }
    val matches = materialShelfMatches(sampleQuery, books, searchDemo)
        .ifEmpty {
            searchDemo?.matchedTitles.orEmpty().mapIndexed { order, title ->
                val found = books.indexOfFirst { it.title == title || formatBookDisplayTitle(it.title) == title }
                (if (found >= 0) found else order.coerceIn(0, (books.size - 1).coerceAtLeast(0))) to title
            }
        }
    val hasQuery = sampleQuery.isNotBlank()

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = CircleShape,
            color = scheme.surface,
            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f)),
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (hasQuery) {
                        sampleQuery
                    } else {
                        searchDemo?.queryPlaceholder?.ifBlank { "输入书名关键词" } ?: "输入书名关键词"
                    },
                    color = if (hasQuery) scheme.onSurface else scheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (hasQuery) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        if (matches.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                MaterialShelfStateMark(
                    icon = Icons.Rounded.Search,
                    palette = palette,
                    scheme = scheme,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = searchDemo?.noMatchMessage?.ifBlank { "未找到匹配书名" } ?: "未找到匹配书名",
                    color = scheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "换个关键词，或清空搜索",
                    color = scheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "找到 ${matches.size} 本",
                    color = scheme.onSurfaceVariant,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
                matches.take(3).forEachIndexed { order, (bookIdx, rawTitle) ->
                    MaterialShelfMatchRow(
                        bookIdx = bookIdx,
                        rawTitle = rawTitle,
                        book = books.getOrNull(bookIdx),
                        selected = order == 0,
                        palette = palette,
                        scheme = scheme,
                        radius = radius,
                    )
                }
            }
        }
    }
}

@Composable
private fun MaterialShelfStateMark(
    icon: ImageVector,
    palette: ResolvedPreviewPalette,
    scheme: ColorScheme,
) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(scheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun MaterialShelfMatchRow(
    bookIdx: Int,
    rawTitle: String,
    book: VisualPreviewBookItem?,
    selected: Boolean,
    palette: ResolvedPreviewPalette,
    scheme: ColorScheme,
    radius: VisualRadiusTokens,
) {
    val rowShape = RoundedCornerShape(maxOf(radius.cardDp, 14).dp)
    val coverColor = palette.spines[bookIdx % palette.spines.size]
    val displayTitle = formatBookDisplayTitle(rawTitle)
    val confirmedMeta = book?.let { buildPreviewConfirmedBookMeta(it, false, null) }.orEmpty()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = rowShape,
        color = if (selected) scheme.secondaryContainer else scheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) palette.accent.copy(alpha = 0.45f) else scheme.outlineVariant.copy(alpha = 0.6f),
        ),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniBookCoverTile(
                motifIndex = bookIdx,
                coverColor = coverColor,
                width = 26.dp,
                height = 36.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    color = scheme.onSurface,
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
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = palette.onAccent,
                        modifier = Modifier.size(14.dp),
                    )
                }
            } else {
                Text(
                    text = "›",
                    color = palette.accent,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun MaterialShelfStatsContent(
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    scheme: ColorScheme,
    radius: VisualRadiusTokens,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(maxOf(radius.cardDp, 14).dp)
    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = blueprint.preview.resultHeadline,
            color = scheme.onBackground,
            fontSize = 18.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (blueprint.preview.resultSummary.isNotBlank()) {
            Text(
                text = blueprint.preview.resultSummary,
                color = scheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = scheme.surface,
            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val bars = blueprint.preview.metricBars
                if (bars.isEmpty()) {
                    Text(
                        text = "暂无汇总数据",
                        color = scheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                    )
                } else {
                    bars.forEach { (label, ratio) ->
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = label,
                                    color = scheme.onSurface,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                )
                                Text(
                                    text = "${(ratio * 100).toInt()}%",
                                    color = scheme.onSurfaceVariant,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(scheme.surfaceVariant),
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
        }
    }
}

@Composable
private fun MaterialShelfRecordsContent(
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    scheme: ColorScheme,
    radius: VisualRadiusTokens,
    modifier: Modifier = Modifier,
) {
    val rowShape = RoundedCornerShape(maxOf(radius.cardDp, 14).dp)
    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = blueprint.preview.resultHeadline,
            color = scheme.onBackground,
            fontSize = 18.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (blueprint.preview.resultSummary.isNotBlank()) {
            Text(
                text = blueprint.preview.resultSummary,
                color = scheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        val entries = blueprint.preview.entries.take(3)
        if (entries.isEmpty()) {
            Text(
                text = "暂无记录",
                color = scheme.onSurfaceVariant,
                fontSize = 12.5.sp,
            )
        } else {
            entries.forEach { entry ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    shape = rowShape,
                    color = scheme.surface,
                    border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        ) {
                            Text(
                                text = entry.title,
                                color = scheme.onSurface,
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (entry.meta.isNotBlank()) {
                                Text(
                                    text = entry.meta,
                                    color = scheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (entry.value.isNotBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = scheme.secondaryContainer,
                                tonalElevation = 0.dp,
                            ) {
                                Text(
                                    text = entry.value,
                                    color = palette.accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun materialShelfMatches(
    query: String,
    books: List<VisualPreviewBookItem>,
    searchDemo: VisualPreviewSearchDemo?,
): List<Pair<Int, String>> {
    if (query.isBlank()) return emptyList()
    val fromBooks = books.mapIndexedNotNull { idx, book ->
        val display = formatBookDisplayTitle(book.title)
        if (book.title.contains(query, ignoreCase = true) || display.contains(query, ignoreCase = true)) {
            idx to book.title
        } else {
            null
        }
    }.distinctBy { formatBookDisplayTitle(it.second).lowercase() }
    if (fromBooks.isNotEmpty()) return fromBooks
    return searchDemo?.matchedTitles.orEmpty()
        .filter { it.contains(query, ignoreCase = true) }
        .distinctBy { formatBookDisplayTitle(it).lowercase() }
        .mapIndexed { order, title ->
            val found = books.indexOfFirst { it.title == title || formatBookDisplayTitle(it.title) == title }
            val idx = if (found >= 0) found else order.coerceIn(0, (books.size - 1).coerceAtLeast(0))
            idx to title
        }
        .distinctBy { formatBookDisplayTitle(it.second).lowercase() }
}
