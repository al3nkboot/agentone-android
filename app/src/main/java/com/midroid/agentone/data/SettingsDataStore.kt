package com.midroid.agentone.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsDataStore(private val dataStore: DataStore<Preferences>) {

    companion object {
        val BASE_URL = stringPreferencesKey("base_url")
        val API_KEY = stringPreferencesKey("api_key")
        val MODEL = stringPreferencesKey("model")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val MAX_TOKENS = intPreferencesKey("max_tokens")

        const val DEFAULT_BASE_URL = "https://openrouter.ai/api/v1"
        const val DEFAULT_MODEL = "openrouter/auto"
        const val DEFAULT_MAX_TOKENS = 4096
    }

    val settings: Flow<Settings> = dataStore.data.map { prefs ->
        Settings(
            baseUrl = prefs[BASE_URL] ?: DEFAULT_BASE_URL,
            apiKey = prefs[API_KEY] ?: "",
            model = prefs[MODEL] ?: DEFAULT_MODEL,
            systemPrompt = prefs[SYSTEM_PROMPT] ?: "",
            maxTokens = prefs[MAX_TOKENS] ?: DEFAULT_MAX_TOKENS
        )
    }

    suspend fun save(settings: Settings) {
        dataStore.edit { prefs ->
            prefs[BASE_URL] = settings.baseUrl
            prefs[API_KEY] = settings.apiKey
            prefs[MODEL] = settings.model
            prefs[SYSTEM_PROMPT] = settings.systemPrompt
            prefs[MAX_TOKENS] = settings.maxTokens
        }
    }
}

data class Settings(
    val baseUrl: String = SettingsDataStore.DEFAULT_BASE_URL,
    val apiKey: String = "",
    val model: String = SettingsDataStore.DEFAULT_MODEL,
    val systemPrompt: String = "",
    val maxTokens: Int = SettingsDataStore.DEFAULT_MAX_TOKENS
)
