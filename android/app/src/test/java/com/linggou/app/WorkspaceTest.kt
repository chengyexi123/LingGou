package com.linggou.app

import com.linggou.app.core.local.WorkspaceFile
import com.linggou.app.core.network.*
import com.linggou.app.feature.themes.planningBrief
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WorkspaceTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun restorePreviousVersionAndKeepBrokenFile() {
        val file = File(folder.root, "state")
        val store = WorkspaceFile(file, String::toInt, Int::toString)
        store.save(41)
        store.save(42)
        file.writeText("broken")
        assertEquals(41, store.readOrCreate { error("must not reset") })
        assertEquals("41", file.readText())
        assertTrue(folder.root.listFiles()!!.any { it.name.contains("damaged") && it.readText() == "broken" })
    }

    @Test fun brokenDataWithoutBackupIsNeverReset() {
        val file = folder.newFile().apply { writeText("broken") }
        val store = WorkspaceFile(file, String::toInt, Int::toString)
        assertThrows(IllegalStateException::class.java) { store.readOrCreate { 1 } }
        assertEquals("broken", file.readText())
    }

    @Test fun countOnlyCurrentModeAndRound() {
        val tasks = (1..3).map { ProjectTaskDto(it, "task", isDone = it != 3) }
        val project = ProjectDetailDto(1, "name", tasks = tasks + ProjectTaskDto(4, "team", assigneeType = "HUMAN"))
        assertEquals(67, project.toSummary().progress)
        assertEquals(2, project.toSummary().doneCount)
        assertEquals(0, project.copy(collabMode = "TEAM").toSummary().progress)
        assertEquals(0, project.copy(collabMode = "TEAM", tasks = tasks).toSummary().taskCount)
    }

    @Test fun collisionPreservesPlatformAndReversesAssumptions() {
        val query = AiRemixRequest(keywords = "自习 × 像素风", platform = "WEB", durationTag = "SPRINT_3D")
        val normal = localCollision(query)
        val reversed = localCollision(query.copy(keywords = "反向：" + query.keywords))
        assertEquals("fallback", normal.mode)
        assertEquals(3, normal.proposals.distinctBy { it.title }.size)
        assertTrue(reversed.proposals.all { it.platform == "WEB" && it.durationTag == "SPRINT_3D" })
        assertTrue(reversed.proposals.none { it.title in normal.proposals.map { p -> p.title } })
        assertTrue(normal.proposals.all { it.subtitle.contains("像素风") })
    }

    @Test fun planningBriefFitsBothBackends() {
        val long = "项目想法".repeat(100)
        val proposal = AiThemeProposalDto("演示", long, "ANDROID", "COURSE_2W", List(3) { long }, long)
        val summary = proposal.planningBrief(long)
        assertTrue(summary.length <= 300)
        assertTrue(listOf("灵感来源", "首版功能", "注意").all { it in summary })
    }
}
