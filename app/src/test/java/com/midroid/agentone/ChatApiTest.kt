package com.midroid.agentone

import com.midroid.agentone.data.ChatApi
import com.midroid.agentone.data.ChatApiException
import com.midroid.agentone.data.ChatMessage
import com.midroid.agentone.data.Settings
import com.midroid.agentone.data.StreamParseResult
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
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

        assertEquals(4096, json.getInt("max_tokens"))
    }

    @Test
    fun `buildRequestBody includes custom max_tokens`() {
        val api = ChatApi()
        val messages = listOf(ChatMessage("user", "Hello"))

        val body = api.buildRequestBody("openrouter/auto", messages, stream = false, maxTokens = 2048)
        val json = JSONObject(body)

        assertEquals(2048, json.getInt("max_tokens"))
        assertFalse(json.getBoolean("stream"))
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

    @Test
    fun `parseModels extracts id name and free flag`() {
        val api = ChatApi()
        val json = """
            {
              "data": [
                { "id": "gpt-4o", "name": "GPT-4o" },
                { "id": "qwen2.5:free", "name": "Qwen 2.5" },
                { "id": "paid-model", "name": "Paid", "pricing": { "prompt": "0.000001", "completion": "0.000002" } }
              ]
            }
        """.trimIndent()

        val models = api.parseModels(json)
        assertEquals(3, models.size)

        val gpt = models[0]
        assertEquals("gpt-4o", gpt.id)
        assertEquals("GPT-4o", gpt.name)
        assertFalse(gpt.isFree)

        val qwen = models[1]
        assertEquals("qwen2.5:free", qwen.id)
        assertEquals("Qwen 2.5", qwen.name)
        assertTrue(qwen.isFree)

        val paid = models[2]
        assertEquals("paid-model", paid.id)
        assertEquals("Paid", paid.name)
        assertFalse(paid.isFree)
    }

    @Test
    fun `parseModels marks zero priced models as free`() {
        val api = ChatApi()
        val json = """
            {
              "data": [
                { "id": "zero", "name": "Zero", "pricing": { "prompt": "0", "completion": "0" } },
                { "id": "zero-dot-zero", "name": "Zero", "pricing": { "prompt": "0.0", "completion": "0.0000" } }
              ]
            }
        """.trimIndent()

        val models = api.parseModels(json)
        assertEquals(2, models.size)
        assertTrue(models.all { it.isFree })
    }

    @Test
    fun `parseModels returns empty list for invalid json`() {
        val api = ChatApi()
        assertTrue(api.parseModels("{}").isEmpty())
        assertTrue(api.parseModels("not json").isEmpty())
    }

    @Test
    fun `parseModels skips entries without id`() {
        val api = ChatApi()
        val json = """
            {
              "data": [
                { "name": "No id" },
                { "id": "valid", "name": "Valid" }
              ]
            }
        """.trimIndent()

        val models = api.parseModels(json)
        assertEquals(1, models.size)
        assertEquals("valid", models[0].id)
    }

    @Test
    fun `friendlyError parses OpenRouter 402 JSON and masks URL`() {
        val api = ChatApi()
        val body = """
            {"error":{"message":"This request requires more credits, or fewer max_tokens. You requested up to 65536 tokens, but can only afford 3999. To increase, visit https://openrouter.ai/settings/credits and upgrade to a paid account","code":402}}
        """.trimIndent()

        val error = api.friendlyError(402, body)

        assertEquals(402, error.code)
        assertEquals(
            "This request requires more credits, or fewer max_tokens. You requested up to 65536 tokens, but can only afford 3999. To increase, visit https://openrouter.ai/... and upgrade to a paid account",
            error.message
        )
        assertFalse(error.message.contains("settings/credits"))
        assertEquals(com.midroid.agentone.R.string.error_hint_402, error.hintRes)
    }

    @Test
    fun `friendlyError parses 401 JSON`() {
        val api = ChatApi()
        val body = """{"error":{"message":"Incorrect API key provided: sk-****","type":"invalid_request_error"}}"""

        val error = api.friendlyError(401, body)

        assertEquals(401, error.code)
        assertEquals("Incorrect API key provided: sk-****", error.message)
        assertEquals(com.midroid.agentone.R.string.error_hint_401, error.hintRes)
    }

    @Test
    fun `streamCompletion parses an OpenRouter 429 error body`() {
        val body = """{"error":{"message":"Provider returned error","code":429}}"""
        val server = ServerSocket(0)
        val serverThread = thread(isDaemon = true) {
            server.accept().use { client ->
                val reader = client.getInputStream().bufferedReader(Charsets.UTF_8)
                while (true) {
                    val line = reader.readLine()
                    if (line.isNullOrEmpty()) break
                }

                val response = body.toByteArray(Charsets.UTF_8)
                val output = client.getOutputStream()
                output.write(
                    (
                        "HTTP/1.1 429 Too Many Requests\r\n" +
                            "Content-Type: application/json\r\n" +
                            "Content-Length: ${response.size}\r\n" +
                            "Connection: close\r\n\r\n"
                        ).toByteArray(Charsets.UTF_8)
                )
                output.write(response)
                output.flush()
            }
        }
        try {
            val settings = Settings(
                baseUrl = "http://127.0.0.1:${server.localPort}",
                apiKey = "test-key",
                model = "baidu/ernie-5.5-flash-preview:free"
            )
            val deltas = mutableListOf<String>()
            val exception = assertThrows(ChatApiException::class.java) {
                runBlocking {
                    ChatApi().streamCompletion(
                        settings,
                        listOf(ChatMessage("user", "هل ممكن ان تقوم بإنشاء صوره؟"))
                    ) { deltas += it }
                }
            }

            assertEquals(429, exception.apiError.code)
            assertEquals("Provider returned error", exception.apiError.message)
            assertEquals(R.string.error_hint_429, exception.apiError.hintRes)
            assertTrue(deltas.isEmpty())
        } finally {
            server.close()
            serverThread.join(5_000)
        }
    }

    @Test
    fun `friendlyError handles 429`() {
        val api = ChatApi()
        val body = """{"error":{"message":"Rate limit exceeded"}}"""

        val error = api.friendlyError(429, body)

        assertEquals(429, error.code)
        assertEquals("Rate limit exceeded", error.message)
        assertEquals(com.midroid.agentone.R.string.error_hint_429, error.hintRes)
    }

    @Test
    fun `friendlyError tolerates non-JSON body`() {
        val api = ChatApi()
        val error = api.friendlyError(500, "<html>Server Error</html>")

        assertEquals(500, error.code)
        assertEquals("HTTP 500", error.message)
        assertNull(error.hintRes)
    }

    @Test
    fun `friendlyError truncates very long message`() {
        val api = ChatApi()
        val longMessage = "a".repeat(300)
        val body = """{"error":{"message":"$longMessage"}}"""

        val error = api.friendlyError(400, body)

        assertEquals(400, error.code)
        assertEquals(201, error.message.length)
        assertTrue(error.message.startsWith("a".repeat(200)))
        assertTrue(error.message.endsWith("…"))
        assertNull(error.hintRes)
    }

    @Test
    fun `parseStreamLine ignores chunks whose content is JSON null`() {
        val api = ChatApi()
        val line = "data: {\"choices\":[{\"delta\":{\"content\":null,\"reasoning_content\":\"thinking\"}}]}"
        val result = api.parseStreamLine(line)
        assertTrue(result is StreamParseResult.Ignore)
    }

    @Test
    fun `parseResponse never returns the literal null string`() {
        val api = ChatApi()
        val json = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":null}}]}"
        assertNotEquals("null", api.parseResponse(json))
    }
}
