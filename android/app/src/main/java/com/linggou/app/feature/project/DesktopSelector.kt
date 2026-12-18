package com.linggou.app.feature.project

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.stringersTactilePress

private const val DESKTOP_AUTO_STACK = "自动推荐"
private const val DESKTOP_DEFAULT_SYSTEM = "跨平台"
private const val DESKTOP_HEADER_SYSTEM = "目标系统："
private const val DESKTOP_HEADER_STACK = "桌面技术栈："

private data class DesktopHeaderSelection(
    val system: String,
    val stack: String,
)

/**
 * 仅去掉 withDesktopSelection 写入的首部两行，老师原始技术要求正文原样保留。
 */
internal fun stripDesktopSelectionHeader(tech: String): String {
    val firstBreak = tech.indexOf('\n')
    if (firstBreak <= 0) return tech

    val firstLine = tech.substring(0, firstBreak).removeSuffix("\r")
    if (!firstLine.startsWith(DESKTOP_HEADER_SYSTEM)) return tech

    val secondStart = firstBreak + 1
    val secondBreak = tech.indexOf('\n', secondStart)
    val secondEnd = if (secondBreak < 0) tech.length else secondBreak
    val secondLine = tech.substring(secondStart, secondEnd).removeSuffix("\r")
    if (!secondLine.startsWith(DESKTOP_HEADER_STACK)) return tech

    return if (secondBreak < 0) "" else tech.substring(secondBreak + 1)
}

private fun readDesktopHeader(tech: String): DesktopHeaderSelection? {
    val firstBreak = tech.indexOf('\n')
    if (firstBreak <= 0) return null

    val firstLine = tech.substring(0, firstBreak).removeSuffix("\r")
    if (!firstLine.startsWith(DESKTOP_HEADER_SYSTEM)) return null

    val secondStart = firstBreak + 1
    val secondBreak = tech.indexOf('\n', secondStart)
    val secondEnd = if (secondBreak < 0) tech.length else secondBreak
    val secondLine = tech.substring(secondStart, secondEnd).removeSuffix("\r")
    if (!secondLine.startsWith(DESKTOP_HEADER_STACK)) return null

    return DesktopHeaderSelection(
        system = firstLine.removePrefix(DESKTOP_HEADER_SYSTEM).trim(),
        stack = secondLine.removePrefix(DESKTOP_HEADER_STACK).trim(),
    )
}

private fun desktopStackConflict(system: String, stack: String): String? {
    val normalizedSystem = system.trim()
    val normalizedStack = stack.trim()
    val lowerStack = normalizedStack.lowercase()
    if (lowerStack.contains("wpf") && !normalizedSystem.equals("Windows", ignoreCase = true)) {
        return "C# + WPF 仅支持 Windows，请改选 Windows 或其他技术栈。"
    }
    if (lowerStack.contains("swiftui") && !normalizedSystem.equals("macOS", ignoreCase = true)) {
        return "Swift + SwiftUI 仅支持 macOS，请改选 macOS 或其他技术栈。"
    }
    return null
}

@Composable
internal fun DesktopSelectorRow(
    tech: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = remember(tech) { desktopSpec(tech) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(LingGouColors.AlmondTile)
            .border(0.8.dp, LingGouColors.HairlineInk, shape)
            .stringersTactilePress(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "目标系统 · 技术栈",
                fontSize = 11.sp,
                color = LingGouColors.WarmTaupe,
                maxLines = 1,
            )
            Text(
                text = "${spec.os} · ${spec.stack}",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = LingGouColors.EspressoInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "选择目标系统与技术栈",
            tint = LingGouColors.WarmTaupe,
            modifier = Modifier.size(18.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DesktopSelectorSheet(
    initialTech: String,
    maxChars: Int,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val header = remember(initialTech) { readDesktopHeader(initialTech) }
    val defaultSystem = remember {
        desktopSystems.firstOrNull { it == DESKTOP_DEFAULT_SYSTEM }
            ?: desktopSystems.firstOrNull()
            ?: DESKTOP_DEFAULT_SYSTEM
    }
    val autoStack = remember {
        desktopStacks.firstOrNull { it == DESKTOP_AUTO_STACK } ?: DESKTOP_AUTO_STACK
    }
    val stackOptions = remember {
        if (desktopStacks.any { it == DESKTOP_AUTO_STACK }) {
            desktopStacks
        } else {
            listOf(DESKTOP_AUTO_STACK) + desktopStacks
        }
    }

    val detectedSystem = remember(initialTech) {
        desktopSpec(initialTech).os.takeIf { it in desktopSystems } ?: defaultSystem
    }
    var selectedSystem by remember(initialTech) {
        mutableStateOf(
            if (header != null) {
                header.system.takeIf { it in desktopSystems } ?: defaultSystem
            } else {
                detectedSystem
            },
        )
    }
    var selectedStack by remember(initialTech) {
        mutableStateOf(
            header?.stack?.takeIf { it in stackOptions } ?: autoStack,
        )
    }
    var customStack by remember(initialTech) {
        mutableStateOf(
            header?.stack?.takeIf { it.isNotBlank() && it !in stackOptions }.orEmpty(),
        )
    }

    val activeStack = customStack.trim().ifBlank { selectedStack }
    val previewTech = remember(initialTech, selectedSystem, activeStack) {
        withDesktopSelection(initialTech, selectedSystem, activeStack)
    }
    val previewSpec = remember(previewTech) { desktopSpec(previewTech) }
    val effectiveSummary = remember(activeStack, previewSpec) {
        buildString {
            append(activeStack)
            append(" · ")
            append(previewSpec.os)
            if (previewSpec.stack.isNotBlank() && previewSpec.stack != activeStack) {
                append(" · ")
                append(previewSpec.stack)
            }
        }
    }

    val conflict = remember(selectedSystem, activeStack, previewSpec) {
        desktopStackConflict(selectedSystem, activeStack)
            ?: desktopStackConflict(previewSpec.os, previewSpec.stack)
    }
    val overLimit = previewTech.length > maxChars
    val canConfirm = conflict == null && !overLimit
    val errorText = conflict ?: if (overLimit) {
        "加入桌面设置后共 ${previewTech.length} 字，超过 $maxChars 字上限。请精简技术要求正文，系统不会自动截断老师要求。"
    } else {
        null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99000000))
                .imePadding()
                .statusBarsPadding(),
        ) {
            val sheetMaxHeight = minOf(maxHeight * 0.9f, 640.dp)
            val sheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = sheetMaxHeight)
                        .clip(sheetShape)
                        .background(LingGouColors.PorcelainBase)
                        .border(1.dp, LingGouColors.HairlineInk, sheetShape)
                        .navigationBarsPadding(),
                ) {
                    DesktopSheetHeader(onDismiss = onDismiss)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                    Text(
                        text = "选择目标系统和桌面技术栈。确认后会写入规划草稿的技术要求，老师要求正文保持原样。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = LingGouColors.WarmTaupe,
                    )

                    Text(
                        text = "目标系统",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.WarmTaupe,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        desktopSystems.forEach { system ->
                            DesktopOptionChip(
                                label = system,
                                selected = selectedSystem == system,
                                onClick = { selectedSystem = system },
                            )
                        }
                    }

                    Text(
                        text = "桌面技术栈",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LingGouColors.WarmTaupe,
                    )
                    Text(
                        text = effectiveSummary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = LingGouColors.MutedTaupe,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        stackOptions.forEach { stack ->
                            DesktopOptionChip(
                                label = stack,
                                selected = customStack.isBlank() && selectedStack == stack,
                                onClick = {
                                    selectedStack = stack
                                    customStack = ""
                                },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = customStack,
                        onValueChange = { customStack = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("自定义技术栈（选填）", fontSize = 12.sp) },
                        placeholder = {
                            Text(
                                text = "如 Flutter Desktop、Unity；留空则沿用上方选项",
                                fontSize = 12.sp,
                                color = LingGouColors.MutedTaupe,
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LingGouColors.EspressoInk,
                            unfocusedTextColor = LingGouColors.EspressoInk,
                            focusedContainerColor = LingGouColors.AlmondTile,
                            unfocusedContainerColor = LingGouColors.AlmondTile,
                            cursorColor = LingGouColors.EspressoInk,
                            focusedBorderColor = LingGouColors.EspressoInk,
                            unfocusedBorderColor = LingGouColors.WarmTaupe.copy(alpha = 0.35f),
                            focusedPlaceholderColor = LingGouColors.MutedTaupe,
                            unfocusedPlaceholderColor = LingGouColors.MutedTaupe,
                        ),
                    )

                    Spacer(Modifier.height(2.dp))
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "技术要求共 ${previewTech.length}/$maxChars 字",
                        fontSize = 11.sp,
                        color = if (overLimit) LingGouColors.DangerSignal else LingGouColors.MutedTaupe,
                    )
                    if (errorText != null) {
                        Text(
                            text = errorText,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = LingGouColors.DangerSignal,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .stringersTactilePress(onClick = onDismiss)
                                .clip(CircleShape)
                                .background(LingGouColors.AlmondTile)
                                .border(1.dp, LingGouColors.HairlineInk, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "取消",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = LingGouColors.EspressoInk,
                                maxLines = 1,
                            )
                        }
                        ApricotPrimaryButton(
                            text = "确认应用",
                            enabled = canConfirm,
                            modifier = Modifier.weight(1f),
                            onClick = { if (canConfirm) onConfirm(previewTech) },
                        )
                    }
                }
            }
        }
    }
}
}

@Composable
private fun DesktopSheetHeader(onDismiss: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(LingGouColors.WarmTaupe.copy(alpha = 0.45f)),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "桌面系统与技术栈",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = LingGouColors.EspressoInk,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .stringersTactilePress(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭桌面选择器",
                    tint = LingGouColors.WarmTaupe,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun DesktopOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .stringersTactilePress(onClick = onClick)
            .clip(CircleShape)
            .background(if (selected) LingGouColors.ActivePillFill else LingGouColors.ChipUnselectedBg)
            .border(
                width = 0.8.dp,
                color = if (selected) Color(0x45FFFFFF) else LingGouColors.HairlineInk,
                shape = CircleShape,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else LingGouColors.WarmTaupe,
            maxLines = 1,
        )
    }
}
