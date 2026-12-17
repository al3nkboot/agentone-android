package com.midroid.agentone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.midroid.agentone.data.Settings
import com.midroid.agentone.ui.AboutScreen
import com.midroid.agentone.ui.ChatScreen
import com.midroid.agentone.ui.ModelPickerBottomSheet
import com.midroid.agentone.ui.SettingsScreen
import com.midroid.agentone.ui.theme.AgentOneTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AgentOneTheme {
                MainScreen()
            }
        }
    }
}

enum class Screen { Chat, Settings, About }

@Composable
fun MainScreen() {
    val viewModel: MainViewModel = viewModel()
    val currentScreen by viewModel.currentScreen.collectAsState()
    val settings by viewModel.settings.collectAsState(initial = Settings())
    val messages by viewModel.messages.collectAsState()
    val conversations by viewModel.conversations.collectAsState()
    val currentConversationId by viewModel.currentConversationId.collectAsState()
    val isGenerating by viewModel.isGenerating.collectAsState()
    val streamingContent by viewModel.streamingContent.collectAsState()
    val error by viewModel.error.collectAsState()
    val encryptionError by viewModel.encryptionError.collectAsState()
    var showModelPicker by remember { mutableStateOf(false) }

    MainScaffold(
        currentScreen = currentScreen,
        onSelectScreen = { viewModel.selectScreen(it) }
    ) { innerPadding ->
        when (currentScreen) {
            Screen.Chat -> ChatScreen(
                conversations = conversations,
                currentConversationId = currentConversationId,
                messages = messages,
                isGenerating = isGenerating,
                streamingContent = streamingContent,
                error = error,
                model = settings.model,
                onSend = { viewModel.sendMessage(it, settings) },
                onStop = { viewModel.stopGeneration() },
                onNewChat = { viewModel.newChat(settings) },
                onSelectConversation = { viewModel.selectConversation(it) },
                onRename = { id, title -> viewModel.renameConversation(id, title) },
                onDelete = { viewModel.deleteConversation(it) },
                onRegenerate = { viewModel.regenerateLastAssistantMessage(settings) },
                onOpenModelPicker = { showModelPicker = true },
                encryptionError = encryptionError,
                modifier = Modifier.padding(innerPadding)
            )
            Screen.Settings -> SettingsScreen(
                settings = settings,
                onSave = { viewModel.saveSettings(it) },
                onTestConnection = { viewModel.testConnection(it) },
                onOpenModelPicker = { showModelPicker = true },
                encryptionError = encryptionError,
                modifier = Modifier.padding(innerPadding)
            )
            Screen.About -> AboutScreen(
                modifier = Modifier.padding(innerPadding)
            )
        }
    }

    if (showModelPicker) {
        ModelPickerBottomSheet(
            settings = settings,
            selectedModelId = settings.model,
            onFetchModels = { viewModel.fetchModels(it) },
            onModelSelected = { viewModel.saveSettings(settings.copy(model = it)) },
            onDismiss = { showModelPicker = false }
        )
    }
}

@Composable
fun MainScaffold(
    currentScreen: Screen,
    onSelectScreen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        modifier = modifier,
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentScreen == Screen.Chat,
                    onClick = { onSelectScreen(Screen.Chat) },
                    icon = { Icon(Icons.Filled.MailOutline, contentDescription = stringResource(R.string.chat)) },
                    label = { Text(stringResource(R.string.chat)) }
                )
                NavigationBarItem(
                    selected = currentScreen == Screen.Settings,
                    onClick = { onSelectScreen(Screen.Settings) },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings)) },
                    label = { Text(stringResource(R.string.settings)) }
                )
                NavigationBarItem(
                    selected = currentScreen == Screen.About,
                    onClick = { onSelectScreen(Screen.About) },
                    icon = { Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.about)) },
                    label = { Text(stringResource(R.string.about)) }
                )
            }
        },
        content = content
    )
}
