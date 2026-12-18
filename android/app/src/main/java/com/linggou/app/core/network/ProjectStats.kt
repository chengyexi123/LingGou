package com.linggou.app.core.network

import kotlin.math.roundToInt

internal fun visibleTasks(tasks: List<ProjectTaskDto>, mode: String): List<ProjectTaskDto> {
    val type = if (mode == "SOLO_AGENTS") "AGENT" else "HUMAN"
    return tasks.filter { it.assigneeType == type }
}

internal fun computeProgress(tasks: List<ProjectTaskDto>, mode: String): Int {
    val visible = visibleTasks(tasks, mode)
    if (visible.isEmpty()) return 0
    return (100.0 * visible.count { it.isDone } / visible.size).roundToInt()
}

internal fun ProjectDetailDto.toSummary(): ProjectSummaryDto {
    val visible = visibleTasks(tasks, collabMode)
    return ProjectSummaryDto(
        id, name, platform, durationTag, collabMode, inviteCode,
        progress = computeProgress(tasks, collabMode),
        taskCount = visible.size,
        doneCount = visible.count { it.isDone },
        memberCount = members.size,
        moodboardCount = moodboard.size,
    )
}
