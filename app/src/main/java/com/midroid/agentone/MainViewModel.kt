package com.midroid.agentone

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.midroid.agentone.data.ChatApi
import com.midroid.agentone.data.ChatApiException
import com.midroid.agentone.data.ChatMessage
import com.midroid.agentone.data.EncryptionException
import com.midroid.agentone.data.ModelInfo
import com.midroid.agentone.data.Settings
import com.midroid.agentone.data.SettingsDataStore
import com.midroid.agentone.data.formatApiError
import com.midroid.agentone.data.db.ConversationRepository
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AgentOneApplication
    private val _encryptionError = MutableStateFlow<String?>(null)
    val encryptionError: StateFlow<String?> = _encryptionError.asStateFlow()

    private val dataStore = SettingsDataStore(app.settingsDataStore, app.secretBox) {
        _encryptionError.value =
            getApplication<Application>().getString(R.string.error_settings_unreadable)
    }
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

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _streamingContent = MutableStateFlow("")
    val streamingContent: StateFlow<String> = _streamingContent.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var generationJob: Job? = null

    init {
        if (!app.secretBoxAvailable) {
            _encryptionError.value =
                getApplication<Application>().getString(R.string.error_keystore_unavailable)
        }
        runMigration()
        ensureConversation()
    }

    private fun runMigration() {
        viewModelScope.launch {
            try {
                dataStore.migrateIfNeeded()
            } catch (e: EncryptionException) {
                _encryptionError.value = getApplication<Application>().getString(
                    if (app.secretBoxAvailable) R.string.error_encryption_failed
                    else R.string.error_keystore_unavailable
                )
            } catch (e: IOException) {
                _encryptionError.value = getApplication<Application>().getString(R.string.error_settings_unreadable)
            }
        }
    }

    private fun ensureConversation() {
        viewModelScope.launch {
            if (_currentConversationId.value != null) return@launch
            val latest = repository.getMostRecentConversation().first()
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
            try {
                dataStore.save(settings)
                _encryptionError.value = null
            } catch (e: EncryptionException) {
                _encryptionError.value = getApplication<Application>().getString(R.string.error_encryption_failed)
            } catch (e: IOException) {
                // Corrupted settings file: report instead of crashing on save.
                _encryptionError.value = getApplication<Application>().getString(R.string.error_settings_unreadable)
            }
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
                val next = repository.getMostRecentConversation().first()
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

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
    }

    fun regenerateLastAssistantMessage(settings: Settings) {
        val conversationId = _currentConversationId.value ?: return
        viewModelScope.launch {
            val dbMessages = repository.getMessagesOnce(conversationId)
            val lastAssistantIndex = dbMessages.indexOfLast { it.role == "assistant" }
            if (lastAssistantIndex <= 0) return@launch

            val lastAssistant = dbMessages[lastAssistantIndex]
            repository.deleteMessage(lastAssistant)

            val history = dbMessages
                .take(lastAssistantIndex)
                .map { ChatMessage(it.role, it.content) }

            streamAssistantReply(conversationId, history, settings)
        }
    }

    suspend fun testConnection(settings: Settings): String {
        return try {
            ChatApi().testConnection(settings)
            getApplication<Application>().getString(R.string.connection_success)
        } catch (e: ChatApiException) {
            formatApiError(getApplication(), e.apiError)
        } catch (e: Exception) {
            e.message ?: getApplication<Application>().getString(R.string.connection_failed)
        }
    }

    suspend fun fetchModels(settings: Settings): List<ModelInfo> {
        return ChatApi().fetchModels(settings)
    }

    private fun postMessageAndFetch(conversationId: Long, text: String, settings: Settings) {
        viewModelScope.launch {
            try {
                val previousMessages = repository.getMessagesOnce(conversationId)
                val isRetry = previousMessages.lastOrNull()?.let {
                    it.role == "user" && it.content == text
                } == true
                if (!isRetry) {
                    repository.addMessage(conversationId, "user", text)
                }

                val conversation = conversations.value.find { it.id == conversationId }
                if (conversation != null && conversation.title.isBlank()) {
                    repository.renameConversation(conversationId, text.take(TITLE_MAX_LENGTH))
                }

                val history = previousMessages.map { ChatMessage(it.role, it.content) }
                val requestHistory = if (isRetry) history else history + ChatMessage("user", text)
                streamAssistantReply(conversationId, requestHistory, settings)
            } catch (e: Exception) {
                if (isCancelledException(e)) throw e
                _isGenerating.value = false
                _streamingContent.value = ""
                _error.value = displayError(e)
            }
        }
    }

    private fun displayError(e: Exception): String {
        return if (e is ChatApiException) {
            formatApiError(getApplication(), e.apiError)
        } else {
            e.message ?: "Unknown error"
        }
    }

    private fun buildRequestMessages(
        history: List<ChatMessage>,
        settings: Settings
    ): List<ChatMessage> {
        val systemPrompt = settings.systemPrompt.trim()
        return if (systemPrompt.isNotEmpty()) {
            listOf(ChatMessage("system", systemPrompt)) + history
        } else {
            history
        }
    }

    private suspend fun streamAssistantReply(
        conversationId: Long,
        history: List<ChatMessage>,
        settings: Settings
    ) {
        generationJob?.cancel()
        generationJob = null

        _isGenerating.value = true
        _error.value = null
        _streamingContent.value = ""

        val requestMessages = buildRequestMessages(history, settings)

        generationJob = viewModelScope.launch {
            try {
                ChatApi().streamCompletion(settings, requestMessages) { delta ->
                    _streamingContent.value += delta
                }
                val final = _streamingContent.value.trim()
                if (final.isNotBlank()) {
                    repository.addMessage(conversationId, "assistant", final)
                }
            } catch (e: Exception) {
                val partial = _streamingContent.value.trim()
                val isCancel = !currentCoroutineContext().isActive || isCancelledException(e)
                if (isCancel && partial.isNotBlank()) {
                    withContext(kotlinx.coroutines.NonCancellable) {
                        repository.addMessage(conversationId, "assistant", partial)
                    }
                } else if (!isCancel) {
                    _error.value = displayError(e)
                }
            } finally {
                _isGenerating.value = false
                _streamingContent.value = ""
            }
        }
    }

    private fun isCancelledException(e: Throwable): Boolean {
        return e is kotlinx.coroutines.CancellationException ||
            e.cause?.let { isCancelledException(it) } == true
    }

    override fun onCleared() {
        super.onCleared()
        generationJob?.cancel()
    }

    companion object {
        private const val TITLE_MAX_LENGTH = 40
    }
}
