package com.midroid.agentone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RoborazziRule
import com.midroid.agentone.data.ChatApi
import com.midroid.agentone.data.ChatMessage
import com.midroid.agentone.data.ModelInfo
import com.midroid.agentone.data.Settings
import com.midroid.agentone.data.db.Conversation
import com.midroid.agentone.data.formatApiError
import com.midroid.agentone.ui.AboutScreen
import com.midroid.agentone.ui.ChatScreen
import com.midroid.agentone.ui.DrawerContent
import com.midroid.agentone.ui.ModelPickerContent
import com.midroid.agentone.ui.SettingsScreen
import com.midroid.agentone.ui.theme.AgentOneTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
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

    private val sampleConversations = listOf(
        Conversation(id = 1, title = "First chat", model = "openrouter/auto"),
        Conversation(id = 2, title = "Second chat", model = "openrouter/auto")
    )

    private val sampleMessages = listOf(
        ChatMessage("user", "What can you do?"),
        ChatMessage("assistant", "I can answer questions, help with writing, and more.")
    )

    private val sampleSettings = Settings(
        baseUrl = "https://openrouter.ai/api/v1",
        apiKey = "sk-test-key",
        model = "openrouter/auto",
        systemPrompt = "",
        maxTokens = 4096
    )

    private val markdownSampleMessages = listOf(
        ChatMessage("user", "Show me what you can format."),
        ChatMessage(
            "assistant",
            """
                ## Kotlin example

                I can render:

                - Headings
                - **Bold text**
                - `inline code`

                ```kotlin
                fun greet(name: String): String {
                    return "Hello, ${'$'}name!"
                }
                ```
            """.trimIndent()
        )
    )

    private val drawerConversations = listOf(
        Conversation(id = 1, title = "Work notes", model = "openrouter/auto"),
        Conversation(id = 2, title = "Trip planning", model = "openrouter/auto"),
        Conversation(id = 3, title = "Recipe ideas", model = "openrouter/auto")
    )

    private val sampleModels = listOf(
        ModelInfo(id = "gpt-4o", name = "GPT-4o", isFree = false),
        ModelInfo(id = "claude-3.5-sonnet", name = "Claude 3.5 Sonnet", isFree = false),
        ModelInfo(id = "qwen2.5:free", name = "Qwen 2.5", isFree = true),
        ModelInfo(id = "llama-3.1-8b:free", name = "Llama 3.1 8B", isFree = true),
        ModelInfo(id = "gemini-flash-1.5", name = "Gemini Flash 1.5", isFree = false)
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
                        model = "openrouter/auto",
                        onSend = {},
                        onStop = {},
                        onNewChat = {},
                        onSelectConversation = {},
                        onRename = { _, _ -> },
                        onDelete = {},
                        onRegenerate = {},
                        onOpenModelPicker = {},
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun chatScreen_ar_light() {
        composeTestRule.setContent {
            AgentOneTheme(darkTheme = false, dynamicColor = false) {
                MainScaffold(
                    currentScreen = Screen.Chat,
                    onSelectScreen = {}
                ) { innerPadding ->
                    ChatScreen(
                        conversations = sampleConversations,
                        currentConversationId = 1,
                        messages = markdownSampleMessages,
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
                        onOpenModelPicker = {},
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun chatScreen_ar_dark() {
        composeTestRule.setContent {
            AgentOneTheme(darkTheme = true, dynamicColor = false) {
                MainScaffold(
                    currentScreen = Screen.Chat,
                    onSelectScreen = {}
                ) { innerPadding ->
                    ChatScreen(
                        conversations = sampleConversations,
                        currentConversationId = 1,
                        messages = markdownSampleMessages,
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
                        onOpenModelPicker = {},
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun chatError_ar_dark() {
        val context = RuntimeEnvironment.getApplication()
        val errorBody = """
            {"error":{"message":"This request requires more credits, or fewer max_tokens. You requested up to 65536 tokens, but can only afford 3999. To increase, visit https://openrouter.ai/settings/credits and upgrade to a paid account","code":402}}
        """.trimIndent()
        val errorText = formatApiError(context, ChatApi().friendlyError(402, errorBody))

        composeTestRule.setContent {
            AgentOneTheme(darkTheme = true, dynamicColor = false) {
                MainScaffold(
                    currentScreen = Screen.Chat,
                    onSelectScreen = {}
                ) { innerPadding ->
                    ChatScreen(
                        conversations = sampleConversations,
                        currentConversationId = 1,
                        messages = listOf(ChatMessage("user", "مرحبًا")),
                        isGenerating = false,
                        streamingContent = "",
                        error = errorText,
                        model = "openrouter/auto",
                        onSend = {},
                        onStop = {},
                        onNewChat = {},
                        onSelectConversation = {},
                        onRename = { _, _ -> },
                        onDelete = {},
                        onRegenerate = {},
                        onOpenModelPicker = {},
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun drawer_ar_light() {
        composeTestRule.setContent {
            AgentOneTheme(darkTheme = false, dynamicColor = false) {
                DrawerContent(
                    conversations = drawerConversations,
                    currentConversationId = 1,
                    onNewChat = {},
                    onSelectConversation = {},
                    onRename = {},
                    onDelete = {}
                )
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun drawer_ar_dark() {
        composeTestRule.setContent {
            AgentOneTheme(darkTheme = true, dynamicColor = false) {
                DrawerContent(
                    conversations = drawerConversations,
                    currentConversationId = 1,
                    onNewChat = {},
                    onSelectConversation = {},
                    onRename = {},
                    onDelete = {}
                )
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun modelPicker_ar_light() {
        composeTestRule.setContent {
            AgentOneTheme(darkTheme = false, dynamicColor = false) {
                Box(modifier = Modifier.fillMaxSize()) {
                    ModelPickerContent(
                        models = sampleModels,
                        query = "",
                        freeOnly = false,
                        loading = false,
                        error = null,
                        selectedId = "openrouter/auto",
                        onQueryChange = {},
                        onFreeOnlyChange = {},
                        onRetry = {},
                        onSelect = {}
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun modelPicker_ar_dark() {
        composeTestRule.setContent {
            AgentOneTheme(darkTheme = true, dynamicColor = false) {
                Box(modifier = Modifier.fillMaxSize()) {
                    ModelPickerContent(
                        models = sampleModels,
                        query = "",
                        freeOnly = false,
                        loading = false,
                        error = null,
                        selectedId = "openrouter/auto",
                        onQueryChange = {},
                        onFreeOnlyChange = {},
                        onRetry = {},
                        onSelect = {}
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
                        onOpenModelPicker = {},
                        encryptionError = null,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun settingsScreen_ar_light() {
        composeTestRule.setContent {
            AgentOneTheme(darkTheme = false, dynamicColor = false) {
                MainScaffold(
                    currentScreen = Screen.Settings,
                    onSelectScreen = {}
                ) { innerPadding ->
                    SettingsScreen(
                        settings = sampleSettings.copy(systemPrompt = "أنت مساعد مفيد."),
                        onSave = {},
                        onTestConnection = { "تم الاتصال بنجاح" },
                        onOpenModelPicker = {},
                        encryptionError = null,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun settingsScreen_ar_dark() {
        composeTestRule.setContent {
            AgentOneTheme(darkTheme = true, dynamicColor = false) {
                MainScaffold(
                    currentScreen = Screen.Settings,
                    onSelectScreen = {}
                ) { innerPadding ->
                    SettingsScreen(
                        settings = sampleSettings.copy(systemPrompt = "أنت مساعد مفيد."),
                        onSave = {},
                        onTestConnection = { "تم الاتصال بنجاح" },
                        onOpenModelPicker = {},
                        encryptionError = null,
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
    fun aboutScreen_ar_light() {
        composeTestRule.setContent {
            AgentOneTheme(darkTheme = false, dynamicColor = false) {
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
    fun aboutScreen_ar_dark() {
        composeTestRule.setContent {
            AgentOneTheme(darkTheme = true, dynamicColor = false) {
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
