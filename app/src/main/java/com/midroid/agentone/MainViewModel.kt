package com.midroid.agentone

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.midroid.agentone.data.ChatApi
import com.midroid.agentone.data.ChatMessage
import com.midroid.agentone.data.Settings
import com.midroid.agentone.data.SettingsDataStore
import com.midroid.agentone.data.db.ConversationRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AgentOneApplication
    private val dataStore = SettingsDataStore(app.settingsDataStore)
    private val repository = ConversationRepository(app.database.conversationDao())

    private val _currentScreen = MutableStateFlow(Screen.Chat)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    val settings = dataStore.settings

    private val _currentConversationId = MutableStateFlow<Long?>(null)
    val currentConversationId: StateFlow<Long?> = _currentConversationId.asStateFlow()

    val conversations = repository.conversations.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    val messages: StateFlow<List<ChatMessage>> = _currentConversationId
        .flatMapLatest { id ->
            if (id == null) emptyFlow()
            else repository.getMessages(id).map { dbMessages ->
                dbMessages.map { ChatMessage(it.role, it.content) }
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList()
        )

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        ensureConversation()
    }

    private fun ensureConversation() {
        viewModelScope.launch {
            if (_currentConversationId.value != null) return@launch
            val latest = repository.getMostRecentConversation().stateIn(viewModelScope).value
            _currentConversationId.value = if (latest != null) {
                latest.id
            } else {
                repository.createConversation("", SettingsDataStore.DEFAULT_MODEL)
            }
        }
    }

    fun selectScreen(screen: Screen) {
        _currentScreen.value = screen
    }

    fun saveSettings(settings: Settings) {
        viewModelScope.launch {
            dataStore.save(settings)
        }
    }

    fun newChat(settings: Settings) {
        viewModelScope.launch {
            val id = repository.createConversation("", settings.model)
            _currentConversationId.value = id
        }
    }

    fun selectConversation(id: Long) {
        _currentConversationId.value = id
    }

    fun renameConversation(id: Long, title: String) {
        viewModelScope.launch {
            repository.renameConversation(id, title)
        }
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            val conversation = conversations.value.find { it.id == id } ?: return@launch
            repository.deleteConversation(conversation)
            if (_currentConversationId.value == id) {
                val next = repository.getMostRecentConversation().stateIn(viewModelScope).value
                _currentConversationId.value = next?.id
                    ?: repository.createConversation("", SettingsDataStore.DEFAULT_MODEL)
            }
        }
    }

    fun sendMessage(text: String, settings: Settings) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        if (settings.apiKey.isBlank()) {
            _error.value = getApplication<Application>().getString(R.string.error_missing_api_key)
            return
        }

        val conversationId = _currentConversationId.value
        if (conversationId == null) {
            viewModelScope.launch {
                val id = repository.createConversation("", settings.model)
                _currentConversationId.value = id
                postMessageAndFetch(id, trimmed, settings)
            }
            return
        }

        postMessageAndFetch(conversationId, trimmed, settings)
    }

    private fun postMessageAndFetch(conversationId: Long, text: String, settings: Settings) {
        viewModelScope.launch {
            repository.addMessage(conversationId, "user", text)

            val conversation = conversations.value.find { it.id == conversationId }
            if (conversation != null && conversation.title.isBlank()) {
                repository.renameConversation(conversationId, text.take(TITLE_MAX_LENGTH))
            }

            _isLoading.value = true
            _error.value = null

            val history = repository.getMessages(conversationId).stateIn(viewModelScope).value
                .map { ChatMessage(it.role, it.content) }

            try {
                val reply = withContext(Dispatchers.IO) {
                    fetchCompletion(settings, history)
                }
                repository.addMessage(conversationId, "assistant", reply)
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

    companion object {
        private const val TITLE_MAX_LENGTH = 40
    }
}
