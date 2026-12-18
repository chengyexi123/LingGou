package com.linggou.app.feature.project

import android.content.Context
import com.linggou.app.core.local.SessionState
import kotlinx.serialization.json.Json

internal object IdeaDraftStore {
    private const val PREFS_NAME = "linggou_creation_draft_store"
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun key(session: SessionState): String =
        "idea_draft_${draftScopeKey(session.offlineMode, session.baseUrl, session.userId)}"

    fun load(context: Context, session: SessionState): IdeaDraft = runCatching {
        val raw = prefs(context).getString(key(session), null) ?: return@runCatching IdeaDraft()
        json.decodeFromString(IdeaDraft.serializer(), raw)
    }.getOrDefault(IdeaDraft())

    fun save(context: Context, session: SessionState, draft: IdeaDraft): Boolean = runCatching {
        writeDraft(context, session, draft).commit()
    }.getOrDefault(false)

    fun saveAsync(context: Context, session: SessionState, draft: IdeaDraft) {
        runCatching {
            writeDraft(context, session, draft).apply()
        }
    }

    private fun writeDraft(context: Context, session: SessionState, draft: IdeaDraft) =
        prefs(context).edit().apply {
            if (!draft.hasContent && draft.platform == "ANDROID") {
                remove(key(session))
            } else {
                putString(key(session), json.encodeToString(IdeaDraft.serializer(), draft))
            }
        }

    fun clear(context: Context, session: SessionState): Boolean = runCatching {
        prefs(context).edit().remove(key(session)).commit()
    }.getOrDefault(false)
}
