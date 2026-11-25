package com.midroid.agentone.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pure helper that builds the JSON request body for a chat-completions endpoint,
 * parses JSON responses, and parses OpenAI-compatible SSE stream lines.
 * This class has no Android dependencies and is unit-testable.
 */
class ChatApi {

    fun buildRequestBody(model: String, messages: List<ChatMessage>, stream: Boolean = true): String {
        val messagesArray = JSONArray()
        messages.forEach { message ->
            messagesArray.put(
                JSONObject().apply {
                    put("role", message.role)
                    put("content", message.content)
                }
            )
        }
        return JSONObject().apply {
            put("model", model)
            put("messages", messagesArray)
            put("stream", stream)
        }.toString()
    }

    fun parseResponse(json: String): String {
        val root = JSONObject(json)
        val choices = root.getJSONArray("choices")
        val first = choices.getJSONObject(0)
        return first.getJSONObject("message").getString("content")
    }

    /**
     * Parses one SSE line. Returns a [StreamParseResult] indicating a content delta,
     * the end-of-stream marker, or that the line should be ignored.
     */
    fun parseStreamLine(line: String): StreamParseResult {
        val trimmed = line.trim()
        if (!trimmed.startsWith(DATA_PREFIX)) return StreamParseResult.Ignore

        val payload = trimmed.substring(DATA_PREFIX.length)
        if (payload == DONE_MARKER) return StreamParseResult.Done
        if (payload.isBlank()) return StreamParseResult.Ignore

        return try {
            val root = JSONObject(payload)
            val choices = root.optJSONArray("choices")
            if (choices == null || choices.length() == 0) {
                return StreamParseResult.Ignore
            }
            val delta = choices.getJSONObject(0).optJSONObject("delta")
            val content = delta?.optString("content")
            if (!content.isNullOrEmpty()) {
                StreamParseResult.Content(content)
            } else {
                StreamParseResult.Ignore
            }
        } catch (_: Exception) {
            StreamParseResult.Ignore
        }
    }

    /**
     * Opens an OpenAI-compatible chat-completions stream using [HttpURLConnection].
     * Runs on [kotlinx.coroutines.Dispatchers.IO] via [onDispatchersIo].
     *
     * For every content delta, [onDelta] is invoked. The function returns the full
     * assembled assistant reply (or partial text if the caller cancels the job).
     *
     * If the server does not return `text/event-stream`, the response is parsed as a
     * normal JSON completion and emitted as a single delta.
     */
    suspend fun streamCompletion(
        settings: Settings,
        history: List<ChatMessage>,
        onDelta: suspend (String) -> Unit
    ): String = onDispatchersIo {
        val url = URL("${settings.baseUrl.trimEnd('/')}/chat/completions")
        val connection = url.openConnection() as HttpURLConnection
        val fullText = StringBuilder()
        try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Authorization", "Bearer ${settings.apiKey}")
            connection.doOutput = true
            connection.useCaches = false
            connection.connectTimeout = 30_000
            connection.readTimeout = 60_000

            val body = buildRequestBody(settings.model, history, stream = true)
            connection.outputStream.use { os ->
                os.write(body.toByteArray(Charsets.UTF_8))
                os.flush()
            }

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                val errorText = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: "HTTP $responseCode"
                throw RuntimeException("Server returned $responseCode: $errorText")
            }

            val contentType = connection.contentType ?: ""
            if (!contentType.contains("text/event-stream", ignoreCase = true)) {
                val responseText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val content = parseResponse(responseText)
                if (content.isNotEmpty()) {
                    onDelta(content)
                    fullText.append(content)
                }
                return@onDispatchersIo fullText.toString()
            }

            connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                var line: String?
                while (true) {
                    line = reader.readLine()
                    if (line == null) break
                    when (val result = parseStreamLine(line)) {
                        is StreamParseResult.Content -> {
                            fullText.append(result.text)
                            onDelta(result.text)
                        }
                        is StreamParseResult.Done -> return@use
                        is StreamParseResult.Ignore -> Unit
                    }
                }
            }
            fullText.toString()
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Performs a GET request to `{baseUrl}/models` to verify connectivity.
     * Returns a localized success message or throws an exception with the error details.
     */
    suspend fun testConnection(settings: Settings): String = onDispatchersIo {
        val url = URL("${settings.baseUrl.trimEnd('/')}/models")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.setRequestProperty("Authorization", "Bearer ${settings.apiKey}")
            connection.connectTimeout = 30_000
            connection.readTimeout = 30_000

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                val errorText = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: "HTTP $responseCode"
                throw RuntimeException(errorText)
            }
            // Read and discard body to complete the request cleanly.
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            "OK"
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val DATA_PREFIX = "data: "
        private const val DONE_MARKER = "[DONE]"
    }
}

data class ChatMessage(
    val role: String,
    val content: String
)

sealed class StreamParseResult {
    data class Content(val text: String) : StreamParseResult()
    data object Done : StreamParseResult()
    data object Ignore : StreamParseResult()
}

/**
 * Inline helper that executes [block] on the IO dispatcher and returns its result.
 */
private suspend fun <T> onDispatchersIo(block: suspend () -> T): T {
    return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        block()
    }
}
