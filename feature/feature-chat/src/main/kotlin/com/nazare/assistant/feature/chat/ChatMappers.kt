package com.nazare.assistant.feature.chat

import com.nazare.assistant.database.entity.MessageEntity
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRole

fun MessageEntity.toChatMessage(): ChatMessage = ChatMessage(
    id = id,
    role = ChatRole.valueOf(role.uppercase()),
    content = content,
    timestamp = createdAt
)

fun ChatMessage.toMessageEntity(
    conversationId: String,
    status: String
): MessageEntity = MessageEntity(
    id = id,
    conversationId = conversationId,
    role = role.name.lowercase(),
    content = content,
    status = status,
    createdAt = System.currentTimeMillis()
)
