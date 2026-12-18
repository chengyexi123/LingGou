package com.linggou.app.feature.profile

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.LiquidGlassCircleButton
import com.linggou.app.core.designsystem.LiquidGlassPillButton
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.AiTestResponseDto
import com.linggou.app.core.network.LingGouRepository
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

internal data class AiProviderPreset(
    val name: String,
    val baseUrl: String,
    val defaultModel: String,
    val suggestedModels: List<String>,
)

internal val AiPresets = listOf(
    AiProviderPreset(
        name = "DeepSeek",
        baseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-flash",
        suggestedModels = listOf("deepseek-flash", "deepseek-v4-pro", "deepseek-chat", "deepseek-reasoner"),
    ),
    AiProviderPreset(
        name = "OpenAI",
        baseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        suggestedModels = listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini"),
    ),
    AiProviderPreset(
        name = "硅基流动",
        baseUrl = "https://api.siliconflow.cn/v1",
        defaultModel = "Qwen/Qwen2.5-72B-Instruct",
        suggestedModels = listOf("Qwen/Qwen2.5-72B-Instruct", "deepseek-ai/DeepSeek-V3"),
    ),
    AiProviderPreset(
        name = "智谱 GLM",
        baseUrl = "https://open.bigmodel.cn/api/paas/v4",
        defaultModel = "glm-4-flash",
        suggestedModels = listOf("glm-4-flash", "glm-4-plus", "glm-4v-flash"),
    ),
    AiProviderPreset(
        name = "Gemini 兼容",
        baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
        defaultModel = "gemini-2.5-flash",
        suggestedModels = listOf("gemini-2.5-flash", "gemini-2.5-pro"),
    ),
    AiProviderPreset(
        name = "Ollama 本地",
        baseUrl = "http://10.0.2.2:11434/v1",
        defaultModel = "qwen2.5:7b",
        suggestedModels = listOf("qwen2.5:7b", "llama3.1:8b"),
    ),
    AiProviderPreset(
        name = "自定义",
        baseUrl = "",
        defaultModel = "gpt-4o-mini",
        suggestedModels = emptyList(),
    ),
)

@Composable
fun AiApiSettingsScreen(
    repo: LingGouRepository,
    session: SessionState,
    hazeState: HazeState,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()

    var aiEnabled by remember(session.aiEnabled) { mutableStateOf(session.aiEnabled) }
    var selectedProvider by remember(session.aiProvider) { mutableStateOf(session.aiProvider) }
    var baseUrl by remember(session.aiBaseUrl) { mutableStateOf(session.aiBaseUrl) }
    var apiKey by remember(session.aiApiKey) { mutableStateOf(session.aiApiKey) }
    var model by remember(session.aiModel) { mutableStateOf(session.aiModel) }
    var visionModel by remember(session.aiVisionModel) { mutableStateOf(session.aiVisionModel) }

    var showKey by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<AiTestResponseDto?>(null) }
    var fetchedModels by remember { mutableStateOf<List<String>>(emptyList()) }

    val activePreset = AiPresets.firstOrNull { it.name == selectedProvider } ?: AiPresets.last()
    val modelChoices = (fetchedModels + activePreset.suggestedModels)
        .filter { it.isNotBlank() }
        .distinct()

    Column(modifier = Modifier.fillMaxSize()) {
        // Pinned dark liquid glass header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiquidGlassCircleButton(
                    hazeState = hazeState,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack,
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "AI 接口配置",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = LingGouColors.EspressoInk,
                    )
                    Text(
                        text = "手机直连 OpenAI 兼容协议 · 无需电脑",
                        fontSize = 11.sp,
                        color = LingGouColors.WarmTaupe,
                    )
                }
            }

            val isLive = aiEnabled && baseUrl.isNotBlank() && (
                apiKey.isNotBlank() ||
                    baseUrl.contains("10.0.2.2") ||
                    baseUrl.contains("127.0.0.1") ||
                    baseUrl.contains("localhost")
                )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isLive) LingGouColors.JadeWash else LingGouColors.AlmondTile)
                    .border(
                        0.8.dp,
                        if (isLive) LingGouColors.JadeSignal.copy(alpha = 0.5f) else LingGouColors.HairlineInk,
                        CircleShape,
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = if (isLive) "● 实时 API" else "○ 本地兜底",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isLive) LingGouColors.JadeSignal else LingGouColors.WarmTaupe,
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 6.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Card 1: Enable switch + Provider presets
            item {
                PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "启用自定义大模型 API",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LingGouColors.EspressoInk,
                                )
                                Text(
                                    text = "开启后手机 4G/5G 直接请求你的模型接口，彻底摆脱电脑",
                                    fontSize = 12.sp,
                                    color = LingGouColors.WarmTaupe,
                                )
                            }
                            Switch(
                                checked = aiEnabled,
                                onCheckedChange = { aiEnabled = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = LingGouColors.OnPrimaryInk,
                                    checkedTrackColor = LingGouColors.JadeSignal,
                                    uncheckedThumbColor = LingGouColors.WarmTaupe,
                                    uncheckedTrackColor = LingGouColors.AlmondTile,
                                ),
                            )
                        }

                        Text(
                            text = "快速选择开源生态预设",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LingGouColors.WarmTaupe,
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AiPresets.forEach { preset ->
                                val selected = preset.name == selectedProvider
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) LingGouColors.ActivePillFill else LingGouColors.AlmondTile)
                                        .border(
                                            0.8.dp,
                                            if (selected) Color(0x45FFFFFF) else LingGouColors.HairlineInk,
                                            CircleShape,
                                        )
                                        .clickable {
                                            selectedProvider = preset.name
                                            if (preset.baseUrl.isNotEmpty()) {
                                                baseUrl = preset.baseUrl
                                            }
                                            model = preset.defaultModel
                                            testResult = null
                                        }
                                        .padding(horizontal = 13.dp, vertical = 7.dp),
                                ) {
                                    Text(
                                        text = preset.name,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) Color.White else LingGouColors.WarmTaupe,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Card 2: Base URL + API Key + Model ID
            item {
                PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "接口凭证配置",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = LingGouColors.EspressoInk,
                        )

                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = {
                                baseUrl = it
                                testResult = null
                            },
                            label = { Text("API Base URL") },
                            placeholder = { Text("https://api.deepseek.com/v1") },
                            supportingText = { Text("支持任何 OpenAI 兼容中转站或本地 Ollama，通常以 /v1 结尾") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )

                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = {
                                apiKey = it
                                testResult = null
                            },
                            label = { Text("API Key") },
                            placeholder = { Text("sk-...") },
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showKey) "隐藏 Key" else "显示 Key",
                                        tint = LingGouColors.WarmTaupe,
                                    )
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )

                        OutlinedTextField(
                            value = model,
                            onValueChange = { model = it },
                            label = { Text("文本模型 ID") },
                            placeholder = { Text("deepseek-flash / deepseek-v4-pro / 自定义模型") },
                            supportingText = { Text("支持直接输入任意 OpenAI 兼容模型 ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )

                        if (modelChoices.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                modelChoices.take(15).forEach { mId ->
                                    val sel = model == mId
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (sel) LingGouColors.ActivePillFill else LingGouColors.AlmondTile)
                                            .border(
                                                0.7.dp,
                                                if (sel) Color(0x45FFFFFF) else LingGouColors.HairlineInk,
                                                CircleShape,
                                            )
                                            .clickable { model = mId }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = mId,
                                            fontSize = 11.sp,
                                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (sel) Color.White else LingGouColors.WarmTaupe,
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = visionModel,
                            onValueChange = { visionModel = it },
                            label = { Text("视觉模型 ID（选填）") },
                            placeholder = { Text("留空则自动复用上方文本模型") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )
                    }
                }
            }

            // Card 3: Connection Test & Live Model Pull
            item {
                PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "连通性测试",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = LingGouColors.EspressoInk,
                            )
                            if (testing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = LingGouColors.JadeSignal,
                                )
                            }
                        }

                        LiquidGlassPillButton(
                            hazeState = hazeState,
                            text = if (testing) "正在探活 /models..." else "测试连通性并拉取模型",
                            leadingIcon = Icons.Rounded.AutoAwesome,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (testing) return@LiquidGlassPillButton
                                scope.launch {
                                    testing = true
                                    repo.testAiConnection(baseUrl, apiKey, model)
                                        .onSuccess { res ->
                                            testResult = res
                                            if (res.models.isNotEmpty()) {
                                                fetchedModels = res.models
                                                if (model.isBlank()) {
                                                    model = res.models.first()
                                                }
                                            }
                                            if (res.ok && !aiEnabled) {
                                                aiEnabled = true
                                            }
                                        }
                                        .onFailure { err ->
                                            testResult = AiTestResponseDto(
                                                ok = false,
                                                message = err.message ?: "请求测试失败，请检查后端连接",
                                            )
                                        }
                                    testing = false
                                }
                            },
                        )

                        testResult?.let { res ->
                            val bannerBg = if (res.ok) LingGouColors.JadeWash else LingGouColors.DangerSignal.copy(alpha = 0.14f)
                            val bannerFg = if (res.ok) LingGouColors.JadeSignal else LingGouColors.DangerSignal
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(bannerBg)
                                    .border(0.8.dp, bannerFg.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (res.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = bannerFg,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (res.ok) "连接正常 (${res.latencyMs}ms)" else "连接失败",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = bannerFg,
                                    )
                                    Text(
                                        text = res.message,
                                        fontSize = 11.sp,
                                        color = LingGouColors.EspressoInk,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ApricotPrimaryButton(
                        text = if (saving) "保存中..." else "保存 AI 接口配置",
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                saving = true
                                repo.sessionStore.saveAiConfig(
                                    enabled = aiEnabled,
                                    provider = selectedProvider,
                                    baseUrl = baseUrl,
                                    apiKey = apiKey,
                                    model = model,
                                    visionModel = visionModel,
                                )
                                saving = false
                                onShowMessage(
                                    if (aiEnabled) "已保存并启用「$selectedProvider · $model」"
                                    else "已保存配置（当前为本地兜底模式）",
                                )
                            }
                        },
                    )
                    Text(
                        text = "生效范围：界面设计「AI 选方案」、规划书辅助、画廊「AI 深度拆解」、选题「AI 换思路」、工作台「AI 自动编排」。官方 DeepSeek 新模型自动关闭思考模式以降低延迟；未填 Key 或超时会自动降级本地兜底。",
                        fontSize = 11.sp,
                        color = LingGouColors.WarmTaupe,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}
