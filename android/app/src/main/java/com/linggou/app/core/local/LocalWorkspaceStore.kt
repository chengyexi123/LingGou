package com.linggou.app.core.local

import android.content.Context
import android.net.Uri
import com.linggou.app.core.network.ColorPaletteDto
import com.linggou.app.core.network.LayoutTemplateDto
import com.linggou.app.core.network.MoodboardItemDto
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.ProjectMemberDto
import com.linggou.app.core.network.ProjectTaskDto
import com.linggou.app.core.network.ProjectThemeDto
import com.linggou.app.core.network.UiExampleDetailDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Callable

class LocalWorkspaceStore(private val context: Context) {
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }
    private val stringListSerializer = ListSerializer(String.serializer())
    private val db: WorkspaceDatabase by lazy { WorkspaceDatabase.create(context) }

    private val legacyDbFile: File
        get() = File(context.filesDir, "linggou_local_db_v1.json")

    private val legacyBackupFile: File
        get() = File(legacyDbFile.path + ".bak")

    private val uploadsDir: File
        get() = File(context.filesDir, "local_uploads").apply { mkdirs() }

    @Volatile
    private var cached: LocalDbState? = null

    suspend fun read(nickname: String = "林同学"): LocalDbState = mutex.withLock {
        loadLocked(nickname)
    }

    suspend fun <T> update(
        nickname: String = "林同学",
        transform: (LocalDbState) -> Pair<LocalDbState, T>,
    ): T = mutex.withLock {
        val current = loadLocked(nickname)
        val (next, result) = transform(current)
        if (next != current) {
            saveDiffLocked(current, next)
        }
        result
    }

    suspend fun resetToSeed(nickname: String = "林同学"): LocalDbState = mutex.withLock {
        val fresh = LocalSeedData.createInitialState(nickname)
        validateState(fresh)
        val target = toSnapshot(fresh)
        withContext(Dispatchers.IO + NonCancellable) {
            db.runInTransaction(Callable {
                val dao = db.workspaceDao()
                applyDiff(dao, readSnapshotFromDao(dao), target)
            })
            cached = fresh
        }
        fresh
    }

    suspend fun saveUserImage(uri: Uri, prefix: String): String = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("无法读取所选图片")
        val mime = context.contentResolver.getType(uri) ?: "image/png"
        val ext = when {
            mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
            mime.contains("webp") -> "webp"
            else -> "png"
        }
        val outFile = File(uploadsDir, "${prefix}_${System.currentTimeMillis()}.$ext")
        outFile.writeBytes(bytes)
        Uri.fromFile(outFile).toString()
    }

    private suspend fun loadLocked(nickname: String): LocalDbState {
        cached?.let { return it }
        return withContext(Dispatchers.IO) {
            val loaded = db.runInTransaction(Callable {
                val dao = db.workspaceDao()
                if (dao.getMeta() != null) {
                    readStateFromDao(dao)
                } else {
                    val initial = resolveInitialState(nickname)
                    validateState(initial)
                    applyDiff(dao, readSnapshotFromDao(dao), toSnapshot(initial))
                    val verified = readStateFromDao(dao)
                    check(verified == initial) { "本地数据迁移校验失败，已回滚事务" }
                    verified
                }
            })
            cached = loaded
            loaded
        }
    }

    private suspend fun saveDiffLocked(previous: LocalDbState, next: LocalDbState) {
        validateState(next)
        val previousSnapshot = toSnapshot(previous)
        val nextSnapshot = toSnapshot(next)
        withContext(Dispatchers.IO + NonCancellable) {
            db.runInTransaction(Callable {
                applyDiff(db.workspaceDao(), previousSnapshot, nextSnapshot)
            })
            cached = next
        }
    }

    private fun resolveInitialState(nickname: String): LocalDbState {
        val mainExists = legacyDbFile.exists()
        val backupExists = legacyBackupFile.exists()
        if (!mainExists && !backupExists) {
            return LocalSeedData.createInitialState(nickname)
        }
        var primaryError: IllegalArgumentException? = null
        if (mainExists) {
            val mainText = legacyDbFile.readText()
            try {
                return decodeAndValidateLegacy(mainText)
            } catch (e: IllegalArgumentException) {
                primaryError = e
            }
        }
        if (!backupExists) {
            throw IllegalStateException("本地旧数据文件格式损坏，无法读取，已保留原文件", primaryError)
        }
        val backupText = legacyBackupFile.readText()
        return try {
            decodeAndValidateLegacy(backupText)
        } catch (e: IllegalArgumentException) {
            val message = if (mainExists) {
                "本地旧数据及备份文件均已损坏，无法读取，已保留原文件"
            } else {
                "本地旧备份文件格式损坏，无法读取，已保留原文件"
            }
            throw IllegalStateException(message, e)
        }
    }

    private fun decodeAndValidateLegacy(text: String): LocalDbState {
        val decoded = json.decodeFromString(LocalDbState.serializer(), text)
        validateState(decoded)
        return decoded
    }

    private fun validateState(state: LocalDbState) {
        requireUniqueKeys(state.examples, "examples") { it.id }
        requireUniqueKeys(state.palettes, "palettes") { it.id }
        requireUniqueKeys(state.layouts, "layouts") { it.id }
        requireUniqueKeys(state.themes, "themes") { it.id }
        requireUniqueKeys(state.skills, "skills") { it.id }
        requireUniqueKeys(state.projects, "projects") { it.id }
        state.projects.forEach { project ->
            requireUniqueKeys(project.members, "project(${project.id}).members") { it.userId }
            requireUniqueKeys(project.moodboard, "project(${project.id}).moodboard") { it.id }
            requireUniqueKeys(project.tasks, "project(${project.id}).tasks") { it.id }
        }
    }

    private inline fun <T, K> requireUniqueKeys(items: List<T>, label: String, keyOf: (T) -> K) {
        val seen = HashSet<K>(items.size)
        for (item in items) {
            val key = keyOf(item)
            require(seen.add(key)) { "本地数据存在重复主键: $label#$key" }
        }
    }

    private fun readSnapshotFromDao(dao: WorkspaceDao): WorkspaceSnapshot = WorkspaceSnapshot(
        meta = dao.getMeta(),
        examples = dao.getExamples(),
        palettes = dao.getPalettes(),
        layouts = dao.getLayouts(),
        themes = dao.getThemes(),
        skills = dao.getSkills(),
        projects = dao.getProjects(),
        members = dao.getProjectMembers(),
        moodboard = dao.getMoodboardItems(),
        tasks = dao.getProjectTasks(),
    )

    private fun readStateFromDao(dao: WorkspaceDao): LocalDbState {
        val snapshot = readSnapshotFromDao(dao)
        val meta = checkNotNull(snapshot.meta) { "数据库元数据缺失" }
        val membersByProject = snapshot.members.groupBy { it.projectId }
        val moodboardByProject = snapshot.moodboard.groupBy { it.projectId }
        val tasksByProject = snapshot.tasks.groupBy { it.projectId }

        return LocalDbState(
            examples = snapshot.examples.map {
                json.decodeFromString(UiExampleDetailDto.serializer(), it.payloadJson)
            },
            palettes = snapshot.palettes.map {
                json.decodeFromString(ColorPaletteDto.serializer(), it.payloadJson)
            },
            layouts = snapshot.layouts.map {
                json.decodeFromString(LayoutTemplateDto.serializer(), it.payloadJson)
            },
            themes = snapshot.themes.map {
                json.decodeFromString(ProjectThemeDto.serializer(), it.payloadJson)
            },
            projects = snapshot.projects.map { entity ->
                ProjectDetailDto(
                    id = entity.id,
                    name = entity.name,
                    description = entity.description,
                    platform = entity.platform,
                    durationTag = entity.durationTag,
                    collabMode = entity.collabMode,
                    inviteCode = entity.inviteCode,
                    ownerId = entity.ownerId,
                    themeId = entity.themeId,
                    paletteName = entity.paletteName,
                    layoutTemplate = entity.layoutTemplateJson?.let {
                        json.decodeFromString(LayoutTemplateDto.serializer(), it)
                    },
                    pageSkill = entity.pageSkillJson?.let {
                        json.decodeFromString(PageSkillDto.serializer(), it)
                    },
                    agentRoles = json.decodeFromString(stringListSerializer, entity.agentRolesJson),
                    palette = json.decodeFromString(stringListSerializer, entity.paletteJson),
                    progress = entity.progress,
                    members = membersByProject[entity.id].orEmpty().map { m ->
                        ProjectMemberDto(
                            userId = m.userId,
                            nickname = m.nickname,
                            account = m.account,
                            avatarColor = m.avatarColor,
                            role = m.role,
                        )
                    },
                    moodboard = moodboardByProject[entity.id].orEmpty().map { item ->
                        MoodboardItemDto(
                            id = item.id,
                            uiExampleId = item.uiExampleId,
                            title = item.title,
                            techStack = item.techStack,
                            coverImageUrl = item.coverImageUrl,
                            palette = json.decodeFromString(stringListSerializer, item.paletteJson),
                            note = item.note,
                            addedBy = item.addedBy,
                        )
                    },
                    tasks = tasksByProject[entity.id].orEmpty().map { task ->
                        ProjectTaskDto(
                            id = task.id,
                            title = task.title,
                            priority = task.priority,
                            isDone = task.isDone,
                            assigneeType = task.assigneeType,
                            assigneeUserId = task.assigneeUserId,
                            assigneeLabel = task.assigneeLabel,
                            agentBrief = task.agentBrief,
                            dependsOnTaskId = task.dependsOnTaskId,
                            sortOrder = task.sortOrder,
                        )
                    },
                )
            },
            skills = snapshot.skills.map {
                json.decodeFromString(PageSkillDto.serializer(), it.payloadJson)
            },
            nextExampleId = meta.nextExampleId,
            nextPaletteId = meta.nextPaletteId,
            nextProjectId = meta.nextProjectId,
            nextTaskId = meta.nextTaskId,
            nextMoodboardId = meta.nextMoodboardId,
            nextSkillId = meta.nextSkillId,
        )
    }

    private fun toSnapshot(state: LocalDbState): WorkspaceSnapshot {
        val members = ArrayList<ProjectMemberEntity>()
        val moodboard = ArrayList<MoodboardItemEntity>()
        val tasks = ArrayList<ProjectTaskEntity>()
        val projects = state.projects.mapIndexed { projectPos, project ->
            project.members.forEachIndexed { pos, m ->
                members.add(
                    ProjectMemberEntity(
                        projectId = project.id,
                        userId = m.userId,
                        nickname = m.nickname,
                        account = m.account,
                        avatarColor = m.avatarColor,
                        role = m.role,
                        position = pos,
                    ),
                )
            }
            project.moodboard.forEachIndexed { pos, item ->
                moodboard.add(
                    MoodboardItemEntity(
                        projectId = project.id,
                        id = item.id,
                        uiExampleId = item.uiExampleId,
                        title = item.title,
                        techStack = item.techStack,
                        coverImageUrl = item.coverImageUrl,
                        paletteJson = json.encodeToString(stringListSerializer, item.palette),
                        note = item.note,
                        addedBy = item.addedBy,
                        position = pos,
                    ),
                )
            }
            project.tasks.forEachIndexed { pos, task ->
                tasks.add(
                    ProjectTaskEntity(
                        projectId = project.id,
                        id = task.id,
                        title = task.title,
                        priority = task.priority,
                        isDone = task.isDone,
                        assigneeType = task.assigneeType,
                        assigneeUserId = task.assigneeUserId,
                        assigneeLabel = task.assigneeLabel,
                        agentBrief = task.agentBrief,
                        dependsOnTaskId = task.dependsOnTaskId,
                        sortOrder = task.sortOrder,
                        position = pos,
                    ),
                )
            }
            ProjectEntity(
                id = project.id,
                name = project.name,
                description = project.description,
                platform = project.platform,
                durationTag = project.durationTag,
                collabMode = project.collabMode,
                inviteCode = project.inviteCode,
                ownerId = project.ownerId,
                themeId = project.themeId,
                paletteName = project.paletteName,
                layoutTemplateJson = project.layoutTemplate?.let {
                    json.encodeToString(LayoutTemplateDto.serializer(), it)
                },
                pageSkillJson = project.pageSkill?.let {
                    json.encodeToString(PageSkillDto.serializer(), it)
                },
                agentRolesJson = json.encodeToString(stringListSerializer, project.agentRoles),
                paletteJson = json.encodeToString(stringListSerializer, project.palette),
                progress = project.progress,
                position = projectPos,
            )
        }

        return WorkspaceSnapshot(
            meta = WorkspaceMetaEntity(
                id = WorkspaceMetaEntity.META_ROW_ID,
                nextExampleId = state.nextExampleId,
                nextPaletteId = state.nextPaletteId,
                nextProjectId = state.nextProjectId,
                nextTaskId = state.nextTaskId,
                nextMoodboardId = state.nextMoodboardId,
                nextSkillId = state.nextSkillId,
            ),
            examples = state.examples.mapIndexed { pos, item ->
                ExampleEntity(
                    id = item.id,
                    title = item.title,
                    payloadJson = json.encodeToString(UiExampleDetailDto.serializer(), item),
                    position = pos,
                )
            },
            palettes = state.palettes.mapIndexed { pos, item ->
                PaletteEntity(
                    id = item.id,
                    name = item.name,
                    payloadJson = json.encodeToString(ColorPaletteDto.serializer(), item),
                    position = pos,
                )
            },
            layouts = state.layouts.mapIndexed { pos, item ->
                LayoutEntity(
                    id = item.id,
                    name = item.name,
                    payloadJson = json.encodeToString(LayoutTemplateDto.serializer(), item),
                    position = pos,
                )
            },
            themes = state.themes.mapIndexed { pos, item ->
                ThemeEntity(
                    id = item.id,
                    title = item.title,
                    payloadJson = json.encodeToString(ProjectThemeDto.serializer(), item),
                    position = pos,
                )
            },
            skills = state.skills.mapIndexed { pos, item ->
                SkillEntity(
                    id = item.id,
                    name = item.name,
                    payloadJson = json.encodeToString(PageSkillDto.serializer(), item),
                    position = pos,
                )
            },
            projects = projects,
            members = members,
            moodboard = moodboard,
            tasks = tasks,
        )
    }

    private fun applyDiff(
        dao: WorkspaceDao,
        previous: WorkspaceSnapshot,
        next: WorkspaceSnapshot,
    ) {
        syncEntities(previous.examples, next.examples, { it.id }, dao::deleteExamples, dao::upsertExamples)
        syncEntities(previous.palettes, next.palettes, { it.id }, dao::deletePalettes, dao::upsertPalettes)
        syncEntities(previous.layouts, next.layouts, { it.id }, dao::deleteLayouts, dao::upsertLayouts)
        syncEntities(previous.themes, next.themes, { it.id }, dao::deleteThemes, dao::upsertThemes)
        syncEntities(previous.skills, next.skills, { it.id }, dao::deleteSkills, dao::upsertSkills)

        val previousProjectsById = previous.projects.associateBy { it.id }
        val nextProjectsById = next.projects.associateBy { it.id }
        val projectsToUpsert = next.projects.filter { previousProjectsById[it.id] != it }
        val projectsToDelete = previous.projects.filter { it.id !in nextProjectsById }

        if (projectsToUpsert.isNotEmpty()) dao.upsertProjects(projectsToUpsert)

        syncEntities(
            previous = previous.members,
            next = next.members,
            keyOf = { it.projectId to it.userId },
            delete = dao::deleteProjectMembers,
            upsert = dao::upsertProjectMembers,
        )
        syncEntities(
            previous = previous.moodboard,
            next = next.moodboard,
            keyOf = { it.projectId to it.id },
            delete = dao::deleteMoodboardItems,
            upsert = dao::upsertMoodboardItems,
        )
        syncEntities(
            previous = previous.tasks,
            next = next.tasks,
            keyOf = { it.projectId to it.id },
            delete = dao::deleteProjectTasks,
            upsert = dao::upsertProjectTasks,
        )

        if (projectsToDelete.isNotEmpty()) dao.deleteProjects(projectsToDelete)

        val nextMeta = requireNotNull(next.meta) { "目标元数据不能为空" }
        if (previous.meta != nextMeta) {
            dao.upsertMeta(nextMeta)
        }
    }

    private inline fun <E, K> syncEntities(
        previous: List<E>,
        next: List<E>,
        keyOf: (E) -> K,
        delete: (List<E>) -> Unit,
        upsert: (List<E>) -> Unit,
    ) {
        val previousByKey = previous.associateBy(keyOf)
        val nextByKey = next.associateBy(keyOf)
        val toDelete = previous.filter { keyOf(it) !in nextByKey }
        val toUpsert = next.filter { previousByKey[keyOf(it)] != it }
        if (toDelete.isNotEmpty()) delete(toDelete)
        if (toUpsert.isNotEmpty()) upsert(toUpsert)
    }

    private data class WorkspaceSnapshot(
        val meta: WorkspaceMetaEntity?,
        val examples: List<ExampleEntity>,
        val palettes: List<PaletteEntity>,
        val layouts: List<LayoutEntity>,
        val themes: List<ThemeEntity>,
        val skills: List<SkillEntity>,
        val projects: List<ProjectEntity>,
        val members: List<ProjectMemberEntity>,
        val moodboard: List<MoodboardItemEntity>,
        val tasks: List<ProjectTaskEntity>,
    )
}
