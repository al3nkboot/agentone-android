package com.midroid.agentone

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziRule
import com.midroid.agentone.data.ChatMessage
import com.midroid.agentone.data.Settings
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

    private val sampleSettings = Settings(
        baseUrl = "https://openrouter.ai/api/v1",
        apiKey = "sk-test-key",
        model = "openrouter/auto"
    )

    @Test
    fun chatScreen_en() {
        composeTestRule.setContent {
            AgentOneTheme {
                ChatScreen(settings = sampleSettings, initialMessages = sampleMessages)
            }
        }
    }

    @Test
    @Config(qualifiers = "ar")
    fun chatScreen_ar() {
        composeTestRule.setContent {
            AgentOneTheme {
                ChatScreen(settings = sampleSettings, initialMessages = sampleMessages)
            }
        }
    }

    @Test
    fun settingsScreen_en() {
        composeTestRule.setContent {
            AgentOneTheme {
                SettingsScreen(settings = sampleSettings, onSave = {})
            }
        }
    }

    @Test
    @Config(qualifiers = "ar")
    fun settingsScreen_ar() {
        composeTestRule.setContent {
            AgentOneTheme {
                SettingsScreen(settings = sampleSettings, onSave = {})
            }
        }
    }

    @Test
    fun aboutScreen_en() {
        composeTestRule.setContent {
            AgentOneTheme {
                AboutScreen()
            }
        }
    }

    @Test
    @Config(qualifiers = "ar")
    fun aboutScreen_ar() {
        composeTestRule.setContent {
            AgentOneTheme {
                AboutScreen()
            }
        }
    }
}
