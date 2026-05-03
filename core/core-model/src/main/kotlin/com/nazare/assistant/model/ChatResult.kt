package com.nazare.assistant.model

data class ChatResult(
    val message: ChatMessage,
    val tokenUsage: TokenUsage? = null
)
