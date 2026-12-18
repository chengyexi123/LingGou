package com.linggou.app

import com.linggou.app.core.local.SessionStore
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.PlanAssistRequest
import com.linggou.app.core.network.localPlanAssist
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

internal suspend fun runPlanAssistSmoke(store: SessionStore, repo: LingGouRepository) {
    val saved = store.current()
    val liveText = "面向校园自习占座不便的场景，首版先验证空位查看与签到提醒。"
    val baseReq = PlanAssistRequest(
        field = "background",
        name = "校园自习预约助手",
        summary = "帮助学生查看空余自习座位并记录签到",
        platform = "ANDROID",
        durationTag = "COURSE_2W",
        features = listOf("查看空余座位", "签到与离座提醒"),
        alternatives = listOf("群内接龙登记"),
        current = "期末周找空座位耗时",
        variant = 0,
        allowAi = false
    )

    try {
        // 1. 未配置 AI 时，即使 allowAi=true 也不访问外网并返回本地建议
        store.saveAiConfig(
            enabled = false,
            provider = "",
            baseUrl = "",
            apiKey = "",
            model = "",
            visionModel = ""
        )
        val unconfiguredReq = baseReq.copy(allowAi = true)
        val unconfiguredRes = repo.assistPlan(unconfiguredReq).getOrThrow()
        check(!unconfiguredRes.live) { "未配置 AI 时应返回 live=false" }
        check(unconfiguredRes.text == localPlanAssist(unconfiguredReq).text) { "未配置 AI 时应返回本地建议" }

        val interviewLiveQuestion = "用户打开后第一步点击什么并期望看到什么结果？"
        val interviewMultiQuestion = "用户第一步点击哪里？提交失败后界面怎么提示？"
        MockOpenAiServer(
            responses = listOf(
                JSONObject().put("text", liveText).toString(),
                JSONObject().put("text", 12345).toString(),
                JSONObject().put("text", interviewLiveQuestion).toString(),
                JSONObject().put("text", interviewMultiQuestion).toString()
            )
        ).use { server ->
            store.saveAiConfig(
                enabled = true,
                provider = "openai",
                baseUrl = server.baseUrl,
                apiKey = "",
                model = "mock-plan-model",
                visionModel = ""
            )

            // 2. allowAi=false 不发网络请求，直接返回本地建议
            val offlineReq = baseReq.copy(allowAi = false)
            val offlineRes = repo.assistPlan(offlineReq).getOrThrow()
            check(!offlineRes.live) { "allowAi=false 时应返回 live=false" }
            check(offlineRes.text == localPlanAssist(offlineReq).text) { "allowAi=false 时应返回本地建议" }
            check(server.hitCount() == 0) { "allowAi=false 不应触发 HTTP 请求" }

            // 3. allowAi=true 且模型返回合法 JSON text -> live=true
            val liveReq = baseReq.copy(allowAi = true)
            val liveRes = repo.assistPlan(liveReq).getOrThrow()
            check(liveRes.live) { "合法模型响应应返回 live=true" }
            check(liveRes.text == liveText) { "合法模型响应内容不匹配" }
            check(server.hitCount() == 1) { "合法请求应命中一次本地模拟服务" }
            check("chat/completions" in server.requestPath(0)) { "请求路径应为 chat/completions" }
            check("校园自习预约助手" in server.requestBody(0)) { "UTF-8 请求体解析应包含测试项目名" }

            // 4. allowAi=true 但模型返回无效 text（数字）-> 降级本地建议 live=false
            val invalidReq = baseReq.copy(variant = 1, allowAi = true)
            val invalidRes = repo.assistPlan(invalidReq).getOrThrow()
            check(!invalidRes.live) { "无效 text 响应应降级为 live=false" }
            check(invalidRes.text == localPlanAssist(invalidReq).text) { "无效响应应降级为本地建议" }
            check(server.hitCount() == 2) { "第二次请求应命中本地模拟服务" }

            // 5. interview:flow allowAi=false 不命中本地模拟服务，直接返回本地问题
            val interviewOfflineReq = baseReq.copy(
                field = "interview:flow",
                current = "查看空位后点击签到并开启离座提醒",
                alternatives = emptyList(),
                variant = 0,
                allowAi = false
            )
            val interviewOfflineRes = repo.assistPlan(interviewOfflineReq).getOrThrow()
            check(!interviewOfflineRes.live) { "interview allowAi=false 应返回 live=false" }
            check(interviewOfflineRes.text == localPlanAssist(interviewOfflineReq).text) {
                "interview allowAi=false 应返回本地问题"
            }
            check(server.hitCount() == 2) { "interview allowAi=false 不应触发 HTTP 请求" }

            // 6. interview:flow allowAi=true 命中本地模拟服务并返回单一中文问题
            val interviewLiveReq = interviewOfflineReq.copy(allowAi = true)
            val interviewLiveRes = repo.assistPlan(interviewLiveReq).getOrThrow()
            check(interviewLiveRes.live) { "interview 合法单一中文问题应返回 live=true" }
            check(interviewLiveRes.text == interviewLiveQuestion) { "interview 合法响应内容不匹配" }
            check(server.hitCount() == 3) { "interview allowAi=true 应命中第三次本地模拟服务" }

            // 7. interview:flow 模型返回多问响应 -> 降级回退本地问题
            val interviewMultiReq = interviewOfflineReq.copy(variant = 1, allowAi = true)
            val interviewMultiRes = repo.assistPlan(interviewMultiReq).getOrThrow()
            check(!interviewMultiRes.live) { "interview 多问响应应降级为 live=false" }
            check(interviewMultiRes.text == localPlanAssist(interviewMultiReq).text) {
                "interview 多问响应应回退本地问题"
            }
            check(server.hitCount() == 4) { "interview 多问请求应命中第四次本地模拟服务" }
        }
    } finally {
        store.saveAiConfig(
            enabled = saved.aiEnabled,
            provider = saved.aiProvider,
            baseUrl = saved.aiBaseUrl,
            apiKey = saved.aiApiKey,
            model = saved.aiModel,
            visionModel = saved.aiVisionModel
        )
    }
}

private class MockOpenAiServer(
    private val responses: List<String>
) : Closeable {
    private val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).apply {
        soTimeout = 1000
    }
    private val running = AtomicBoolean(true)
    private val hits = AtomicInteger(0)
    private val paths = Collections.synchronizedList(mutableListOf<String>())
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
                    val (requestLine, body) = readHttpRequest(socket.getInputStream())
                    val index = hits.getAndIncrement()
                    paths.add(requestLine)
                    bodies.add(body)
                    val content = responses.getOrNull(index) ?: JSONObject().put("text", 0).toString()
                    writeJsonResponse(socket.getOutputStream(), openAiChatResponse(content))
                }
            }
        }
    }, "plan-assist-mock-openai").apply {
        isDaemon = true
        start()
    }

    fun hitCount(): Int = hits.get()
    fun requestPath(index: Int): String = paths.getOrElse(index) { "" }
    fun requestBody(index: Int): String = bodies.getOrElse(index) { "" }

    override fun close() {
        running.set(false)
        runCatching { server.close() }
        runCatching { thread.join(2000) }
    }
}

private fun openAiChatResponse(content: String): String =
    JSONObject()
        .put("id", "chatcmpl-smoke")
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
                            .put("content", content)
                    )
                    .put("finish_reason", "stop")
            )
        )
        .toString()

private fun writeJsonResponse(output: OutputStream, bodyJson: String) {
    val bodyBytes = bodyJson.toByteArray(Charsets.UTF_8)
    val header = buildString {
        append("HTTP/1.1 200 OK\r\n")
        append("Content-Type: application/json; charset=utf-8\r\n")
        append("Content-Length: ").append(bodyBytes.size).append("\r\n")
        append("Connection: close\r\n")
        append("\r\n")
    }
    output.write(header.toByteArray(Charsets.US_ASCII))
    output.write(bodyBytes)
    output.flush()
}

private fun readHttpRequest(input: InputStream): Pair<String, String> {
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
    val lines = headerBuf.toString(Charsets.UTF_8.name()).split("\r\n")
    val requestLine = lines.firstOrNull().orEmpty()
    val headers = lines.drop(1)
    val contentLength = headers
        .firstOrNull { it.startsWith("content-length:", ignoreCase = true) }
        ?.substringAfter(':')
        ?.trim()
        ?.toIntOrNull()
        ?.coerceIn(0, 1024 * 1024)
    val bodyBytes = when {
        contentLength != null -> readExactBytes(input, contentLength)
        headers.any {
            it.startsWith("transfer-encoding:", ignoreCase = true) &&
                it.contains("chunked", ignoreCase = true)
        } -> readChunkedBytes(input)
        else -> ByteArray(0)
    }
    return requestLine to String(bodyBytes, Charsets.UTF_8)
}

private fun readExactBytes(input: InputStream, length: Int): ByteArray {
    val buf = ByteArray(length)
    var offset = 0
    while (offset < length) {
        val n = input.read(buf, offset, length - offset)
        if (n == -1) return buf.copyOf(offset)
        offset += n
    }
    return buf
}

private fun readChunkedBytes(input: InputStream): ByteArray {
    val out = ByteArrayOutputStream()
    while (out.size() < 1024 * 1024) {
        val sizeLine = readAsciiLine(input)?.substringBefore(';')?.trim().orEmpty()
        val size = sizeLine.toIntOrNull(16) ?: break
        if (size <= 0) break
        out.write(readExactBytes(input, size.coerceAtMost(1024 * 1024 - out.size())))
        readAsciiLine(input)
    }
    return out.toByteArray()
}

private fun readAsciiLine(input: InputStream): String? {
    val line = ByteArrayOutputStream()
    while (line.size() < 1024) {
        val b = input.read()
        if (b == -1) return if (line.size() == 0) null else line.toString(Charsets.US_ASCII.name())
        if (b == '\n'.code) break
        if (b != '\r'.code) line.write(b)
    }
    return line.toString(Charsets.US_ASCII.name())
}
