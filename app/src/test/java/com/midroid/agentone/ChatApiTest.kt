package com.midroid.agentone

import com.midroid.agentone.data.ChatApi
import com.midroid.agentone.data.ChatMessage
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatApiTest {

    @Test
    fun `buildRequestBody includes model and full message history`() {
        val api = ChatApi()
        val messages = listOf(
            ChatMessage("system", "You are helpful."),
            ChatMessage("user", "Hello"),
            ChatMessage("assistant", "Hi there!")
        )

        val body = api.buildRequestBody("openrouter/auto", messages)
        val json = JSONObject(body)

        assertEquals("openrouter/auto", json.getString("model"))
        val array = json.getJSONArray("messages")
        assertEquals(3, array.length())

        val first = array.getJSONObject(0)
        assertEquals("system", first.getString("role"))
        assertEquals("You are helpful.", first.getString("content"))

        val last = array.getJSONObject(2)
        assertEquals("assistant", last.getString("role"))
        assertEquals("Hi there!", last.getString("content"))
    }

    @Test
    fun `parseResponse extracts assistant content`() {
        val api = ChatApi()
        val json = """
            {
              "choices": [
                {
                  "message": {
                    "role": "assistant",
                    "content": "The answer is 42."
                  }
                }
              ]
            }
        """.trimIndent()

        assertEquals("The answer is 42.", api.parseResponse(json))
    }
}
