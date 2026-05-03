package com.nazare.assistant.model

data class ChatMessage(
    val role: ChatRole,
    val content: String
)

enum class ChatRole {
    SYSTEM,
    USER,
    ASSISTANT
}
