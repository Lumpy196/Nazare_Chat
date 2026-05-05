package com.nazare.assistant.model

data class ChatMessage(
    val role: ChatRole,
    val content: String,
    val id: String = java.util.UUID.randomUUID().toString()
)

enum class ChatRole {
    SYSTEM,
    USER,
    ASSISTANT
}
