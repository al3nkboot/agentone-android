package com.midroid.agentone

import com.midroid.agentone.data.ChatApi
import com.midroid.agentone.data.ChatMessage
import com.midroid.agentone.data.StreamParseResult
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatApiTest {

    @Test
    fun `buildRequestBody includes model, messages and stream flag`() {
        val api = ChatApi()
        val messages = listOf(
            ChatMessage("system", "You are helpful."),
            ChatMessage("user", "Hello"),
            ChatMessage("assistant", "Hi there!")
        )

        val body = api.buildRequestBody("openrouter/auto", messages)
        val json = JSONObject(body)

        assertEquals("openrouter/auto", json.getString("model"))
        assertTrue(json.getBoolean("stream"))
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

    @Test
    fun `parseStreamLine extracts content delta`() {
        val api = ChatApi()
        val line = "data: {\"choices\":[{\"delta\":{\"content\":\"Hello\"}}]}"
        val result = api.parseStreamLine(line)
        assertTrue(result is StreamParseResult.Content)
        assertEquals("Hello", (result as StreamParseResult.Content).text)
    }

    @Test
    fun `parseStreamLine returns Done for DONE marker`() {
        val api = ChatApi()
        val result = api.parseStreamLine("data: [DONE]")
        assertTrue(result is StreamParseResult.Done)
    }

    @Test
    fun `parseStreamLine ignores keep-alive and comment lines`() {
        val api = ChatApi()
        assertTrue(api.parseStreamLine("") is StreamParseResult.Ignore)
        assertTrue(api.parseStreamLine(": keep-alive") is StreamParseResult.Ignore)
        assertTrue(api.parseStreamLine("event: message") is StreamParseResult.Ignore)
    }

    @Test
    fun `parseStreamLine ignores malformed line`() {
        val api = ChatApi()
        assertTrue(api.parseStreamLine("data: not json") is StreamParseResult.Ignore)
        assertTrue(api.parseStreamLine("data: {}") is StreamParseResult.Ignore)
    }
}
