package com.midroid.agentone

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.midroid.agentone.data.ChatMessage
import com.midroid.agentone.ui.ChatScreen
import com.midroid.agentone.ui.theme.AgentOneTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `retried message and persisted error render without duplicate keys`() {
        val text = "هل ممكن ان تقوم بإنشاء صوره؟"
        composeTestRule.setContent {
            AgentOneTheme {
                ChatScreen(
                    conversations = emptyList(),
                    currentConversationId = 1,
                    messages = listOf(
                        ChatMessage("user", text),
                        ChatMessage("user", text)
                    ),
                    isGenerating = false,
                    streamingContent = "",
                    error = "Provider returned error\nRate limited, wait and retry.",
                    model = "baidu/ernie-5.5-flash-preview:free",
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

        composeTestRule.onAllNodesWithText(text).assertCountEquals(2)
        composeTestRule.onNodeWithText("Provider returned error", substring = true).assertExists()
    }

    @Test
    fun `encryption error is displayed`() {
        val encryptionError = "Encryption failed"
        composeTestRule.setContent {
            AgentOneTheme {
                ChatScreen(
                    conversations = emptyList(),
                    currentConversationId = 1,
                    messages = emptyList(),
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
                    encryptionError = encryptionError
                )
            }
        }

        composeTestRule.onNodeWithText(encryptionError).assertExists()
    }
}
