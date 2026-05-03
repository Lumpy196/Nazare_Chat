package com.nazare.assistant.model

data class Message(
    val id: String,
    val conversationId: String,
    val role: ChatRole,
    val content: String,
    val status: MessageStatus,
    val createdAt: Long
)

enum class MessageStatus {
    SENDING,
    SUCCESS,
    ERROR
}
