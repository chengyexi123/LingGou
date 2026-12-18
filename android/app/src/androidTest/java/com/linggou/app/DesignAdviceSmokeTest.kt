package com.linggou.app

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import com.linggou.app.core.local.SessionStore
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.PlanAssistRequest
import com.linggou.app.core.network.VISUAL_ADVICE_FIELD
import com.linggou.app.core.network.parseVisualAdvice
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Independent instrumentation smoke test for visual_advice over real phone backend Binder + loopback OpenAI mock.
 */
class DesignAdviceSmokeTest : Instrumentation() {

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        val result = runCatching {
            runBlocking {
                val store = SessionStore(targetContext)
                val repo = LingGouRepository(targetContext, store)
                runDesignAdviceBinderSmoke(store, repo)
            }
        }
        finish(
            if (result.isSuccess) Activity.RESULT_OK else Activity.RESULT_CANCELED,
            Bundle().apply {
                putString(
                    "stream",
                    result.exceptionOrNull()?.stackTraceToString() ?: "PASS DesignAdviceSmokeTest",
                )
            },
        )
    }
}

internal suspend fun runDesignAdviceBinderSmoke(
    store: SessionStore,
    repo: LingGouRepository,
) {
    val saved = store.current()
    val baseReq = PlanAssistRequest(
        field = VISUAL_ADVICE_FIELD,
        name = "校园记账小助手",
        summary = "面向大学生的每日记账与月度预算管理工具",
        platform = "ANDROID",
        durationTag = "COURSE_2W",
        features = listOf("快速记一笔", "月度预算提醒"),
        alternatives = listOf(
            "editorial-paper:暖纸墨迹",
            "calm-utility:清霜效率",
            "obsidian-focus:夜曜沉浸",
        ),
        current = "Google Material Design 3",
        variant = 0,
        allowAi = false,
    )

    try {
        // 1. 未配置 AI 时，即使 allowAi=true 也不访问网络且 live=false
        store.saveAiConfig(
            enabled = false,
            provider = "DeepSeek",
            baseUrl = "https://api.deepseek.com/v1",
            apiKey = "",
            model = "deepseek-flash",
            visionModel = "",
        )
        val unconfigured = repo.assistPlan(baseReq.copy(allowAi = true)).getOrThrow()
        check(!unconfigured.live) { "未配置 AI 时 visual_advice 必须返回 live=false" }
        check(parseVisualAdvice(unconfigured.text) == null) { "未配置时不得伪造 AI 建议 JSON" }

        val validAdviceJson = JSONObject()
            .put("styleId", "calm-utility")
            .put("reason", "清霜效率的紧凑列表与底部主按钮非常贴合高频记账和预算查看场景。")
            .put("actionableTip", "把快速记一笔固定在底部主按钮，顶部用分段条切换今日账单与月度统计。")
            .toString()
        val fakePresetJson = JSONObject()
            .put("styleId", "neon-grid")
            .put("reason", "虚构的高饱和霓虹网格预设风格建议。")
            .put("actionableTip", "使用闪烁卡片突出每笔消费。")
            .toString()
        val markdownWrapped = "```json\n$validAdviceJson\n```"

        LoopbackAdviceServer(
            responses = listOf(
                LoopbackReply(200, wrapChatCompletion(validAdviceJson)),
                LoopbackReply(200, wrapChatCompletion(fakePresetJson)),
                LoopbackReply(200, wrapChatCompletion(markdownWrapped)),
                LoopbackReply(401, """{"error":{"message":"invalid key"}}"""),
            ),
        ).use { server ->
            store.saveAiConfig(
                enabled = true,
                provider = "自定义",
                baseUrl = server.baseUrl,
                apiKey = "",
                model = "deepseek-flash",
                visionModel = "",
            )

            // 2. allowAi=false 不触发网络请求
            val denied = repo.assistPlan(baseReq.copy(allowAi = false)).getOrThrow()
            check(!denied.live) { "allowAi=false 必须返回 live=false" }
            check(server.hitCount() == 0) { "allowAi=false 不应触发 HTTP 请求" }

            // 3. 合法 JSON 响应 -> live=true 且严格可解析，本地回环不附带 thinking 参数
            val liveRes = repo.assistPlan(baseReq.copy(allowAi = true)).getOrThrow()
            check(liveRes.live) { "合法 visual_advice 响应应返回 live=true" }
            val parsed = parseVisualAdvice(liveRes.text)
            check(parsed != null && parsed.styleId == "calm-utility") {
                "合法 visual_advice 响应应解析为 calm-utility"
            }
            check(server.hitCount() == 1) { "应命中第一次回环请求" }
            val firstReqBody = server.requestBody(0)
            check("校园记账小助手" in firstReqBody && "Google Material Design 3" in firstReqBody) {
                "请求体应包含项目名和当前设计 Skill"
            }
            check("\"thinking\"" !in firstReqBody) {
                "非官方地址（回环模拟）不得附加 DeepSeek thinking 参数"
            }

            // 4. 虚构预设响应 -> 严格拒绝，live=false
            val fakeRes = repo.assistPlan(baseReq.copy(allowAi = true)).getOrThrow()
            check(!fakeRes.live) { "虚构预设必须被拒绝并返回 live=false" }
            check(parseVisualAdvice(fakeRes.text) == null) { "被拒绝的响应不得返回合法建议 JSON" }

            // 5. Markdown 代码块包裹 -> 严格拒绝，live=false
            val mdRes = repo.assistPlan(baseReq.copy(allowAi = true)).getOrThrow()
            check(!mdRes.live) { "Markdown 包裹的 JSON 必须被拒绝并返回 live=false" }

            // 6. HTTP 401 -> 返回清晰错误原因且 live=false
            val httpErrRes = repo.assistPlan(baseReq.copy(allowAi = true)).getOrThrow()
            check(!httpErrRes.live) { "HTTP 401 必须返回 live=false" }
            check("401" in httpErrRes.text) { "HTTP 错误应反馈原因，实际：${httpErrRes.text}" }
            check(server.hitCount() == 4) { "应完成 4 次真实 Binder + HTTP 回环请求" }
        }
    } finally {
        store.saveAiConfig(
            enabled = saved.aiEnabled,
            provider = saved.aiProvider,
            baseUrl = saved.aiBaseUrl,
            apiKey = saved.aiApiKey,
            model = saved.aiModel,
            visionModel = saved.aiVisionModel,
        )
    }
}

private data class LoopbackReply(
    val statusCode: Int,
    val body: String,
)

private class LoopbackAdviceServer(
    private val responses: List<LoopbackReply>,
) : Closeable {
    private val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).apply {
        soTimeout = 1000
    }
    private val running = AtomicBoolean(true)
    private val hits = AtomicInteger(0)
    private val bodies = Collections.synchronizedList(mutableListOf<String>())

    val baseUrl: String = "http://127.0.0.1:${server.localPort}/v1"

    private val thread = Thread({
        while (running.get() && !server.isClosed) {
            val client = try {
                server.accept()
            } catch (_: SocketTimeoutException) {
                continue
            } catch (_: SocketException) {
                break
            } catch (_: Exception) {
                break
            }
            runCatching {
                client.use { socket ->
                    socket.soTimeout = 5000
                    val body = readHttpBody(socket.getInputStream())
                    val idx = hits.getAndIncrement()
                    bodies.add(body)
                    val reply = responses.getOrElse(idx) { LoopbackReply(500, "{}") }
                    writeHttpReply(socket.getOutputStream(), reply.statusCode, reply.body)
                }
            }
        }
    }, "design-advice-mock-openai").apply {
        isDaemon = true
        start()
    }

    fun hitCount(): Int = hits.get()
    fun requestBody(index: Int): String = bodies.getOrElse(index) { "" }

    override fun close() {
        running.set(false)
        runCatching { server.close() }
        runCatching { thread.join(2000) }
    }
}

private fun wrapChatCompletion(content: String): String =
    JSONObject()
        .put("id", "chatcmpl-advice-smoke")
        .put("object", "chat.completion")
        .put(
            "choices",
            JSONArray().put(
                JSONObject()
                    .put("index", 0)
                    .put(
                        "message",
                        JSONObject()
                            .put("role", "assistant")
                            .put("content", content),
                    )
                    .put("finish_reason", "stop"),
            ),
        )
        .toString()

private fun writeHttpReply(output: OutputStream, statusCode: Int, bodyJson: String) {
    val bodyBytes = bodyJson.toByteArray(Charsets.UTF_8)
    val reason = when (statusCode) {
        200 -> "OK"
        401 -> "Unauthorized"
        else -> "Error"
    }
    val header = buildString {
        append("HTTP/1.1 ").append(statusCode).append(' ').append(reason).append("\r\n")
        append("Content-Type: application/json; charset=utf-8\r\n")
        append("Content-Length: ").append(bodyBytes.size).append("\r\n")
        append("Connection: close\r\n")
        append("\r\n")
    }
    output.write(header.toByteArray(Charsets.US_ASCII))
    output.write(bodyBytes)
    output.flush()
}

private fun readHttpBody(input: InputStream): String {
    val headerBuf = ByteArrayOutputStream()
    var matched = 0
    while (headerBuf.size() < 64 * 1024) {
        val b = input.read()
        if (b == -1) break
        headerBuf.write(b)
        matched = when {
            (matched == 0 || matched == 2) && b == '\r'.code -> matched + 1
            (matched == 1 || matched == 3) && b == '\n'.code -> matched + 1
            b == '\r'.code -> 1
            else -> 0
        }
        if (matched == 4) break
    }
    val headers = headerBuf.toString(Charsets.UTF_8.name()).split("\r\n").drop(1)
    val contentLength = headers
        .firstOrNull { it.startsWith("content-length:", ignoreCase = true) }
        ?.substringAfter(':')
        ?.trim()
        ?.toIntOrNull()
        ?.coerceIn(0, 1024 * 1024)
    if (contentLength != null) {
        if (contentLength <= 0) return ""
        return String(readExactLoopbackBytes(input, contentLength), Charsets.UTF_8)
    }
    if (headers.any {
            it.startsWith("transfer-encoding:", ignoreCase = true) &&
                it.contains("chunked", ignoreCase = true)
        }
    ) {
        val out = ByteArrayOutputStream()
        while (out.size() < 1024 * 1024) {
            val sizeLine = readLoopbackAsciiLine(input)?.substringBefore(';')?.trim().orEmpty()
            val size = sizeLine.toIntOrNull(16) ?: break
            if (size <= 0) break
            out.write(readExactLoopbackBytes(input, size.coerceAtMost(1024 * 1024 - out.size())))
            readLoopbackAsciiLine(input)
        }
        return out.toString(Charsets.UTF_8.name())
    }
    return ""
}

private fun readExactLoopbackBytes(input: InputStream, length: Int): ByteArray {
    val buf = ByteArray(length)
    var offset = 0
    while (offset < length) {
        val n = input.read(buf, offset, length - offset)
        if (n == -1) return buf.copyOf(offset)
        offset += n
    }
    return buf
}

private fun readLoopbackAsciiLine(input: InputStream): String? {
    val line = ByteArrayOutputStream()
    while (line.size() < 1024) {
        val b = input.read()
        if (b == -1) return if (line.size() == 0) null else line.toString(Charsets.US_ASCII.name())
        if (b == '\n'.code) break
        if (b != '\r'.code) line.write(b)
    }
    return line.toString(Charsets.US_ASCII.name())
}
