package com.midroid.agentone.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.midroid.agentone.R
import com.midroid.agentone.data.ChatApi
import com.midroid.agentone.data.ChatMessage
import com.midroid.agentone.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun ChatScreen(
    settings: Settings,
    modifier: Modifier = Modifier,
    initialMessages: List<ChatMessage> = emptyList()
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current

    val messages = remember { mutableStateListOf<ChatMessage>().apply { addAll(initialMessages) } }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.hashCode() }) { message ->
                MessageBubble(message = message)
            }
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        error?.let {
            Text(
                text = stringResource(R.string.error, it),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.message_hint)) },
                keyboardOptions = KeyboardOptions.Default.copy(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    sendMessage(input, settings, messages, scope, { loading = it }, { error = it }) {
                        input = ""
                        keyboardController?.hide()
                    }
                }),
                singleLine = false,
                maxLines = 4
            )
            IconButton(
                onClick = {
                    sendMessage(input, settings, messages, scope, { loading = it }, { error = it }) {
                        input = ""
                        keyboardController?.hide()
                    }
                },
                enabled = input.isNotBlank() && !loading
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.send))
            }
        }
    }
}

@Composable
fun MessageBubble(message: ChatMessage) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) {
                    com.midroid.agentone.ui.theme.UserBubble
                } else {
                    com.midroid.agentone.ui.theme.AssistantBubble
                }
            ),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = message.content,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

private fun sendMessage(
    text: String,
    settings: Settings,
    messages: MutableList<ChatMessage>,
    scope: kotlinx.coroutines.CoroutineScope,
    setLoading: (Boolean) -> Unit,
    setError: (String?) -> Unit,
    onSent: () -> Unit
) {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return

    messages.add(ChatMessage("user", trimmed))
    onSent()
    setLoading(true)
    setError(null)

    val history = messages.toList()
    scope.launch {
        try {
            val reply = withContext(Dispatchers.IO) {
                fetchCompletion(settings, history)
            }
            messages.add(ChatMessage("assistant", reply))
        } catch (e: Exception) {
            setError(e.message ?: "Unknown error")
        } finally {
            setLoading(false)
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
