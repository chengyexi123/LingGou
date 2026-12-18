package com.linggou.app.core.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private const val DEFAULT_SERVER_URL = "http://10.0.2.2:3000/"
const val DEFAULT_DEEPSEEK_PROVIDER = "DeepSeek"
const val DEFAULT_DEEPSEEK_BASE_URL = "https://api.deepseek.com/v1"
const val DEFAULT_DEEPSEEK_MODEL = "deepseek-flash"

private val Context.dataStore by preferencesDataStore(name = "linggou_session")

@kotlinx.serialization.Serializable
data class SessionState(
    val offlineMode: Boolean = true,
    val token: String = "",
    val userId: Int = 0,
    val account: String = "",
    val nickname: String = "林同学",
    val baseUrl: String = DEFAULT_SERVER_URL,
    val activeProjectId: Int = 0,
    val inspirations: List<String> = emptyList(),
    val aiEnabled: Boolean = false,
    val aiProvider: String = DEFAULT_DEEPSEEK_PROVIDER,
    val aiBaseUrl: String = DEFAULT_DEEPSEEK_BASE_URL,
    val aiApiKey: String = "",
    val aiModel: String = DEFAULT_DEEPSEEK_MODEL,
    val aiVisionModel: String = "",
) {
    val isLoggedIn: Boolean get() = offlineMode || token.isNotBlank()
    val isAiConfigured: Boolean
        get() = aiEnabled && aiBaseUrl.isNotBlank() && (
            aiApiKey.isNotBlank() ||
                aiBaseUrl.contains("10.0.2.2") ||
                aiBaseUrl.contains("127.0.0.1") ||
                aiBaseUrl.contains("localhost")
            )
}

class SessionStore(private val context: Context) {
    private object Keys {
        val OFFLINE_MODE = booleanPreferencesKey("offline_mode")
        val TOKEN = stringPreferencesKey("token")
        val USER_ID = intPreferencesKey("user_id")
        val ACCOUNT = stringPreferencesKey("account")
        val NICKNAME = stringPreferencesKey("nickname")
        val BASE_URL = stringPreferencesKey("base_url")
        val LOCAL_PROJECT_ID = intPreferencesKey("local_project_id")
        val ACTIVE_PROJECT_ID = intPreferencesKey("active_project_id")
        val INSPIRATIONS = stringPreferencesKey("inspiration_basket")
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_VISION_MODEL = stringPreferencesKey("ai_vision_model")
    }

    val sessionFlow: Flow<SessionState> = context.dataStore.data.map { prefs ->
        SessionState(
            offlineMode = prefs[Keys.OFFLINE_MODE] ?: true,
            token = prefs[Keys.TOKEN] ?: "",
            userId = prefs[Keys.USER_ID] ?: 0,
            account = prefs[Keys.ACCOUNT] ?: "",
            nickname = prefs[Keys.NICKNAME]?.takeIf { it.isNotBlank() } ?: "林同学",
            baseUrl = prefs[Keys.BASE_URL] ?: DEFAULT_SERVER_URL,
            activeProjectId = prefs[if (prefs[Keys.OFFLINE_MODE] != false) Keys.LOCAL_PROJECT_ID else Keys.ACTIVE_PROJECT_ID] ?: 0,
            inspirations = basket(prefs[Keys.INSPIRATIONS]),
            aiEnabled = prefs[Keys.AI_ENABLED] ?: false,
            aiProvider = prefs[Keys.AI_PROVIDER] ?: DEFAULT_DEEPSEEK_PROVIDER,
            aiBaseUrl = prefs[Keys.AI_BASE_URL] ?: DEFAULT_DEEPSEEK_BASE_URL,
            aiApiKey = prefs[Keys.AI_API_KEY] ?: "",
            aiModel = prefs[Keys.AI_MODEL] ?: DEFAULT_DEEPSEEK_MODEL,
            aiVisionModel = prefs[Keys.AI_VISION_MODEL] ?: "",
        )
    }

    suspend fun current(): SessionState = sessionFlow.first()

    private fun basket(raw: String?): List<String> =
        raw?.let { Json.decodeFromString<List<String>>(it) }.orEmpty()

    suspend fun addInspiration(text: String): Boolean {
        val value = text.trim()
        if (value.isEmpty() || value.length > 32) return false
        var added = false
        context.dataStore.edit { prefs ->
            val current = basket(prefs[Keys.INSPIRATIONS])
            if (current.size < 8 && current.none { it.equals(value, ignoreCase = true) }) {
                prefs[Keys.INSPIRATIONS] = Json.encodeToString(current + value)
                added = true
            }
        }
        return added
    }

    suspend fun removeInspiration(text: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.INSPIRATIONS] = Json.encodeToString(basket(prefs[Keys.INSPIRATIONS]) - text)
        }
    }

    suspend fun setOfflineMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.OFFLINE_MODE] = enabled
        }
    }

    suspend fun saveAuth(token: String, userId: Int, account: String, nickname: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TOKEN] = token
            prefs[Keys.USER_ID] = userId
            prefs[Keys.ACCOUNT] = account
            prefs[Keys.NICKNAME] = nickname
        }
    }

    suspend fun clearAuth() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.TOKEN)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.ACCOUNT)
            prefs.remove(Keys.ACTIVE_PROJECT_ID)
        }
    }

    suspend fun updateBaseUrl(url: String) {
        val normalized = normalizeUrl(url)
        context.dataStore.edit { prefs ->
            if (normalized != (prefs[Keys.BASE_URL] ?: DEFAULT_SERVER_URL)) {
                prefs.remove(Keys.TOKEN)
                prefs.remove(Keys.USER_ID)
                prefs.remove(Keys.ACCOUNT)
                prefs.remove(Keys.ACTIVE_PROJECT_ID)
            }
            prefs[Keys.BASE_URL] = normalized
        }
    }

    suspend fun updateNickname(nickname: String) {
        val clean = nickname.trim().ifBlank { "林同学" }
        context.dataStore.edit { prefs ->
            prefs[Keys.NICKNAME] = clean
        }
    }

    suspend fun setActiveProjectId(projectId: Int) {
        context.dataStore.edit { prefs ->
            prefs[if (prefs[Keys.OFFLINE_MODE] != false) Keys.LOCAL_PROJECT_ID else Keys.ACTIVE_PROJECT_ID] = projectId
        }
    }

    suspend fun saveAiConfig(
        enabled: Boolean,
        provider: String,
        baseUrl: String,
        apiKey: String,
        model: String,
        visionModel: String,
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_ENABLED] = enabled
            prefs[Keys.AI_PROVIDER] = provider.trim().ifBlank { "Custom" }
            prefs[Keys.AI_BASE_URL] = baseUrl.trim().trimEnd('/')
            prefs[Keys.AI_API_KEY] = apiKey.trim()
            prefs[Keys.AI_MODEL] = model.trim()
            prefs[Keys.AI_VISION_MODEL] = visionModel.trim()
        }
    }

    companion object {
        fun normalizeUrl(raw: String): String {
            var trimmed = raw.trim()
            if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                trimmed = "http://$trimmed"
            }
            if (!trimmed.endsWith("/")) {
                trimmed = "$trimmed/"
            }
            return trimmed
        }
    }
}
