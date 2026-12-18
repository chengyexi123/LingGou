package com.linggou.app.feature.project

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun MaterialShelfActionPage(
    blueprint: VisualDesignBlueprint,
    palette: ResolvedPreviewPalette,
    scheme: ColorScheme,
    radius: VisualRadiusTokens,
    modifier: Modifier = Modifier,
) {
    val inputShape = RoundedCornerShape(maxOf(radius.inputDp, 12).dp)
    val buttonShape = RoundedCornerShape(maxOf(radius.buttonDp, 16).dp)
    val sampleTitle = blueprint.preview.books
        .firstOrNull()
        ?.let { cleanDesignLine(it.title) }
        ?.takeIf { it.isNotEmpty() }
        ?.take(32)
        ?: blueprint.preview.actionInputPlaceholder

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = blueprint.preview.actionPrompt,
            color = scheme.onBackground,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        MaterialShelfFieldSample(
            label = blueprint.preview.actionInputLabel,
            value = sampleTitle,
            scheme = scheme,
            shape = inputShape,
        )

        val tags = blueprint.preview.quickTags.take(3)
        if (blueprint.preview.showQuickTags && tags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tags.forEachIndexed { idx, tag ->
                    val selected = idx == 0
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        shape = CircleShape,
                        color = if (selected) scheme.secondaryContainer else scheme.surface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) palette.accent.copy(alpha = 0.5f) else scheme.outlineVariant,
                        ),
                        tonalElevation = 0.dp,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tag,
                                color = if (selected) palette.accent else scheme.onSurfaceVariant,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))
        MaterialShelfPrimaryCta(
            label = blueprint.preview.actionSubmitLabel,
            scheme = scheme,
            shape = buttonShape,
        )
    }
}

@Composable
private fun MaterialShelfFieldSample(
    label: String,
    value: String,
    scheme: ColorScheme,
    shape: RoundedCornerShape,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, scheme.outline),
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = value,
                    color = scheme.onSurface,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp)
                .offset(y = (-8).dp),
            shape = RoundedCornerShape(4.dp),
            color = scheme.background,
            tonalElevation = 0.dp,
        ) {
            Text(
                text = label,
                color = scheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun MaterialShelfPrimaryCta(
    label: String,
    scheme: ColorScheme,
    shape: RoundedCornerShape,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp),
        shape = shape,
        color = scheme.primary,
        contentColor = scheme.onPrimary,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = scheme.onPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}
