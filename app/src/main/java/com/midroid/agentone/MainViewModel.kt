package com.midroid.agentone

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.midroid.agentone.data.ChatApi
import com.midroid.agentone.data.ChatMessage
import com.midroid.agentone.data.Settings
import com.midroid.agentone.data.SettingsDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AgentOneApplication
    private val dataStore = SettingsDataStore(app.settingsDataStore)

    private val _currentScreen = MutableStateFlow(Screen.Chat)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    val settings = dataStore.settings

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun selectScreen(screen: Screen) {
        _currentScreen.value = screen
    }

    fun saveSettings(settings: Settings) {
        viewModelScope.launch {
            dataStore.save(settings)
        }
    }

    fun sendMessage(text: String, settings: Settings) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        if (settings.apiKey.isBlank()) {
            _error.value = getApplication<Application>().getString(R.string.error_missing_api_key)
            return
        }

        _messages.value = _messages.value + ChatMessage("user", trimmed)
        _isLoading.value = true
        _error.value = null

        val history = _messages.value
        viewModelScope.launch {
            try {
                val reply = withContext(Dispatchers.IO) {
                    fetchCompletion(settings, history)
                }
                _messages.value = _messages.value + ChatMessage("assistant", reply)
            } catch (e: Exception) {
                _error.value = e.message ?: "Unknown error"
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun fetchCompletion(settings: Settings, history: List<ChatMessage>): String {
        val url = URL("${settings.baseUrl.trimEnd('/')}/chat/completions")
        val connection = url.openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Authorization", "Bearer ${settings.apiKey}")
            connection.doOutput = true
            connection.useCaches = false
            connection.connectTimeout = 30_000
            connection.readTimeout = 60_000

            val body = ChatApi().buildRequestBody(settings.model, history)
            connection.outputStream.use { os ->
                os.write(body.toByteArray(Charsets.UTF_8))
                os.flush()
            }

            val responseCode = connection.responseCode
            val responseText = if (responseCode in 200..299) {
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "HTTP $responseCode"
            }

            if (responseCode !in 200..299) {
                throw RuntimeException("Server returned $responseCode: $responseText")
            }

            ChatApi().parseResponse(responseText)
        } finally {
            connection.disconnect()
        }
    }
}
