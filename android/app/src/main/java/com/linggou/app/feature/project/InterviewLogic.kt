package com.linggou.app.feature.project

import com.linggou.app.core.network.PlanAssistRequest
import com.linggou.app.core.network.ProjectDetailDto

internal val interviewFields: List<String> =
    listOf("audience", "features", "flow", "tech", "acceptance")

private const val MAX_ANSWER_LENGTH = 400
private const val SUMMARY_ITEM_MAX = 48
private const val SUMMARY_MAX = 220
private const val MAX_FEATURE_ITEMS = 5
private val spacesRegex = Regex("\\s+")

private val interviewLabels = mapOf(
    "audience" to "目标用户",
    "features" to "核心功能",
    "flow" to "核心流程",
    "tech" to "技术方案",
    "acceptance" to "验收标准",
)

internal fun interviewAnswer(notes: PlanNotes, field: String): String =
    when (requireInterviewField(field)) {
        "audience" -> notes.audience
        "features" -> notes.features
        "flow" -> notes.flow
        "tech" -> notes.tech
        "acceptance" -> notes.acceptance
        else -> error("Unreachable")
    }

internal fun applyInterviewAnswer(notes: PlanNotes, field: String, answer: String): PlanNotes {
    val clipped = clipText(answer.replace("\r\n", "\n").replace('\r', '\n'), MAX_ANSWER_LENGTH)
    return when (requireInterviewField(field)) {
        "audience" -> notes.copy(audience = clipped)
        "features" -> notes.copy(features = clipped)
        "flow" -> notes.copy(flow = clipped)
        "tech" -> notes.copy(tech = clipped)
        "acceptance" -> notes.copy(acceptance = clipped)
        else -> error("Unreachable")
    }
}

internal fun buildInterviewRequest(
    project: ProjectDetailDto,
    notes: PlanNotes,
    field: String,
    allowAi: Boolean,
): PlanAssistRequest {
    val validField = requireInterviewField(field)
    val summary = interviewFields.asSequence()
        .filter { it != validField }
        .mapNotNull { other ->
            val text = interviewAnswer(notes, other).replace(spacesRegex, " ").trim()
            if (text.isEmpty()) null else "${interviewLabels.getValue(other)}：${clipText(text, SUMMARY_ITEM_MAX)}"
        }
        .joinToString("；")
        .let { clipText(it, SUMMARY_MAX) }
    val featureList = notes.features.lines().map(String::trim).filter(String::isNotEmpty).take(MAX_FEATURE_ITEMS)
    return PlanAssistRequest(
        field = "interview:$validField",
        name = project.name.trim(),
        summary = summary,
        platform = project.platform.trim(),
        durationTag = project.durationTag.trim(),
        features = featureList,
        alternatives = emptyList(),
        current = clipText(interviewAnswer(notes, validField).trim(), MAX_ANSWER_LENGTH),
        allowAi = allowAi,
    )
}

private fun requireInterviewField(field: String): String {
    require(field in interviewFields) { "Unsupported interview field: $field" }
    return field
}

private fun clipText(text: String, maxChars: Int): String {
    if (text.length <= maxChars) return text
    val end = if (maxChars > 0 && text[maxChars - 1].isHighSurrogate()) maxChars - 1 else maxChars
    return text.substring(0, end)
}
