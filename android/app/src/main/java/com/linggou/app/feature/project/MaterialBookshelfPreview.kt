package com.linggou.app.feature.project

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val MaterialShelfContentHeight = 280.dp

/**
 * 静态 Material 书架设计稿：只读排版，不包含点击、输入、导航或业务状态。
 * [pageIndex] 仅由外部传入，0 / 1 / 2 分别对应 [VisualDesignBlueprint.pages] 的三页。
 */
@Composable
internal fun MaterialBookshelfStaticPreview(
    blueprint: VisualDesignBlueprint,
    pageIndex: Int,
    modifier: Modifier = Modifier,
) {
    val style = blueprint.style
    val palette = resolvePreviewPalette(style)
    val darkTheme = style.isDarkCanvas
    val scheme = materialPreviewColorScheme(palette, darkTheme)
    val radius = blueprint.effectiveRadius
    val frameShape = RoundedCornerShape(radius.cardDp.coerceIn(20, 28).dp)
    val pages = blueprint.pages
    val activePage = pageIndex.coerceIn(0, 2)
    val homeLabel = pages.getOrNull(0)?.tabLabel?.ifBlank { "书架" } ?: "书架"
    val searchPlaceholder = blueprint.preview.searchDemo?.queryPlaceholder?.ifBlank { "搜索书名" } ?: "搜索书名"
    val hasSearch = pages.size >= 3 && blueprint.preview.resultMode == VisualResultMode.SEARCH

    MaterialPreviewTheme(palette = palette, darkTheme = darkTheme) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = frameShape,
            color = scheme.background,
            contentColor = scheme.onBackground,
            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = if (darkTheme) 0.9f else 0.7f)),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                MaterialShelfHeader(
                    title = homeLabel,
                    searchPlaceholder = searchPlaceholder,
                    showSearchEntry = activePage == 0 && hasSearch,
                    scheme = scheme,
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MaterialShelfContentHeight),
                ) {
                    val pageModifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                    when (activePage) {
                        0 -> MaterialShelfHomePage(
                            blueprint = blueprint,
                            palette = palette,
                            scheme = scheme,
                            darkTheme = darkTheme,
                            modifier = pageModifier,
                        )

                        1 -> MaterialShelfActionPage(
                            blueprint = blueprint,
                            palette = palette,
                            scheme = scheme,
                            radius = radius,
                            modifier = pageModifier,
                        )

                        else -> MaterialShelfResultPage(
                            blueprint = blueprint,
                            palette = palette,
                            scheme = scheme,
                            radius = radius,
                            modifier = pageModifier,
                        )
                    }
                }

                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.7f), thickness = 0.8.dp)
                MaterialShelfStaticDock(
                    pages = pages,
                    activePage = activePage,
                    resultMode = blueprint.preview.resultMode,
                    scheme = scheme,
                )
            }
        }
    }
}

@Composable
private fun MaterialShelfHeader(
    title: String,
    searchPlaceholder: String,
    showSearchEntry: Boolean,
    scheme: ColorScheme,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            color = scheme.onBackground,
            fontSize = 27.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )

        if (showSearchEntry) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                shape = CircleShape,
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = searchPlaceholder,
                        color = scheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MaterialShelfStaticDock(
    pages: List<VisualPageSpec>,
    activePage: Int,
    resultMode: VisualResultMode,
    scheme: ColorScheme,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .background(scheme.surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        pages.take(3).forEachIndexed { idx, page ->
            val selected = idx == activePage
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(32.dp)
                        .clip(CircleShape)
                        .background(if (selected) scheme.secondaryContainer else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = materialShelfNavIcon(idx, resultMode, selected),
                        contentDescription = null,
                        tint = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = page.tabLabel,
                    color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun materialShelfNavIcon(
    index: Int,
    resultMode: VisualResultMode,
    selected: Boolean,
): ImageVector = when (index) {
    0 -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    1 -> if (selected) Icons.Rounded.Edit else Icons.Outlined.Edit
    else -> when (resultMode) {
        VisualResultMode.SEARCH -> if (selected) Icons.Rounded.Search else Icons.Outlined.Search
        VisualResultMode.STATS -> if (selected) Icons.Rounded.GridView else Icons.Outlined.GridView
        VisualResultMode.RECORDS -> if (selected) Icons.Rounded.Description else Icons.Outlined.Description
    }
}
