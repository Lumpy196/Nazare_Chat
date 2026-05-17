package com.nazare.assistant.network.dto

import com.google.gson.annotations.SerializedName

// ── Request ──

data class AnthropicMessageRequest(
    val model: String,
    @SerializedName("max_tokens") val maxTokens: Int,
    val temperature: Double = 0.7,
    val system: String? = null,
    val messages: List<AnthropicMessage>,
    val stream: Boolean = false
)

data class AnthropicMessage(
    val role: String,
    val content: String
)

// ── Non-Streaming Response ──

data class AnthropicMessageResponse(
    val id: String,
    val type: String,
    val role: String,
    val model: String,
    val content: List<AnthropicContentBlock>,
    @SerializedName("stop_reason") val stopReason: String?,
    val usage: AnthropicUsage
)

data class AnthropicContentBlock(
    val type: String,
    val text: String?
)

data class AnthropicUsage(
    @SerializedName("input_tokens") val inputTokens: Int,
    @SerializedName("output_tokens") val outputTokens: Int
)

// ── Streaming SSE Events ──

data class AnthropicMessageStart(
    val type: String,
    val message: AnthropicStreamMessage
)

data class AnthropicStreamMessage(
    val id: String,
    val type: String,
    val role: String,
    val model: String,
    val usage: AnthropicUsage?
)

data class AnthropicContentBlockStart(
    val type: String,
    val index: Int,
    @SerializedName("content_block") val contentBlock: AnthropicContentBlock
)

data class AnthropicContentBlockDelta(
    val type: String,
    val index: Int,
    val delta: AnthropicDelta
)

data class AnthropicDelta(
    val type: String,
    val text: String?,
    @SerializedName("partial_json") val partialJson: String?,
    val thinking: String?
)

data class AnthropicContentBlockStop(
    val type: String,
    val index: Int
)

data class AnthropicMessageDelta(
    val type: String,
    val delta: AnthropicStopDelta,
    val usage: AnthropicUsage?
)

data class AnthropicStopDelta(
    @SerializedName("stop_reason") val stopReason: String
)

data class AnthropicMessageStop(
    val type: String
)
