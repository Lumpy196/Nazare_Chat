package com.nazare.assistant.model

sealed class ChatEvent {
    data class ChatDelta(val content: String) : ChatEvent()
    data class ChatDone(val fullContent: String, val tokenUsage: TokenUsage? = null) : ChatEvent()
}

data class TokenUsage(
    val promptTokens: Int,
    val completionTokens: Int,
    val totalTokens: Int
)
