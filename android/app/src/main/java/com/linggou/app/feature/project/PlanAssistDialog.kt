package com.linggou.app.feature.project

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.PlanAssistRequest
import com.linggou.app.core.network.PlanAssistResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val AssistErrorBg = Color(0xFF2D1919)
private val AssistErrorText = Color(0xFFFFB4AB)

internal data class PlanAssistContext(
    val scopeToken: String,
    val fieldKey: String,
    val fieldLabel: String,
    val projectName: String,
    val summary: String,
    val platform: String,
    val durationTag: String,
    val features: List<String>,
    val alternatives: List<String>,
    val currentText: String,
    val isAiConfigured: Boolean,
    val maxChars: Int
)

@Composable
internal fun PlanAssistDialog(
    context: PlanAssistContext,
    repo: LingGouRepository,
    onAdopt: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sessionKey = remember(context.scopeToken, context.fieldKey) {
        "${context.scopeToken}|${context.fieldKey}"
    }
    val scope = rememberCoroutineScope()

    var loading by remember(sessionKey) { mutableStateOf(false) }
    var loadingAi by remember(sessionKey) { mutableStateOf(false) }
    var variant by remember(sessionKey) { mutableIntStateOf(0) }
    var aiRunCount by remember(sessionKey) { mutableIntStateOf(0) }
    var result by remember(sessionKey) { mutableStateOf<PlanAssistResult?>(null) }
    var notice by remember(sessionKey) { mutableStateOf<String?>(null) }
    var isErrorNotice by remember(sessionKey) { mutableStateOf(false) }
    var activeRequestId by remember(sessionKey) { mutableIntStateOf(0) }
    var activeJob by remember(sessionKey) { mutableStateOf<Job?>(null) }

    fun requestSuggestion(targetVariant: Int, allowAi: Boolean) {
        if (loading) return
        val reqId = activeRequestId + 1
        activeRequestId = reqId
        loading = true
        loadingAi = allowAi
        notice = null
        isErrorNotice = false

        val req = PlanAssistRequest(
            field = context.fieldKey,
            name = context.projectName,
            summary = context.summary,
            platform = context.platform,
            durationTag = context.durationTag,
            features = context.features,
            alternatives = context.alternatives,
            current = context.currentText,
            variant = targetVariant,
            allowAi = allowAi
        )

        activeJob = scope.launch {
            try {
                val response = repo.assistPlan(req)
                if (!isActive || reqId != activeRequestId) return@launch
                response.onSuccess { data ->
                    result = data
                    variant = targetVariant
                    if (allowAi) {
                        aiRunCount += 1
                        if (!data.live) {
                            notice = "AI 暂不可用，已自动切回本地建议"
                            isErrorNotice = false
                        }
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    if (allowAi && result != null) {
                        notice = "AI 暂不可用，当前保留本地建议"
                        isErrorNotice = true
                    } else {
                        notice = err.message?.takeIf { it.isNotBlank() } ?: "生成建议失败，请稍后重试"
                        isErrorNotice = true
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (reqId == activeRequestId) {
                    loading = false
                    loadingAi = false
                }
            }
        }
    }

    LaunchedEffect(sessionKey) {
        requestSuggestion(targetVariant = 0, allowAi = false)
    }

    DisposableEffect(sessionKey) {
        onDispose {
            activeRequestId += 1
            activeJob?.cancel()
            activeJob = null
        }
    }

    val adoptText = result?.text?.trim().orEmpty()

    Dialog(
        onDismissRequest = {
            activeRequestId += 1
            activeJob?.cancel()
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            shape = RoundedCornerShape(26.dp),
            color = LingGouColors.CardSolid,
            border = BorderStroke(1.dp, LingGouColors.HairlineInk)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                AssistDialogHeader(
                    fieldLabel = context.fieldLabel,
                    onClose = {
                        activeRequestId += 1
                        activeJob?.cancel()
                        onDismiss()
                    }
                )
                HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 1.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OriginalTextSection(currentText = context.currentText)

                    SuggestionSection(
                        loading = loading,
                        loadingAi = loadingAi,
                        result = result,
                        notice = notice,
                        isErrorNotice = isErrorNotice,
                        maxChars = context.maxChars
                    )

                    AssistModeActions(
                        loading = loading,
                        isAiConfigured = context.isAiConfigured,
                        onNextLocal = {
                            requestSuggestion(targetVariant = variant + 1, allowAi = false)
                        },
                        onAiExpand = {
                            val nextVariant = if (aiRunCount == 0) variant else variant + 1
                            requestSuggestion(targetVariant = nextVariant, allowAi = true)
                        }
                    )
                }

                HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 1.dp)

                AssistDialogFooter(
                    canAdopt = !loading && adoptText.isNotEmpty(),
                    onCancel = {
                        activeRequestId += 1
                        activeJob?.cancel()
                        onDismiss()
                    },
                    onAdopt = {
                        if (adoptText.isNotEmpty()) {
                            onAdopt(adoptText)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AssistDialogHeader(
    fieldLabel: String,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "帮我写 · $fieldLabel",
            color = LingGouColors.EspressoInk,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Box(
            modifier = Modifier
                .size(48.dp)
                .stringersTactilePress(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(LingGouColors.AlmondTile)
                    .border(1.dp, LingGouColors.HairlineInk, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭",
                    tint = LingGouColors.EspressoInk,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun OriginalTextSection(currentText: String) {
    val trimmed = currentText.trim()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "当前原文",
            color = LingGouColors.WarmTaupe,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(LingGouColors.AlmondTile)
                .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Text(
                text = trimmed.ifEmpty { "当前为空，采纳后将填入建议内容" },
                color = if (trimmed.isEmpty()) LingGouColors.WarmTaupe else LingGouColors.EspressoInk,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
private fun SuggestionSection(
    loading: Boolean,
    loadingAi: Boolean,
    result: PlanAssistResult?,
    notice: String?,
    isErrorNotice: Boolean,
    maxChars: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "建议内容",
                color = LingGouColors.EspressoInk,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (result != null && !loading) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (result.live) LingGouColors.JadeWash else LingGouColors.AlmondTile
                        )
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (result.live) "AI 生成" else "本地规则",
                        color = if (result.live) LingGouColors.JadeSignal else LingGouColors.WarmTaupe,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (notice != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isErrorNotice) AssistErrorBg else LingGouColors.AlmondTile)
                    .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isErrorNotice) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(LingGouColors.JadeSignal)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = notice,
                    color = if (isErrorNotice) AssistErrorText else LingGouColors.EspressoInk,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(LingGouColors.PorcelainBase)
                .border(1.dp, LingGouColors.HairlineInk, RoundedCornerShape(18.dp))
                .padding(14.dp)
        ) {
            when {
                loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = LingGouColors.EspressoInk,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (loadingAi) "正在请求 AI 扩写…" else "正在生成本地建议…",
                            color = LingGouColors.WarmTaupe,
                            fontSize = 13.sp
                        )
                    }
                }
                result != null -> {
                    val trimmed = result.text.trim()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = trimmed.ifEmpty { "未生成可用内容，可点击换一版重试" },
                            color = if (trimmed.isEmpty()) LingGouColors.WarmTaupe else LingGouColors.EspressoInk,
                            fontSize = 14.sp,
                            lineHeight = 22.sp
                        )
                        if (trimmed.length > maxChars) {
                            Text(
                                text = "当前共 ${trimmed.length} 字，采纳时将保留前 $maxChars 字",
                                color = LingGouColors.WarmTaupe,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
                else -> {
                    Text(
                        text = "暂无建议，可点击换一版重新生成",
                        color = LingGouColors.WarmTaupe,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistModeActions(
    loading: Boolean,
    isAiConfigured: Boolean,
    onNextLocal: () -> Unit,
    onAiExpand: () -> Unit
) {
    val localContent = if (loading) LingGouColors.WarmTaupe else LingGouColors.EspressoInk
    val aiBg = if (loading) LingGouColors.AlmondTile else LingGouColors.ActivePillFill
    val aiIcon = if (loading) LingGouColors.WarmTaupe else LingGouColors.JadeSignal
    val aiText = if (loading) LingGouColors.WarmTaupe else LingGouColors.EspressoInk

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .background(LingGouColors.AlmondTile)
                    .border(1.dp, LingGouColors.HairlineInk, CircleShape)
                    .stringersTactilePress(enabled = !loading, onClick = onNextLocal)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = localContent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "换一版",
                    color = localContent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isAiConfigured) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(CircleShape)
                        .background(aiBg)
                        .border(1.dp, LingGouColors.HairlineInk, CircleShape)
                        .stringersTactilePress(enabled = !loading, onClick = onAiExpand)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = aiIcon,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "AI 扩写",
                        color = aiText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Text(
            text = if (isAiConfigured) {
                "点击「AI 扩写」会发送项目摘要、首版功能、候选名称和本项文字；默认仅用本地规则，不自动联网。"
            } else {
                "当前仅使用本地规则。如需 AI 扩写，可前往「我的」配置 AI 接口。"
            },
            color = LingGouColors.WarmTaupe,
            fontSize = 11.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun AssistDialogFooter(
    canAdopt: Boolean,
    onCancel: () -> Unit,
    onAdopt: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = onCancel,
            shape = CircleShape,
            border = BorderStroke(1.dp, LingGouColors.HairlineInk),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = LingGouColors.AlmondTile,
                contentColor = LingGouColors.EspressoInk
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            modifier = Modifier.weight(0.8f).height(52.dp)
        ) {
            Text("取消", fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }

        ApricotPrimaryButton(
            text = "采纳到草稿",
            onClick = onAdopt,
            enabled = canAdopt,
            modifier = Modifier.weight(1.2f)
        )
    }
}
