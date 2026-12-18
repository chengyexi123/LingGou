package com.linggou.app.core.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert

@Entity(tableName = "workspace_meta")
data class WorkspaceMetaEntity(
    @PrimaryKey val id: Int = META_ROW_ID,
    val nextExampleId: Int,
    val nextPaletteId: Int,
    val nextProjectId: Int,
    val nextTaskId: Int,
    val nextMoodboardId: Int,
    val nextSkillId: Int,
) {
    companion object {
        const val META_ROW_ID: Int = 1
    }
}

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val description: String,
    val platform: String,
    val durationTag: String,
    val collabMode: String,
    val inviteCode: String,
    val ownerId: Int,
    val themeId: Int?,
    val paletteName: String?,
    val layoutTemplateJson: String?,
    val pageSkillJson: String?,
    val agentRolesJson: String,
    val paletteJson: String,
    val progress: Int,
    val position: Int,
)

@Entity(
    tableName = "project_members",
    primaryKeys = ["projectId", "userId"],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["projectId"])],
)
data class ProjectMemberEntity(
    val projectId: Int,
    val userId: Int,
    val nickname: String,
    val account: String,
    val avatarColor: String,
    val role: String,
    val position: Int,
)

@Entity(
    tableName = "moodboard_items",
    primaryKeys = ["projectId", "id"],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["projectId"])],
)
data class MoodboardItemEntity(
    val projectId: Int,
    val id: Int,
    val uiExampleId: Int,
    val title: String,
    val techStack: String,
    val coverImageUrl: String,
    val paletteJson: String,
    val note: String,
    val addedBy: String,
    val position: Int,
)

@Entity(
    tableName = "project_tasks",
    primaryKeys = ["projectId", "id"],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["projectId"])],
)
data class ProjectTaskEntity(
    val projectId: Int,
    val id: Int,
    val title: String,
    val priority: String,
    val isDone: Boolean,
    val assigneeType: String,
    val assigneeUserId: Int?,
    val assigneeLabel: String,
    val agentBrief: String?,
    val dependsOnTaskId: Int?,
    val sortOrder: Int,
    val position: Int,
)

@Entity(tableName = "examples")
data class ExampleEntity(
    @PrimaryKey val id: Int,
    val title: String,
    val payloadJson: String,
    val position: Int,
)

@Entity(tableName = "palettes")
data class PaletteEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val payloadJson: String,
    val position: Int,
)

@Entity(tableName = "layouts")
data class LayoutEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val payloadJson: String,
    val position: Int,
)

@Entity(tableName = "themes")
data class ThemeEntity(
    @PrimaryKey val id: Int,
    val title: String,
    val payloadJson: String,
    val position: Int,
)

@Entity(tableName = "skills")
data class SkillEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val payloadJson: String,
    val position: Int,
)

@Dao
interface WorkspaceDao {
    @Query("SELECT * FROM workspace_meta WHERE id = 1 LIMIT 1")
    fun getMeta(): WorkspaceMetaEntity?

    @Upsert
    fun upsertMeta(meta: WorkspaceMetaEntity)

    @Query("SELECT * FROM projects ORDER BY position ASC")
    fun getProjects(): List<ProjectEntity>

    @Upsert
    fun upsertProjects(items: List<ProjectEntity>)

    @Delete
    fun deleteProjects(items: List<ProjectEntity>)

    @Query("SELECT * FROM project_members ORDER BY projectId ASC, position ASC")
    fun getProjectMembers(): List<ProjectMemberEntity>

    @Upsert
    fun upsertProjectMembers(items: List<ProjectMemberEntity>)

    @Delete
    fun deleteProjectMembers(items: List<ProjectMemberEntity>)

    @Query("SELECT * FROM moodboard_items ORDER BY projectId ASC, position ASC")
    fun getMoodboardItems(): List<MoodboardItemEntity>

    @Upsert
    fun upsertMoodboardItems(items: List<MoodboardItemEntity>)

    @Delete
    fun deleteMoodboardItems(items: List<MoodboardItemEntity>)

    @Query("SELECT * FROM project_tasks ORDER BY projectId ASC, position ASC")
    fun getProjectTasks(): List<ProjectTaskEntity>

    @Upsert
    fun upsertProjectTasks(items: List<ProjectTaskEntity>)

    @Delete
    fun deleteProjectTasks(items: List<ProjectTaskEntity>)

    @Query("SELECT * FROM examples ORDER BY position ASC")
    fun getExamples(): List<ExampleEntity>

    @Upsert
    fun upsertExamples(items: List<ExampleEntity>)

    @Delete
    fun deleteExamples(items: List<ExampleEntity>)

    @Query("SELECT * FROM palettes ORDER BY position ASC")
    fun getPalettes(): List<PaletteEntity>

    @Upsert
    fun upsertPalettes(items: List<PaletteEntity>)

    @Delete
    fun deletePalettes(items: List<PaletteEntity>)

    @Query("SELECT * FROM layouts ORDER BY position ASC")
    fun getLayouts(): List<LayoutEntity>

    @Upsert
    fun upsertLayouts(items: List<LayoutEntity>)

    @Delete
    fun deleteLayouts(items: List<LayoutEntity>)

    @Query("SELECT * FROM themes ORDER BY position ASC")
    fun getThemes(): List<ThemeEntity>

    @Upsert
    fun upsertThemes(items: List<ThemeEntity>)

    @Delete
    fun deleteThemes(items: List<ThemeEntity>)

    @Query("SELECT * FROM skills ORDER BY position ASC")
    fun getSkills(): List<SkillEntity>

    @Upsert
    fun upsertSkills(items: List<SkillEntity>)

    @Delete
    fun deleteSkills(items: List<SkillEntity>)
}

@Database(
    entities = [
        WorkspaceMetaEntity::class,
        ProjectEntity::class,
        ProjectMemberEntity::class,
        MoodboardItemEntity::class,
        ProjectTaskEntity::class,
        ExampleEntity::class,
        PaletteEntity::class,
        LayoutEntity::class,
        ThemeEntity::class,
        SkillEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class WorkspaceDatabase : RoomDatabase() {
    abstract fun workspaceDao(): WorkspaceDao

    companion object {
        const val DB_NAME: String = "linggou.db"

        fun create(context: Context): WorkspaceDatabase {
            val appContext = context.applicationContext ?: context
            return Room.databaseBuilder(
                appContext,
                WorkspaceDatabase::class.java,
                DB_NAME,
            ).build()
        }
    }
}
