package com.midroid.agentone.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure helper that builds the JSON request body for a chat-completions endpoint
 * and parses the JSON response.  This class has no Android dependencies and is
 * unit-testable.
 */
class ChatApi {

    fun buildRequestBody(model: String, messages: List<ChatMessage>): String {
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
        }.toString()
    }

    fun parseResponse(json: String): String {
        val root = JSONObject(json)
        val choices = root.getJSONArray("choices")
        val first = choices.getJSONObject(0)
        return first.getJSONObject("message").getString("content")
    }
}

data class ChatMessage(
    val role: String,
    val content: String
)
