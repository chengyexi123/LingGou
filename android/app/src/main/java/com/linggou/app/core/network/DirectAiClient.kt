package com.linggou.app.core.network

import android.content.Context
import android.util.Base64
import com.linggou.app.core.local.DEFAULT_DEEPSEEK_MODEL
import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.local.SessionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.net.SocketTimeoutException
import java.net.URI
import java.util.concurrent.TimeUnit

internal const val OFFICIAL_DEEPSEEK_HOST = "api.deepseek.com"
internal val OFFICIAL_DEEPSEEK_NEW_MODELS: Set<String> = setOf(
    "deepseek-flash",
    "deepseek-v4-pro",
)

internal fun shouldDisableDeepSeekThinking(baseUrl: String, model: String): Boolean {
    val cleanModel = model.trim().lowercase()
    if (cleanModel !in OFFICIAL_DEEPSEEK_NEW_MODELS) return false
    val uri = runCatching { URI(baseUrl.trim()) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase().orEmpty()
    val host = uri.host?.lowercase().orEmpty()
    return scheme == "https" && host == OFFICIAL_DEEPSEEK_HOST
}

internal fun buildChatJsonPayload(
    baseUrl: String,
    model: String,
    userContent: JsonElement,
): String {
    val resolvedModel = model.trim().ifBlank { DEFAULT_DEEPSEEK_MODEL }
    return buildJsonObject {
        put("model", resolvedModel)
        put("temperature", 0.4)
        put("response_format", buildJsonObject { put("type", "json_object") })
        if (shouldDisableDeepSeekThinking(baseUrl, resolvedModel)) {
            put("thinking", buildJsonObject { put("type", "disabled") })
        }
        put(
            "messages",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("role", "system")
                        put("content", "Always output strict valid JSON only.")
                    },
                )
                add(
                    buildJsonObject {
                        put("role", "user")
                        put("content", userContent)
                    },
                )
            },
        )
    }.toString()
}

@Serializable
data class PlannedTaskSeed(
    val title: String,
    val priority: String = "MVP",
    val assigneeType: String = "AGENT",
    val assigneeLabel: String = "UI Agent",
    val agentBrief: String? = null,
)

class DirectAiClient(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun normalizeBaseUrl(raw: String): String {
        return raw.trim()
            .trimEnd('/')
            .replace(Regex("/chat/completions$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("/models$", RegexOption.IGNORE_CASE), "")
            .trimEnd('/')
    }

    private fun isLocalEndpoint(baseUrl: String): Boolean {
        return Regex("^https?://(localhost|127\\.0\\.0\\.1|10\\.0\\.2\\.2)(:\\d+)?", RegexOption.IGNORE_CASE)
            .containsMatchIn(baseUrl)
    }

    suspend fun testConnection(
        baseUrl: String,
        apiKey: String,
        model: String,
    ): AiTestResponseDto = withContext(Dispatchers.IO) {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val cleanKey = apiKey.trim()
        val fallbackModel = model.trim().ifBlank { "gpt-4o-mini" }

        if (cleanBase.isBlank() || (!cleanBase.startsWith("http://") && !cleanBase.startsWith("https://"))) {
            return@withContext AiTestResponseDto(
                ok = false,
                message = "请填写以 http:// 或 https:// 开头的 API Base URL",
                endpoint = cleanBase,
            )
        }
        if (cleanKey.isBlank() && !isLocalEndpoint(cleanBase)) {
            return@withContext AiTestResponseDto(
                ok = false,
                message = "请填写 API Key（手机直连公网大模型接口必须提供 Key）",
                endpoint = cleanBase,
            )
        }

        val start = System.currentTimeMillis()
        try {
            val reqBuilder = Request.Builder().url("$cleanBase/models").get()
            if (cleanKey.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $cleanKey")
            }
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val latency = (System.currentTimeMillis() - start).toInt()
                val bodyStr = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val models = runCatching {
                        val root = json.parseToJsonElement(bodyStr).jsonObject
                        root["data"]?.jsonArray
                            ?.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull }
                            ?.filter { it.isNotBlank() }
                            ?.take(60)
                            ?: emptyList()
                    }.getOrDefault(emptyList())
                    return@withContext AiTestResponseDto(
                        ok = true,
                        latencyMs = latency,
                        models = models,
                        message = if (models.isNotEmpty()) {
                            "手机直连成功，已拉取 ${models.size} 个模型"
                        } else {
                            "手机直连成功，接口鉴权通过"
                        },
                        endpoint = cleanBase,
                    )
                }

                if (resp.code in listOf(404, 405, 501)) {
                    val pingPayload = buildJsonObject {
                        put("model", fallbackModel)
                        put("max_tokens", 8)
                        if (shouldDisableDeepSeekThinking(cleanBase, fallbackModel)) {
                            put("thinking", buildJsonObject { put("type", "disabled") })
                        }
                        put(
                            "messages",
                            buildJsonArray {
                                add(
                                    buildJsonObject {
                                        put("role", "user")
                                        put("content", "ping")
                                    },
                                )
                            },
                        )
                    }.toString()
                    val chatReq = Request.Builder()
                        .url("$cleanBase/chat/completions")
                        .apply {
                            if (cleanKey.isNotBlank()) header("Authorization", "Bearer $cleanKey")
                        }
                        .post(pingPayload.toRequestBody(jsonMedia))
                        .build()
                    client.newCall(chatReq).execute().use { chatResp ->
                        val chatLatency = (System.currentTimeMillis() - start).toInt()
                        val chatBody = chatResp.body?.string().orEmpty()
                        if (chatResp.isSuccessful) {
                            return@withContext AiTestResponseDto(
                                ok = true,
                                latencyMs = chatLatency,
                                models = listOf(fallbackModel),
                                message = "手机直连成功（该中转不支持拉取列表，已通过对话探活）",
                                endpoint = cleanBase,
                            )
                        }
                        return@withContext AiTestResponseDto(
                            ok = false,
                            latencyMs = chatLatency,
                            message = "HTTP ${chatResp.code}: ${chatBody.take(140).ifBlank { "探活失败" }}",
                            endpoint = cleanBase,
                        )
                    }
                }

                AiTestResponseDto(
                    ok = false,
                    latencyMs = latency,
                    message = "HTTP ${resp.code}: ${bodyStr.take(140).ifBlank { "鉴权或地址异常" }}",
                    endpoint = cleanBase,
                )
            }
        } catch (e: Exception) {
            AiTestResponseDto(
                ok = false,
                latencyMs = (System.currentTimeMillis() - start).toInt(),
                message = "网络异常：${e.message ?: "请检查手机网络或 API 地址"}",
                endpoint = cleanBase,
            )
        }
    }

    private sealed interface ChatJsonOutcome {
        data class Success(val content: String) : ChatJsonOutcome
        data class Failure(val reason: String) : ChatJsonOutcome
    }

    private suspend fun callChatJson(
        session: SessionState,
        model: String,
        userContent: JsonElement,
    ): String? {
        return when (
            val outcome = callChatJsonDetailed(
                session = session,
                model = model,
                userContent = userContent,
                stripMarkdownFence = true,
            )
        ) {
            is ChatJsonOutcome.Success -> outcome.content
            is ChatJsonOutcome.Failure -> null
        }
    }

    private suspend fun callChatJsonDetailed(
        session: SessionState,
        model: String,
        userContent: JsonElement,
        stripMarkdownFence: Boolean,
    ): ChatJsonOutcome = withContext(Dispatchers.IO) {
        if (!session.isAiConfigured) {
            return@withContext ChatJsonOutcome.Failure("未配置 AI 接口，已保留本地推荐。")
        }
        val cleanBase = normalizeBaseUrl(session.aiBaseUrl)
        val cleanKey = session.aiApiKey.trim()
        if (cleanBase.isBlank()) {
            return@withContext ChatJsonOutcome.Failure("AI 接口地址为空，已保留本地推荐。")
        }

        val payload = buildChatJsonPayload(
            baseUrl = cleanBase,
            model = model,
            userContent = userContent,
        )

        try {
            val req = Request.Builder()
                .url("$cleanBase/chat/completions")
                .apply {
                    if (cleanKey.isNotBlank()) header("Authorization", "Bearer $cleanKey")
                }
                .post(payload.toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val reason = when (resp.code) {
                        401, 403 -> "AI 接口鉴权失败（HTTP ${resp.code}），请检查 API Key，已保留本地推荐。"
                        404 -> "AI 接口地址或模型不存在（HTTP 404），请检查模型配置，已保留本地推荐。"
                        429 -> "AI 接口请求受限或额度不足（HTTP 429），请稍后重试，已保留本地推荐。"
                        else -> "AI 接口返回异常（HTTP ${resp.code}），已保留本地推荐。"
                    }
                    return@withContext ChatJsonOutcome.Failure(reason)
                }
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val content = root["choices"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
                    ?.trim()
                    ?: return@withContext ChatJsonOutcome.Failure("AI 未返回有效内容，已保留本地推荐。")
                val normalized = if (stripMarkdownFence) {
                    content
                        .removePrefix("```json")
                        .removePrefix("```")
                        .removeSuffix("```")
                        .trim()
                } else {
                    content
                }
                ChatJsonOutcome.Success(normalized)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            ChatJsonOutcome.Failure("AI 接口响应超时，请稍后重试，已保留本地推荐。")
        } catch (_: Exception) {
            ChatJsonOutcome.Failure("无法连接 AI 接口，请检查网络与接口配置，已保留本地推荐。")
        }
    }

    private fun readRasterBase64(imageUrl: String): Pair<String, String>? {
        return try {
            val lower = imageUrl.lowercase()
            val mime = when {
                lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
                lower.endsWith(".png") -> "image/png"
                lower.endsWith(".webp") -> "image/webp"
                else -> return null
            }
            val bytes = when {
                imageUrl.startsWith("file:///android_asset/") -> {
                    val assetPath = imageUrl.removePrefix("file:///android_asset/")
                    context.assets.open(assetPath).use { it.readBytes() }
                }
                imageUrl.startsWith("file:") -> {
                    File(URI(imageUrl)).takeIf { it.exists() }?.readBytes() ?: return null
                }
                else -> return null
            }
            mime to Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun analyzeUiExample(
        session: SessionState,
        example: UiExampleDetailDto,
    ): AiAnalyzeResponseDto {
        val palette = example.palette.ifEmpty { listOf("#2ED39A", "#0E1013", "#F3F5F8", "#20242C") }
        val promptText = """
            你是一位资深移动端与前端 UI 架构师。请分析这份学生项目 UI 参考图（标题：${example.title}，平台：${example.platform}，技术栈：${example.techStack}，已知色板：${palette.joinToString(",")}）。
            严格返回 JSON 对象：
            {
              "layoutSkeleton": "一句话说明页面分层与布局骨架",
              "recommendedComponents": ["组件1", "组件2", "组件3", "组件4"],
              "courseAdaptation": "针对高校课程设计的精简与落地建议（不超过60字）",
              "extractedPalette": ["#HEX1", "#HEX2", "#HEX3", "#HEX4"]
            }
        """.trimIndent()

        val raster = readRasterBase64(example.coverImageUrl)
        val userContent: JsonElement = if (raster != null) {
            buildJsonArray {
                add(buildJsonObject { put("type", "text"); put("text", promptText) })
                add(
                    buildJsonObject {
                        put("type", "image_url")
                        put(
                            "image_url",
                            buildJsonObject { put("url", "data:${raster.first};base64,${raster.second}") },
                        )
                    },
                )
            }
        } else {
            JsonPrimitive(promptText)
        }

        val targetModel = if (raster != null) {
            session.aiVisionModel.ifBlank { session.aiModel }
        } else {
            session.aiModel
        }

        val raw = callChatJson(session, targetModel, userContent)
        if (raw != null) {
            val parsed = runCatching { json.decodeFromString<AiBreakdownDto>(raw) }.getOrNull()
            if (parsed != null && parsed.layoutSkeleton.isNotBlank()) {
                return AiAnalyzeResponseDto(mode = "live", aiBreakdown = parsed)
            }
        }

        val stackComponents = when (example.platform) {
            "ANDROID" -> listOf("Jetpack Compose", "Haze Liquid Glass", "LazyVerticalStaggeredGrid", "Navigation Compose")
            "WEB" -> listOf("Vue 3 / React", "Tailwind CSS", "ECharts 5", "响应式指标看板")
            else -> listOf("JavaFX 21", "FlatLaf 暗色皮肤", "SQLite 持久化", "三栏工作台")
        }
        return AiAnalyzeResponseDto(
            mode = "fallback",
            aiBreakdown = AiBreakdownDto(
                layoutSkeleton = if (example.platform == "ANDROID") {
                    "顶部吸顶筛选栏 + 26dp 暗夜卡片流 + 悬浮液态玻璃底栏"
                } else {
                    "左侧导航栏 + 响应式 KPI 指标卡片栅格 + 明细操作区"
                },
                recommendedComponents = stackComponents,
                courseAdaptation = "建议优先复刻「${example.title}」的视觉骨架与 4 色系统，先用本地模拟数据跑通核心交互，确保一周内稳妥演示。",
                extractedPalette = palette.take(4),
            ),
        )
    }

    internal suspend fun optimizeAgentWork(
        session: SessionState,
        prompt: String,
    ): Result<String> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return Result.failure(IllegalStateException("优化指令不能为空"))
        }
        if (!session.isAiConfigured) {
            return Result.failure(IllegalStateException("未配置 AI 接口，无法优化 Agent 工作"))
        }
        return try {
            val raw = callChatJson(session, session.aiModel, JsonPrimitive(cleanPrompt))
            val text = raw?.trim().orEmpty()
            if (text.isBlank()) {
                Result.failure(IllegalStateException("AI 优化失败或返回为空"))
            } else {
                Result.success(text)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(IllegalStateException("AI 优化失败，请检查网络与接口配置"))
        }
    }

    internal suspend fun assistPlan(
        session: SessionState,
        req: PlanAssistRequest,
    ): PlanAssistResult {
        if (req.field == DYNAMIC_DESIGN_FIELD) {
            if (!req.allowAi) {
                return PlanAssistResult(text = "尚未确认发送项目资料，未生成动态设计稿，已保留本地设计。", live = false)
            }
            if (!session.isAiConfigured) {
                return PlanAssistResult(text = "未配置 AI 接口，未生成动态设计稿，已保留本地设计。", live = false)
            }
            return try {
                val outcome = callChatJsonDetailed(
                    session = session,
                    model = session.aiModel,
                    userContent = JsonPrimitive(dynamicDraftPrompt(req)),
                    stripMarkdownFence = false,
                )
                currentCoroutineContext().ensureActive()
                when (outcome) {
                    is ChatJsonOutcome.Failure -> PlanAssistResult(
                        text = outcome.reason.ifBlank { "AI 生成动态设计稿失败，已保留本地设计。" },
                        live = false,
                    )

                    is ChatJsonOutcome.Success -> {
                        val draft = parseDynamicDraft(outcome.content, req.features.size)
                            ?: return PlanAssistResult(
                                text = "未获得有效的动态设计稿（返回格式或内容校验未通过），已保留本地设计。",
                                live = false,
                            )
                        PlanAssistResult(text = encodeDynamicDraft(draft), live = true)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                PlanAssistResult(text = "获取动态设计稿失败，已保留本地设计。", live = false)
            }
        }

        if (req.field == VISUAL_ADVICE_FIELD) {
            if (!req.allowAi) {
                return PlanAssistResult(text = "尚未确认发送项目资料，已保留本地推荐。", live = false)
            }
            if (!session.isAiConfigured) {
                return PlanAssistResult(text = "未配置 AI 接口，已保留本地推荐。", live = false)
            }
            return try {
                val outcome = callChatJsonDetailed(
                    session = session,
                    model = session.aiModel,
                    userContent = JsonPrimitive(planAssistPrompt(req)),
                    stripMarkdownFence = false,
                )
                currentCoroutineContext().ensureActive()
                when (outcome) {
                    is ChatJsonOutcome.Failure -> PlanAssistResult(text = outcome.reason, live = false)
                    is ChatJsonOutcome.Success -> {
                        val advice = parseVisualAdvice(outcome.content)
                            ?: return PlanAssistResult(
                                text = "未获得有效的 AI 设计建议（返回格式或预设校验未通过），已保留本地推荐。",
                                live = false,
                            )
                        PlanAssistResult(text = encodeVisualAdvice(advice), live = true)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                PlanAssistResult(text = "获取 AI 设计建议失败，已保留本地推荐。", live = false)
            }
        }

        val fallback = { localPlanAssist(req).copy(live = false) }
        if (!req.allowAi || !session.isAiConfigured) return fallback()

        return try {
            val raw = callChatJson(session, session.aiModel, JsonPrimitive(planAssistPrompt(req)))
            currentCoroutineContext().ensureActive()
            val parsed = parsePlanAssist(raw) ?: return fallback()
            val text = parsed.text.trim()
            if (text.isBlank()) return fallback()
            when {
                interviewFieldKey(req.field) != null -> {
                    if (!validInterviewQuestion(text)) return fallback()
                    parsed.copy(text = text, live = true)
                }
                req.field == "features" -> {
                    val items = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    if (items.size !in 1..3) return fallback()
                    parsed.copy(text = items.joinToString("\n"), live = true)
                }
                else -> parsed.copy(text = text, live = true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            fallback()
        }
    }

    internal fun validInterviewQuestion(text: String): Boolean =
        isValidInterviewQuestion(text)

    @Serializable
    private data class RemixWrapper(val proposals: List<AiThemeProposalDto> = emptyList())

    suspend fun remixThemes(
        session: SessionState,
        req: AiRemixRequest,
        baseTitle: String? = null,
    ): AiRemixResponseDto {
        val kw = req.keywords.trim().ifBlank { "校园效率与可视化" }
        val prompt = """
            你是帮助大学生做软件课设的产品设计师。把关键词中用 × 分开的素材融合为 3 个产品构想，分别围绕个人习惯、同伴互动和数据发现。每个构想都要说明谁、在什么场景、完成什么操作、得到什么反馈。明确每种素材影响的功能或视觉设计，避免只拼接标题。若关键词以“反向：”开头，三个方案分别尝试删除默认步骤、反转目标、交换角色，并在简介中写清被改变的假设。每个方向只保留工期内可演示的功能，禁止编造用户调研数据。同时为每个方案补充 comparison，用中文短句具体对比同组其他方案，指出当前工期下的独有收益与代价，避免杜撰调研数字。
            ${if (req.alternate) "这一轮请从时间限制、角色互换、叙事体验三个角度重新设计，避免重复常见方案。" else ""}
            输入约束：平台=${req.platform}，工期=${req.durationTag}，关键词=$kw，参考原题=${baseTitle ?: "无"}。
            严格返回 JSON：
            {
              "proposals": [
                {
                  "title": "项目标题（12字以内）",
                  "subtitle": "一句话场景与核心操作",
                  "platform": "${req.platform}",
                  "durationTag": "${req.durationTag}",
                  "highlights": ["入口功能", "核心交互", "可见结果"],
                  "pitfalls": "一句话防写崩避坑建议",
                  "comparison": "对比同组其他方案，当前工期下的独有收益与代价"
                }
              ]
            }
        """.trimIndent()

        val raw = callChatJson(session, session.aiModel, JsonPrimitive(prompt))
        if (raw != null) {
            val parsed = runCatching { json.decodeFromString<RemixWrapper>(raw) }.getOrNull()
            val proposals = parsed?.proposals.orEmpty()
                .filter { it.title.isNotBlank() && it.subtitle.isNotBlank() }
                .distinctBy { it.title.trim() }
                .take(3)
                .map {
                    it.copy(
                        title = it.title.take(100).dropLastWhile(Char::isHighSurrogate),
                        platform = req.platform,
                        durationTag = req.durationTag,
                        comparison = it.comparison.trim().take(120).dropLastWhile(Char::isHighSurrogate),
                    )
                }
            if (proposals.isNotEmpty()) return AiRemixResponseDto("live", proposals)
        }
        return localCollision(req)
    }

    @Serializable
    private data class DistilledSkillPayload(
        val slug: String = "",
        val name: String = "",
        val summary: String = "",
        val triggers: List<String> = emptyList(),
        val rules: List<String> = emptyList(),
        val antiPatterns: List<String> = emptyList(),
        val skillMarkdown: String = "",
    )

    suspend fun distillUiSkill(
        session: SessionState,
        example: UiExampleDetailDto,
    ): Pair<String, PageSkillDto> {
        val palette = example.palette.ifEmpty { listOf("#2ED39A", "#0E1013", "#F3F5F8", "#20242C") }
        val promptText = """
            你是精通 Claude Code / Codex / Cursor SKILL.md 规范的前端与移动端设计系统架构师。
            请从下面这个 UI 参考案例反向提炼出一份可直接放进 .agents/skills/<slug>/SKILL.md 的页面规范 Skill：
            - 案例标题：${example.title}
            - 目标平台：${example.platform}
            - 技术栈：${example.techStack}
            - 已知色板：${palette.joinToString(", ")}
            - 已有骨架说明：${example.aiBreakdown?.layoutSkeleton ?: "未拆解"}
            严格返回 JSON：
            {
              "slug": "kebab-case-short-slug",
              "name": "页面 Skill 名称（18字内）",
              "summary": "一句话说明风格边界与适用场景（50字内）",
              "triggers": ["触发词1", "触发词2", "触发词3"],
              "rules": ["必须遵守的视觉/布局/交互硬规则1", "规则2", "规则3"],
              "antiPatterns": ["严禁踩坑项1", "严禁踩坑项2"],
              "skillMarkdown": "含 YAML frontmatter (name, description) 的完整标准 SKILL.md"
            }
        """.trimIndent()

        val raster = readRasterBase64(example.coverImageUrl)
        val userContent: JsonElement = if (raster != null) {
            buildJsonArray {
                add(buildJsonObject { put("type", "text"); put("text", promptText) })
                add(
                    buildJsonObject {
                        put("type", "image_url")
                        put(
                            "image_url",
                            buildJsonObject { put("url", "data:${raster.first};base64,${raster.second}") },
                        )
                    },
                )
            }
        } else {
            JsonPrimitive(promptText)
        }
        val targetModel = if (raster != null) {
            session.aiVisionModel.ifBlank { session.aiModel }
        } else {
            session.aiModel
        }

        val suffix = (System.currentTimeMillis() % 10000).toString(36)
        val raw = callChatJson(session, targetModel, userContent)
        if (raw != null) {
            val parsed = runCatching { json.decodeFromString<DistilledSkillPayload>(raw) }.getOrNull()
            if (parsed != null && parsed.name.isNotBlank() && parsed.skillMarkdown.isNotBlank()) {
                val cleanSlug = parsed.slug.lowercase().replace(Regex("[^a-z0-9-]+"), "-").trim('-').ifBlank {
                    "ui-skill-${example.platform.lowercase()}"
                }
                return "live" to PageSkillDto(
                    id = 0,
                    slug = "$cleanSlug-$suffix",
                    name = parsed.name.take(100),
                    platform = example.platform,
                    sourceRef = "AI 图例提炼 · ${example.title}".take(120),
                    summary = parsed.summary.take(220),
                    triggers = parsed.triggers.ifEmpty { listOf(example.platform, example.techStack) },
                    rules = parsed.rules.ifEmpty { listOf("遵循案例视觉层级与 4 色系统") },
                    antiPatterns = parsed.antiPatterns.ifEmpty { listOf("禁止硬编码与底色冲突的文字色") },
                    skillMarkdown = parsed.skillMarkdown,
                    isCustom = true,
                )
            }
        }

        val fallbackSlug = "distilled-${example.platform.lowercase()}-ex${example.id}-$suffix"
        val skeleton = example.aiBreakdown?.layoutSkeleton
            ?: "顶部筛选胶囊 + 26dp 暗夜卡片流 + 核心视觉锚点 + 清晰操作区"
        val components = example.aiBreakdown?.recommendedComponents?.joinToString(" / ")
            ?.takeIf { it.isNotBlank() } ?: example.techStack
        val rules = listOf(
            "严格复刻布局骨架：$skeleton",
            "色彩系统绑定 ${palette.take(4).joinToString(" / ")}，主高亮色仅用于主 CTA 与关键信号",
            "核心组件优先使用：$components，确保空态与异常态视觉一致",
        )
        val antiPatterns = listOf(
            "禁止堆砌廉价彩虹渐变、多层重阴影与无意义装饰徽章",
            "禁止在深色容器内硬编码浅色背景或低对比度文字",
        )
        val md = """
            |---
            |name: $fallbackSlug
            |description: Page UI skill reverse-distilled from "${example.title}" (${example.platform}). Enforce its layout skeleton, palette hierarchy, and component craft.
            |---
            |
            |# ${example.title} · 页面 Skill
            |
            |> 来源：灵构 AI 案例反推提炼 · 平台：${example.platform} · 技术栈：${example.techStack}
            |
            |## Core Rules
            |${rules.joinToString("\n") { "- $it" }}
            |
            |## Design Tokens
            |- Palette: ${palette.take(4).joinToString(" · ")}
            |- Recommended Stack: $components
            |
            |## Anti-Patterns
            |${antiPatterns.joinToString("\n") { "- $it" }}
        """.trimMargin()

        return "fallback" to PageSkillDto(
            id = 0,
            slug = fallbackSlug,
            name = "${example.title} · 提炼规范".take(100),
            platform = example.platform,
            sourceRef = "AI 图例提炼 · ${example.title}".take(120),
            summary = "从「${example.title}」反向提炼的 ${example.platform} 页面规范，可直接注入 AI 编程助手使用",
            triggers = listOf(example.platform, example.techStack, "AI 提炼"),
            rules = rules,
            antiPatterns = antiPatterns,
            skillMarkdown = md,
            isCustom = true,
        )
    }

    @Serializable
    private data class PlanWrapper(val tasks: List<PlannedTaskSeed> = emptyList())

    suspend fun planProjectTasks(
        session: SessionState,
        project: ProjectDetailDto,
    ): Pair<String, List<PlannedTaskSeed>> {
        val isSolo = project.collabMode == "SOLO_AGENTS"
        val defaultRoles = listOf("Architect", "Worker-A", "Worker-B", "Reviewer", "Integrator")
        val assignees = if (isSolo) {
            if (project.agentRoles.size >= 3 && !project.agentRoles.contains("UI Agent")) {
                project.agentRoles
            } else {
                defaultRoles
            }
        } else {
            project.members.map { it.nickname }.ifEmpty { listOf("林同学", "陈同学") }
        }
        val refs = project.moodboard.joinToString("、") { it.title }.ifBlank { "暂无" }

        val prompt = if (isSolo) {
            """
                你是精通 Claude Code Agent Teams、Codex + Git Worktree 与 Spec-Driven Development 的多 Agent 架构统筹官。
                请为学生单人多 Agent 项目「${project.name}」（平台：${project.platform}，工期：${project.durationTag}，已选 UI 参考：$refs，角色池：${assignees.joinToString("、")}）按社区实战标准拆分 5 条端到端协作任务。
                严禁按传统瀑布“UI Agent/后端Agent/测试Agent”瞎分，必须遵守 4 阶段工程规范：
                1. Phase 0 (Architect)：先冻结 SPEC.md / DESIGN.md / API 契约与目录所有权边界。
                2. Phase 1 (Worker-A / Worker-B 并行)：按互斥目录 + 独立 git worktree 分支并行实现，指定独立端口，禁碰全局 Lockfile。
                3. Phase 2 (Reviewer)：全新干净上下文、只读对抗审查（对照契约与 DESIGN.md 挑刺）。
                4. Phase 3 (Integrator)：顺序 Merge worktree 分支、统一收口依赖锁文件、跑全量构建与 E2E。
                每条 agentBrief 必须包含 [Worktree/分支]、[独占目录]、[执行要求]、[验收标准]。
                严格返回 JSON：
                {
                  "tasks": [
                    {
                      "title": "精炼任务标题（含阶段标识，20字内）",
                      "priority": "MVP",
                      "assigneeType": "AGENT",
                      "assigneeLabel": "Architect",
                      "agentBrief": "可直接复制给 Claude Code / Codex 执行的完整工程指令"
                    }
                  ]
                }
            """.trimIndent()
        } else {
            """
                你是软件工程项目统筹官。请为真人小组项目「${project.name}」（平台：${project.platform}，工期：${project.durationTag}，已选 UI 参考：$refs，可用组员：${assignees.joinToString("、")}）拆分 4 个 MVP 任务并均匀分配给组员。
                严格返回 JSON：
                {
                  "tasks": [
                    {
                      "title": "精炼任务标题（不超过18字）",
                      "priority": "MVP",
                      "assigneeType": "HUMAN",
                      "assigneeLabel": "从可用组员中选择一个",
                      "agentBrief": ""
                    }
                  ]
                }
            """.trimIndent()
        }

        val pageSkill = project.pageSkill
        val normalizedSkillSlug = pageSkill?.slug?.trim()?.lowercase()
        val skillRuleHint = when {
            pageSkill == null || (!pageSkill.isCustom && normalizedSkillSlug == DesignSkillCatalog.MATERIAL_3_SLUG) ->
                "当前内置设计 Skill：Material 3 Expressive（语义配色与表面层次、大圆角按钮、色调选中底板、突出无衬线字阶、完整交互态与克制转场；液态玻璃仅用于 iOS，不强制衬线或米黄）。"
            !pageSkill.isCustom && normalizedSkillSlug == DesignSkillCatalog.STRINGERS_IOS_SLUG ->
                "当前内置设计 Skill：Stringers iOS（悬浮玻璃导航、滑动分段控件与触感按压反馈，液态玻璃仅用于 iOS）。"
            else ->
                "当前项目使用自定义设计 Skill，请严格遵从项目最新 DESIGN.md 与导出的 SKILL.md。"
        }
        val contextPrompt = prompt +
            "\n设计规范约束：$skillRuleHint" +
            " UI 任务必须以最新 DESIGN.md + SKILL.md 为准；设计 Skill 决定主题（配色语义/明暗）、排版字阶、组件形态与交互反馈，视觉预设只影响内容布局、密度与色彩倾向；不得以 Android 平台为由强制把 iOS 风格改为 Material 外观，也不得把 Material Skill 强行套成衬线暖纸风格。" +
            "\n请把以下项目构想中的首版功能分配到任务并写明验收条件，遵守所列限制：\n" + project.description
        val raw = callChatJson(session, session.aiModel, JsonPrimitive(contextPrompt))
        if (raw != null) {
            val parsed = runCatching { json.decodeFromString<PlanWrapper>(raw) }.getOrNull()
            if (parsed != null && parsed.tasks.isNotEmpty()) {
                return "live" to parsed.tasks.take(5)
            }
        }

        val features = extractMvpFeatures(project.description)

        if (isSolo) {
            if (features.isEmpty()) {
                return "fallback" to listOf(
                    PlannedTaskSeed(
                        title = "P0 冻结 Spec 契约与目录所有权",
                        priority = "MVP",
                        assigneeType = "AGENT",
                        assigneeLabel = "Architect",
                        agentBrief = "项目构想：${project.description}\n[模式] 主分支串行前置（先定契约再派发并行 Worker）\n[独占目录] docs/SPEC.md, DESIGN.md\n[执行要求] 围绕「${project.name}」冻结数据 Schema、接口契约与错误码格式，明确 Worker-A 与 Worker-B 互斥目录边界，禁止私改公共 Lockfile。\n[验收标准] 输出完整 SPEC.md 与接口 DTO，无字段歧义后放行 Phase 1。",
                    ),
                    PlannedTaskSeed(
                        title = "P1 并行切片 A：数据与核心服务",
                        priority = "MVP",
                        assigneeType = "AGENT",
                        assigneeLabel = "Worker-A",
                        agentBrief = "[Worktree] claude --worktree wt-core-data (分支 wt/core-data，独立端口 3001)\n[独占目录] server/src/ 或 core/data/（严禁改动 UI 层与全局 lockfile）\n[执行要求] 严格按 SPEC.md 实现「${project.name}」的数据模型、核心业务接口与离线兜底逻辑，补齐接口测试。\n[验收标准] 编译与核心冒烟全绿，提交至 wt/core-data 并汇报改动清单。",
                    ),
                    PlannedTaskSeed(
                        title = "P1 并行切片 B：界面与交互动效",
                        priority = "MVP",
                        assigneeType = "AGENT",
                        assigneeLabel = "Worker-B",
                        agentBrief = "[Worktree] claude --worktree wt-ui-flow (分支 wt/ui-flow，独立预览端口 3002)\n[独占目录] feature/ 与 designsystem/（严禁改动后端 Schema 与共享锁文件）\n[执行要求] 严格按 SKILL.md（主题、排版、组件与交互）与 DESIGN.md（布局、密度、色彩倾向）及情绪板（$refs）在 ${project.platform} 端实现主界面、交互动效与空态/异常态。\n[验收标准] Debug 构建通过并完成界面截图自检，提交至 wt/ui-flow 分支。",
                    ),
                    PlannedTaskSeed(
                        title = "P2 全新上下文对抗审查与挑刺",
                        priority = "MVP",
                        assigneeType = "AGENT",
                        assigneeLabel = "Reviewer",
                        agentBrief = "[模式] 开启全新无历史上下文的只读会话（Read-Only，不改业务代码）\n[审查范围] git diff main...wt/core-data 与 main...wt/ui-flow\n[执行要求] 逐条对照 SPEC.md 与 DESIGN.md 做对抗式 Code Review：核查字段错位、异常漏处理、硬编码假数据与暗色对比度缺陷。\n[验收标准] 输出按 P0/P1/P2 分级的缺陷清单及文件行号，确认无阻断项。",
                    ),
                    PlannedTaskSeed(
                        title = "P3 Worktree 合流、收口与 E2E",
                        priority = "BONUS",
                        assigneeType = "AGENT",
                        assigneeLabel = "Integrator",
                        agentBrief = "[模式] 主仓库单点收口与依赖管理\n[执行要求] 依次合并 wt/core-data 与 wt/ui-flow 分支，统一处理依赖锁文件冲突，清理临时 .claude/worktrees/，跑全量构建与端到端冒烟并更新 README.md。\n[验收标准] 全量构建退出码 0，主流程实测无崩溃。",
                    ),
                )
            }

            val featureSummary = features.joinToString("、")
            val dataAcceptance = features.joinToString("；") { "「$it」的数据读写与状态流转可正常持久化并通过测试" }
            val uiAcceptance = features.joinToString("；") { "「$it」界面可完整操作且空态/异常反馈清晰" }
            return "fallback" to listOf(
                PlannedTaskSeed(
                    title = "P0 冻结 Spec 契约与目录所有权",
                    priority = "MVP",
                    assigneeType = "AGENT",
                    assigneeLabel = "Architect",
                    agentBrief = "项目构想：${project.description}\n[模式] 主分支串行前置（先定契约再派发并行 Worker）\n[独占目录] docs/SPEC.md, DESIGN.md\n[执行要求] 围绕「${project.name}」及首版功能（$featureSummary）冻结数据 Schema、接口契约与错误码格式，明确 Worker-A 与 Worker-B 互斥目录边界，禁止私改公共 Lockfile。\n[验收标准] 输出完整 SPEC.md 与接口 DTO，覆盖首版功能字段且无歧义后放行 Phase 1。",
                ),
                PlannedTaskSeed(
                    title = fitTitle("P1 并行切片 A 数据服务：$featureSummary"),
                    priority = "MVP",
                    assigneeType = "AGENT",
                    assigneeLabel = "Worker-A",
                    agentBrief = "[Worktree] claude --worktree wt-core-data (分支 wt/core-data，独立端口 3001)\n[独占目录] server/src/ 或 core/data/（严禁改动 UI 层与全局 lockfile）\n[执行要求] 严格按 SPEC.md 为「${project.name}」实现首版功能（$featureSummary）的数据模型、核心业务接口与离线兜底逻辑，补齐接口测试。\n[验收标准] $dataAcceptance；编译与核心冒烟全绿，提交至 wt/core-data 并汇报改动清单。",
                ),
                PlannedTaskSeed(
                    title = fitTitle("P1 并行切片 B 界面交互：$featureSummary"),
                    priority = "MVP",
                    assigneeType = "AGENT",
                    assigneeLabel = "Worker-B",
                    agentBrief = "[Worktree] claude --worktree wt-ui-flow (分支 wt/ui-flow，独立预览端口 3002)\n[独占目录] feature/ 与 designsystem/（严禁改动后端 Schema 与共享锁文件）\n[执行要求] 严格按 SKILL.md（主题、排版、组件与交互）与 DESIGN.md（布局、密度、色彩倾向）及情绪板（$refs）在 ${project.platform} 端实现「${project.name}」首版功能（$featureSummary）的主界面、交互动效与空态/异常态。\n[验收标准] $uiAcceptance；Debug 构建通过并完成界面截图自检，提交至 wt/ui-flow 分支。",
                ),
                PlannedTaskSeed(
                    title = "P2 全新上下文对抗审查与挑刺",
                    priority = "MVP",
                    assigneeType = "AGENT",
                    assigneeLabel = "Reviewer",
                    agentBrief = "[模式] 开启全新无历史上下文的只读会话（Read-Only，不改业务代码）\n[审查范围] git diff main...wt/core-data 与 main...wt/ui-flow\n[执行要求] 逐条对照 SPEC.md 与 DESIGN.md 审查首版功能（$featureSummary）实现：核查字段错位、异常漏处理、硬编码假数据与暗色对比度缺陷。\n[验收标准] 输出按 P0/P1/P2 分级的缺陷清单及文件行号，确认无阻断项。",
                ),
                PlannedTaskSeed(
                    title = "P3 Worktree 合流、收口与 E2E",
                    priority = "BONUS",
                    assigneeType = "AGENT",
                    assigneeLabel = "Integrator",
                    agentBrief = "[模式] 主仓库单点收口与依赖管理\n[执行要求] 依次合并 wt/core-data 与 wt/ui-flow 分支，统一处理依赖锁文件冲突，清理临时 .claude/worktrees/，跑全量构建与首版功能（$featureSummary）端到端冒烟并更新 README.md。\n[验收标准] 全量构建退出码 0，首版功能主流程实测无崩溃。",
                ),
            )
        }

        if (features.isNotEmpty()) {
            val owners = project.members
                .map { it.nickname.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf("待认领") }
            return "fallback" to features.mapIndexed { index, feature ->
                PlannedTaskSeed(
                    title = fitTitle("实现「$feature」"),
                    priority = "MVP",
                    assigneeType = "HUMAN",
                    assigneeLabel = owners[index % owners.size],
                    agentBrief = "围绕「${project.name}」（${project.platform}）完成首版功能「$feature」的界面交互与数据联调，验收标准：核心路径可操作且状态正常保存展示。",
                )
            }
        }

        val members = assignees
        return "fallback" to listOf(
            PlannedTaskSeed("设计「${project.name}」数据结构与模块", "MVP", "HUMAN", members[0 % members.size], project.description),
            PlannedTaskSeed("复刻情绪板核心 UI 页面 (${project.platform})", "MVP", "HUMAN", members[1 % members.size]),
            PlannedTaskSeed("完成核心交互与本地数据联调", "MVP", "HUMAN", members[0 % members.size]),
            PlannedTaskSeed("整理答辩 PPT 截图与演示文档", "BONUS", "HUMAN", members[1 % members.size]),
        )
    }

    private fun extractMvpFeatures(description: String): List<String> {
        val prefixPattern = Regex("^首版功能[\\s\\u3000:：]+(.+)$")
        val featureLine = description
            .lineSequence()
            .map { it.trim { ch -> ch.isWhitespace() || ch == '　' } }
            .firstNotNullOfOrNull { line -> prefixPattern.matchEntire(line)?.groupValues?.get(1) }
            ?: return emptyList()
        return featureLine
            .split('、', '，', ',', '；', ';')
            .map { it.trim { ch -> ch.isWhitespace() || ch == '　' } }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(3)
    }

    private fun fitTitle(raw: String, maxLength: Int = 119): String =
        if (raw.length <= maxLength) raw else raw.take((maxLength - 1).coerceAtLeast(1)) + "…"
}
