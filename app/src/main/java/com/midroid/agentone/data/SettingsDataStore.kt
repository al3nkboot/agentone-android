package com.midroid.agentone.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class SettingsDataStore(
    private val dataStore: DataStore<Preferences>,
    private val secretBox: SecretBox,
    private val onReadError: () -> Unit = {}
) {

    companion object {
        val BASE_URL = stringPreferencesKey("base_url")
        val API_KEY_ENCRYPTED = stringPreferencesKey("api_key_encrypted")
        val MODEL = stringPreferencesKey("model")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val MAX_TOKENS = intPreferencesKey("max_tokens")

        const val DEFAULT_BASE_URL = "https://openrouter.ai/api/v1"
        const val DEFAULT_MODEL = "openrouter/auto"
        const val DEFAULT_MAX_TOKENS = 4096
        val MIGRATION_DONE = booleanPreferencesKey("migration_done")
    }

    // A corrupted/unreadable settings file must not crash the app on launch:
    // fall back to defaults and let the UI show an error instead.
    val settings: Flow<Settings> = dataStore.data
        .catch { e ->
            if (e is IOException) {
                onReadError()
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else throw e
        }
        .map { prefs ->
        val apiKey = if (prefs.contains(API_KEY_ENCRYPTED)) {
            try {
                secretBox.decrypt(prefs[API_KEY_ENCRYPTED] ?: "")
            } catch (e: Exception) {
                ""
            }
        } else {
            ""
        }

        Settings(
            baseUrl = prefs[BASE_URL] ?: DEFAULT_BASE_URL,
            apiKey = apiKey,
            model = prefs[MODEL] ?: DEFAULT_MODEL,
            systemPrompt = prefs[SYSTEM_PROMPT] ?: "",
            maxTokens = prefs[MAX_TOKENS] ?: DEFAULT_MAX_TOKENS
        )
        }

    suspend fun save(settings: Settings) {
        dataStore.edit { prefs ->
            prefs[BASE_URL] = settings.baseUrl
            if (settings.apiKey.isNotBlank()) {
                try {
                    prefs[API_KEY_ENCRYPTED] = secretBox.encrypt(settings.apiKey)
                } catch (e: Exception) {
                    throw EncryptionException("Failed to encrypt API key", e)
                }
            } else {
                prefs.remove(API_KEY_ENCRYPTED)
            }
            prefs[MODEL] = settings.model
            prefs[SYSTEM_PROMPT] = settings.systemPrompt
            prefs[MAX_TOKENS] = settings.maxTokens
        }
    }

    suspend fun migrateIfNeeded(): Boolean {
        var migrated = false
        dataStore.edit { prefs ->
            if (!prefs.contains(MIGRATION_DONE)) {
                if (prefs.contains(stringPreferencesKey("api_key"))) {
                    val oldApiKey = prefs[stringPreferencesKey("api_key")] ?: ""
                    if (oldApiKey.isNotBlank()) {
                        try {
                            prefs[API_KEY_ENCRYPTED] = secretBox.encrypt(oldApiKey)
                        } catch (e: Exception) {
                            throw EncryptionException("Failed to encrypt API key during migration", e)
                        }
                    }
                    prefs.remove(stringPreferencesKey("api_key"))
                    prefs[MIGRATION_DONE] = true
                    migrated = true
                } else {
                    prefs[MIGRATION_DONE] = true
                }
            }
        }
        return migrated
    }
}

data class Settings(
    val baseUrl: String = SettingsDataStore.DEFAULT_BASE_URL,
    val apiKey: String = "",
    val model: String = SettingsDataStore.DEFAULT_MODEL,
    val systemPrompt: String = "",
    val maxTokens: Int = SettingsDataStore.DEFAULT_MAX_TOKENS
)

class EncryptionException(message: String, cause: Throwable? = null) : Exception(message, cause)
