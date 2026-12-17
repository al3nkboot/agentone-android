package com.midroid.agentone.ui

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.midroid.agentone.R
import com.midroid.agentone.data.ChatMessage
import com.midroid.agentone.data.db.Conversation
import com.midroid.agentone.ui.theme.AgentOneTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    conversations: List<Conversation>,
    currentConversationId: Long?,
    messages: List<ChatMessage>,
    isGenerating: Boolean,
    streamingContent: String,
    error: String?,
    model: String,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onNewChat: () -> Unit,
    onSelectConversation: (Long) -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
    onRegenerate: () -> Unit,
    onOpenModelPicker: () -> Unit,
    encryptionError: String? = null,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var renameConversation by remember { mutableStateOf<Conversation?>(null) }
    var deleteConversation by remember { mutableStateOf<Conversation?>(null) }

    LaunchedEffect(messages.size, streamingContent) {
        val lastIndex = messages.lastIndex
        val targetIndex = if (isGenerating) lastIndex + 1 else lastIndex
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DrawerContent(
                conversations = conversations,
                currentConversationId = currentConversationId,
                onNewChat = {
                    onNewChat()
                    scope.launch { drawerState.close() }
                },
                onSelectConversation = { id ->
                    onSelectConversation(id)
                    scope.launch { drawerState.close() }
                },
                onRename = { renameConversation = it },
                onDelete = { deleteConversation = it }
            )
        }
    ) {
        Scaffold(
            modifier = modifier,
            topBar = {
                TopAppBar(
                    title = {
                        Column(
                            modifier = Modifier.clickable(
                                onClick = onOpenModelPicker,
                                onClickLabel = stringResource(R.string.choose_model)
                            )
                        ) {
                            Text(stringResource(R.string.app_name))
                            Text(
                                text = model,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } }
                        ) {
                            Icon(
                                Icons.Default.Menu,
                                contentDescription = stringResource(R.string.open_history)
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(messages) { message ->
                        MessageBubble(message = message)
                    }

                    if (isGenerating) {
                        item {
                            MessageBubble(
                                message = ChatMessage(
                                    "assistant",
                                    streamingContent.ifBlank { stringResource(R.string.loading) }
                                )
                            )
                        }
                    }

                    if (!isGenerating && messages.isNotEmpty() && messages.last().role == "assistant") {
                        item {
                            RegenerateButton(onRegenerate = onRegenerate)
                        }
                    }
                }

                encryptionError?.let {
                    Text(
                        text = it,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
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
                            if (!isGenerating) {
                                onSend(input)
                                input = ""
                                keyboardController?.hide()
                            }
                        }),
                        singleLine = false,
                        maxLines = 4,
                        enabled = !isGenerating
                    )
                    IconButton(
                        onClick = {
                            if (isGenerating) {
                                onStop()
                            } else {
                                onSend(input)
                                input = ""
                                keyboardController?.hide()
                            }
                        },
                        enabled = if (isGenerating) true else input.isNotBlank()
                    ) {
                        if (isGenerating) {
                            Icon(painterResource(R.drawable.ic_stop), contentDescription = stringResource(R.string.stop))
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.send))
                        }
                    }
                }
            }
        }
    }

    renameConversation?.let { conversation ->
        RenameDialog(
            initialTitle = conversation.title,
            onDismiss = { renameConversation = null },
            onConfirm = { newTitle ->
                onRename(conversation.id, newTitle)
                renameConversation = null
            }
        )
    }

    deleteConversation?.let { conversation ->
        DeleteDialog(
            title = conversation.title,
            onDismiss = { deleteConversation = null },
            onConfirm = {
                onDelete(conversation.id)
                deleteConversation = null
            }
        )
    }
}

@Composable
private fun RegenerateButton(onRegenerate: () -> Unit) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        IconButton(
            onClick = onRegenerate,
            modifier = Modifier.padding(start = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = stringResource(R.string.regenerate),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    message: ChatMessage
) {
    val isUser = message.role == "user"
    val containerColor = if (isUser) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (isUser) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = containerColor,
                contentColor = contentColor
            ),
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .then(
                    if (isUser) {
                        Modifier
                    } else {
                        Modifier.fillMaxWidth().widthIn(max = 520.dp)
                    }
                )
                .combinedClickable(
                    onClick = {},
                    onLongClick = {
                        copyToClipboard(clipboardManager, message.content)
                        Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
                    }
                )
        ) {
            if (isUser) {
                Text(
                    text = message.content,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        textDirection = TextDirection.Content
                    )
                )
            } else {
                MarkdownText(
                    text = message.content,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

private fun copyToClipboard(clipboardManager: ClipboardManager, text: String) {
    clipboardManager.setText(AnnotatedString(text))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DrawerContent(
    conversations: List<Conversation>,
    currentConversationId: Long?,
    onNewChat: () -> Unit,
    onSelectConversation: (Long) -> Unit,
    onRename: (Conversation) -> Unit,
    onDelete: (Conversation) -> Unit
) {
    ModalDrawerSheet {
        Text(
            text = stringResource(R.string.history),
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.titleLarge
        )
        HorizontalDivider()
        Button(
            onClick = onNewChat,
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Text(stringResource(R.string.new_chat))
        }
        LazyColumn {
            items(conversations, key = { it.id }) { conversation ->
                ConversationDrawerItem(
                    conversation = conversation,
                    selected = conversation.id == currentConversationId,
                    onClick = { onSelectConversation(conversation.id) },
                    onRename = { onRename(conversation) },
                    onDelete = { onDelete(conversation) }
                )
            }
        }
    }
}

@Composable
private fun ConversationDrawerItem(
    conversation: Conversation,
    selected: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavigationDrawerItem(
            label = {
                Text(
                    text = conversation.title.ifBlank { stringResource(R.string.unnamed_chat) },
                    maxLines = 1
                )
            },
            selected = selected,
            onClick = onClick,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onRename) {
            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.rename))
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
        }
    }
}

@Composable
private fun RenameDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initialTitle) { mutableStateOf(initialTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_conversation)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun DeleteDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_conversation_title)) },
        text = {
            Column {
                Text(stringResource(R.string.delete_conversation_message))
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
private fun ChatScreenPreview() {
    AgentOneTheme {
        ChatScreen(
            conversations = listOf(
                Conversation(id = 1, title = "First chat", model = "openrouter/auto"),
                Conversation(id = 2, title = "Second chat", model = "openrouter/auto")
            ),
            currentConversationId = 1,
            messages = listOf(
                ChatMessage("user", "What can you do?"),
                ChatMessage("assistant", "I can answer questions, help with writing, and more.")
            ),
            isGenerating = false,
            streamingContent = "",
            error = null,
            model = "openrouter/auto",
            onSend = {},
            onStop = {},
            onNewChat = {},
            onSelectConversation = {},
            onRename = { _, _ -> },
            onDelete = {},
            onRegenerate = {},
            onOpenModelPicker = {}
        )
    }
}
