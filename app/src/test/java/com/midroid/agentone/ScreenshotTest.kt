package com.midroid.agentone

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziRule
import com.midroid.agentone.data.ChatMessage
import com.midroid.agentone.data.Settings
import com.midroid.agentone.data.db.Conversation
import com.midroid.agentone.ui.AboutScreen
import com.midroid.agentone.ui.ChatScreen
import com.midroid.agentone.ui.SettingsScreen
import com.midroid.agentone.ui.theme.AgentOneTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {

    @get:Rule(order = 0)
    val composeTestRule = createComposeRule()

    @get:Rule(order = 1)
    val roborazziRule = RoborazziRule(
        composeTestRule,
        composeTestRule.onRoot(),
        RoborazziRule.Options(
            captureType = RoborazziRule.CaptureType.LastImage()
        )
    )

    private val sampleMessages = listOf(
        ChatMessage("user", "What can you do?"),
        ChatMessage("assistant", "I can answer questions, help with writing, and more.")
    )

    private val sampleConversations = listOf(
        Conversation(id = 1, title = "First chat", model = "openrouter/auto"),
        Conversation(id = 2, title = "Second chat", model = "openrouter/auto")
    )

    private val sampleSettings = Settings(
        baseUrl = "https://openrouter.ai/api/v1",
        apiKey = "sk-test-key",
        model = "openrouter/auto",
        systemPrompt = ""
    )

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun chatScreen_en() {
        composeTestRule.setContent {
            AgentOneTheme {
                MainScaffold(
                    currentScreen = Screen.Chat,
                    onSelectScreen = {}
                ) { innerPadding ->
                    ChatScreen(
                        conversations = sampleConversations,
                        currentConversationId = 1,
                        messages = sampleMessages,
                        isGenerating = false,
                        streamingContent = "",
                        error = null,
                        onSend = {},
                        onStop = {},
                        onNewChat = {},
                        onSelectConversation = {},
                        onRename = { _, _ -> },
                        onDelete = {},
                        onRegenerate = {},
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun chatScreen_ar() {
        composeTestRule.setContent {
            AgentOneTheme {
                MainScaffold(
                    currentScreen = Screen.Chat,
                    onSelectScreen = {}
                ) { innerPadding ->
                    ChatScreen(
                        conversations = sampleConversations,
                        currentConversationId = 1,
                        messages = sampleMessages,
                        isGenerating = false,
                        streamingContent = "",
                        error = null,
                        onSend = {},
                        onStop = {},
                        onNewChat = {},
                        onSelectConversation = {},
                        onRename = { _, _ -> },
                        onDelete = {},
                        onRegenerate = {},
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun settingsScreen_en() {
        composeTestRule.setContent {
            AgentOneTheme {
                MainScaffold(
                    currentScreen = Screen.Settings,
                    onSelectScreen = {}
                ) { innerPadding ->
                    SettingsScreen(
                        settings = sampleSettings,
                        onSave = {},
                        onTestConnection = { "Connection successful" },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun settingsScreen_ar() {
        composeTestRule.setContent {
            AgentOneTheme {
                MainScaffold(
                    currentScreen = Screen.Settings,
                    onSelectScreen = {}
                ) { innerPadding ->
                    SettingsScreen(
                        settings = sampleSettings,
                        onSave = {},
                        onTestConnection = { "Connection successful" },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun aboutScreen_en() {
        composeTestRule.setContent {
            AgentOneTheme {
                MainScaffold(
                    currentScreen = Screen.About,
                    onSelectScreen = {}
                ) { innerPadding ->
                    AboutScreen(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun aboutScreen_ar() {
        composeTestRule.setContent {
            AgentOneTheme {
                MainScaffold(
                    currentScreen = Screen.About,
                    onSelectScreen = {}
                ) { innerPadding ->
                    AboutScreen(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
