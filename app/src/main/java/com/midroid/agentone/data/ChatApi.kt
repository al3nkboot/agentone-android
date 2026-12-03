package com.midroid.agentone.data

import android.content.Context
import com.midroid.agentone.R
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONException
import java.math.BigDecimal
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job

/**
 * Pure helper that builds the JSON request body for a chat-completions endpoint,
 * parses JSON responses, parses OpenAI-compatible SSE stream lines, and parses
 * the `/models` endpoint.
 *
 * Error handling uses [friendlyError] to produce short, user-safe messages and
 * optional hint resource IDs. Network methods throw [ChatApiException] on
 * non-2xx responses.
 */
class ChatApi {

    fun buildRequestBody(
        model: String,
        messages: List<ChatMessage>,
        stream: Boolean = true,
        maxTokens: Int = DEFAULT_MAX_TOKENS
    ): String {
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
            put("max_tokens", maxTokens)
        }.toString()
    }

    fun parseResponse(json: String): String {
        val root = JSONObject(json)
        val choices = root.getJSONArray("choices")
        val first = choices.getJSONObject(0)
        // Android's org.json turns a JSON null into the literal string "null"
        // (JSON.toString -> String.valueOf(JSONObject.NULL)); guard it explicitly.
        val message = first.getJSONObject("message")
        return if (message.isNull("content")) "" else message.optString("content")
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
            // Reasoning models stream chunks with "content": null. On Android,
            // optString returns the literal "null" for those, which used to be
            // appended to the reply; isNull keeps such chunks empty.
            val content = delta?.takeIf { !it.isNull("content") }?.optString("content")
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
     * Parses the OpenAI-compatible `/models` endpoint response into a list of
     * [ModelInfo]. The function is pure and does not perform any I/O.
     *
     * A model is considered free when its `id` ends with `:free` or when both
     * `pricing.prompt` and `pricing.completion` are present and parse to zero.
     */
    fun parseModels(json: String): List<ModelInfo> {
        return try {
            parseModelsInternal(json)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseModelsInternal(json: String): List<ModelInfo> {
        val root = JSONObject(json)
        val data = root.optJSONArray("data") ?: return emptyList()
        val models = mutableListOf<ModelInfo>()
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").takeIf { it.isNotBlank() } ?: continue
            val name = obj.optString("name", "").ifBlank { id }
            val pricing = obj.optJSONObject("pricing")
            val promptPrice = pricing?.optString("prompt")?.takeIf { it.isNotBlank() }?.toBigDecimalOrNull()
            val completionPrice = pricing?.optString("completion")?.takeIf { it.isNotBlank() }?.toBigDecimalOrNull()
            val isFree = id.endsWith(":free") ||
                (promptPrice != null && completionPrice != null &&
                    promptPrice.compareTo(BigDecimal.ZERO) == 0 &&
                    completionPrice.compareTo(BigDecimal.ZERO) == 0)
            models.add(ModelInfo(id = id, name = name, isFree = isFree))
        }
        return models
    }

    /**
     * Produces a user-friendly [ApiError] from an HTTP error response.
     *
     * The message is extracted from OpenAI/OpenRouter error JSON (`error.message`
     * or a top-level `message`), masked to scheme+host for any URL, and truncated
     * to roughly 200 characters. The raw response body is never included.
     */
    fun friendlyError(code: Int, body: String?): ApiError {
        val extracted = extractErrorMessage(body)
        val masked = maskUrls(extracted ?: "HTTP $code")
        val message = truncateWithEllipsis(masked, 200)
        val hintRes = when (code) {
            401 -> R.string.error_hint_401
            402 -> R.string.error_hint_402
            429 -> R.string.error_hint_429
            else -> null
        }
        return ApiError(code = code, message = message, hintRes = hintRes)
    }

    private fun extractErrorMessage(body: String?): String? {
        if (body.isNullOrBlank()) return null
        return try {
            val root = JSONObject(body)
            root.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: root.optString("message").takeIf { it.isNotBlank() }
        } catch (_: JSONException) {
            null
        }
    }

    private fun maskUrls(text: String): String {
        return URL_REGEX.replace(text) { match ->
            val scheme = match.groupValues[1]
            val host = match.groupValues[2]
            "$scheme://$host/..."
        }
    }

    private fun truncateWithEllipsis(text: String, maxLength: Int): String {
        return if (text.length > maxLength) {
            text.take(maxLength) + "…"
        } else {
            text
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
        val cancellationHandle = currentCoroutineContext()[Job]?.invokeOnCompletion {
            connection.disconnect()
        }
        try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Authorization", "Bearer ${settings.apiKey}")
            connection.doOutput = true
            connection.useCaches = false
            connection.connectTimeout = 30_000
            connection.readTimeout = 60_000

            val body = buildRequestBody(settings.model, history, stream = true, maxTokens = settings.maxTokens)
            connection.outputStream.use { os ->
                os.write(body.toByteArray(Charsets.UTF_8))
                os.flush()
            }

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                val errorText = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: ""
                throw ChatApiException(friendlyError(responseCode, errorText))
            }

            val contentType = connection.contentType ?: ""
            if (!contentType.contains("text/event-stream", ignoreCase = true)) {
                currentCoroutineContext().ensureActive()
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
                    currentCoroutineContext().ensureActive()
                    line = reader.readLine()
                    if (line == null) break
                    currentCoroutineContext().ensureActive()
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
            cancellationHandle?.dispose()
            connection.disconnect()
        }
    }

    /**
     * Performs a GET request to `{baseUrl}/models` to verify connectivity.
     * Returns a localized success message or throws a [ChatApiException].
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
                    ?: ""
                throw ChatApiException(friendlyError(responseCode, errorText))
            }
            // Read and discard body to complete the request cleanly.
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            "OK"
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Fetches the list of available models from `{baseUrl}/models`.
     */
    suspend fun fetchModels(settings: Settings): List<ModelInfo> = onDispatchersIo {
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
                    ?: ""
                throw ChatApiException(friendlyError(responseCode, errorText))
            }
            val responseText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseModels(responseText)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val DATA_PREFIX = "data: "
        private const val DONE_MARKER = "[DONE]"
        const val DEFAULT_MAX_TOKENS = 4096
        private val URL_REGEX = Regex("""(https?)://([^/\s]+)(?:/[^\s]*)?""")
    }
}

data class ChatMessage(
    val role: String,
    val content: String
)

data class ModelInfo(
    val id: String,
    val name: String,
    val isFree: Boolean
)

data class ApiError(
    val code: Int,
    val message: String,
    val hintRes: Int?
)

class ChatApiException(val apiError: ApiError) : RuntimeException(apiError.message)

sealed class StreamParseResult {
    data class Content(val text: String) : StreamParseResult()
    data object Done : StreamParseResult()
    data object Ignore : StreamParseResult()
}

/**
 * Formats an [ApiError] for display. Known HTTP codes show the server message
 * plus a localized hint; other codes are prefixed with `HTTP CODE:`.
 */
fun formatApiError(context: Context, error: ApiError): String {
    val hint = error.hintRes?.let { context.getString(it) }
    return if (hint != null) {
        "${error.message}\n$hint"
    } else {
        "HTTP ${error.code}: ${error.message}"
    }
}

/**
 * Inline helper that executes [block] on the IO dispatcher and returns its result.
 */
private suspend fun <T> onDispatchersIo(block: suspend () -> T): T {
    return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        block()
    }
}
