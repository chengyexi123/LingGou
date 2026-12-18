package com.linggou.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.linggou.app.core.local.LocalDbState
import com.linggou.app.core.local.LocalWorkspaceStore
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

internal suspend fun checkWorkspace(context: Context, migration: Boolean): Unit =
    withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath("linggou.db")
        check(dbFile.length() > 0L) { "Database file linggou.db is missing or empty" }

        val state = LocalWorkspaceStore(context).read()

        if (migration) {
            val legacyFile = File(context.filesDir, "linggou_local_db_v1.json")
            check(legacyFile.isFile) { "Legacy workspace JSON file is missing" }
            val expected = Json { ignoreUnknownKeys = true }
                .decodeFromString(LocalDbState.serializer(), legacyFile.readText())
            check(expected == state) { "Migrated workspace state does not match legacy JSON" }
        }

        SQLiteDatabase.openDatabase(
            dbFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY,
        ).use { db ->
            db.rawQuery("PRAGMA foreign_key_check", null).use { cursor ->
                check(!cursor.moveToFirst()) { "SQLite foreign_key_check failed" }
            }

            db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                check(
                    cursor.moveToFirst() &&
                        cursor.getString(0).equals("ok", ignoreCase = true) &&
                        !cursor.moveToNext(),
                ) { "SQLite integrity_check failed" }
            }

            val expectedTasks = state.projects.sumOf { it.tasks.size }
            val expectedMembers = state.projects.sumOf { it.members.size }
            val expectedMoodboard = state.projects.sumOf { it.moodboard.size }

            check(
                db.queryCount(
                    "SELECT COUNT(*) FROM project_tasks t INNER JOIN projects p ON t.projectId = p.id",
                ) == expectedTasks,
            ) { "Joined project_tasks count mismatch" }

            val tableCounts = listOf(
                "projects" to state.projects.size,
                "project_tasks" to expectedTasks,
                "project_members" to expectedMembers,
                "moodboard_items" to expectedMoodboard,
                "examples" to state.examples.size,
                "palettes" to state.palettes.size,
                "themes" to state.themes.size,
                "layouts" to state.layouts.size,
                "skills" to state.skills.size,
                "workspace_meta" to 1,
            )
            for ((table, expectedCount) in tableCounts) {
                check(db.queryCount("SELECT COUNT(*) FROM $table") == expectedCount) {
                    "Row count mismatch for table $table"
                }
            }
        }
    }

private fun SQLiteDatabase.queryCount(sql: String): Int =
    rawQuery(sql, null).use { cursor ->
        check(cursor.moveToFirst()) { "Count query returned no rows" }
        cursor.getInt(0)
    }
