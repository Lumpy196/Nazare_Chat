package com.nazare.assistant.model

data class ChatMessage(
    val role: ChatRole,
    val content: String,
    val id: String = java.util.UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis()
)

enum class ChatRole {
    SYSTEM,
    USER,
    ASSISTANT
}
