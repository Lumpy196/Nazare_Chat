package com.nazare.assistant.network.dto

import com.google.gson.annotations.SerializedName

data class OpenAiStreamChunk(
    val id: String,
    val `object`: String,
    val created: Long,
    val model: String,
    val choices: List<OpenAiStreamChoice>,
    val usage: OpenAiUsage? = null
)

data class OpenAiStreamChoice(
    val index: Int,
    val delta: OpenAiStreamDelta,
    @SerializedName("finish_reason") val finishReason: String?
)

data class OpenAiStreamDelta(
    val role: String? = null,
    val content: String? = null
)
