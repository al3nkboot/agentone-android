package com.midroid.agentone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.midroid.agentone.ui.AboutScreen
import com.midroid.agentone.ui.ChatScreen
import com.midroid.agentone.ui.SettingsScreen
import com.midroid.agentone.data.Settings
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

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentScreen == Screen.Chat,
                    onClick = { viewModel.selectScreen(Screen.Chat) },
                    icon = { Icon(Icons.Filled.MailOutline, contentDescription = stringResource(R.string.chat)) },
                    label = { Text(stringResource(R.string.chat)) }
                )
                NavigationBarItem(
                    selected = currentScreen == Screen.Settings,
                    onClick = { viewModel.selectScreen(Screen.Settings) },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings)) },
                    label = { Text(stringResource(R.string.settings)) }
                )
                NavigationBarItem(
                    selected = currentScreen == Screen.About,
                    onClick = { viewModel.selectScreen(Screen.About) },
                    icon = { Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.about)) },
                    label = { Text(stringResource(R.string.about)) }
                )
            }
        }
    ) { innerPadding ->
        when (currentScreen) {
            Screen.Chat -> ChatScreen(
                settings = settings,
                modifier = Modifier.padding(innerPadding)
            )
            Screen.Settings -> SettingsScreen(
                settings = settings,
                onSave = { viewModel.saveSettings(it) },
                modifier = Modifier.padding(innerPadding)
            )
            Screen.About -> AboutScreen(
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
