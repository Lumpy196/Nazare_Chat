package com.nazare.assistant.network.dto

import com.google.gson.annotations.SerializedName

data class OpenAiChatRequest(
    val model: String,
    val messages: List<OpenAiMessage>,
    val stream: Boolean = false,
    val temperature: Double? = null,
    @SerializedName("top_p") val topP: Double? = null,
    @SerializedName("max_tokens") val maxTokens: Int? = null
)

data class OpenAiMessage(
    val role: String,
    val content: String
)
