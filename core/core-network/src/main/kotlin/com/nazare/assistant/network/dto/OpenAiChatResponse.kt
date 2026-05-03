package com.nazare.assistant.network.dto

import com.google.gson.annotations.SerializedName

data class OpenAiChatResponse(
    val id: String,
    val `object`: String,
    val created: Long,
    val model: String,
    val choices: List<OpenAiChoice>,
    val usage: OpenAiUsage?
)

data class OpenAiChoice(
    val index: Int,
    val message: OpenAiResponseMessage,
    @SerializedName("finish_reason") val finishReason: String?
)

data class OpenAiResponseMessage(
    val role: String,
    val content: String
)

data class OpenAiUsage(
    @SerializedName("prompt_tokens") val promptTokens: Int,
    @SerializedName("completion_tokens") val completionTokens: Int,
    @SerializedName("total_tokens") val totalTokens: Int
)
