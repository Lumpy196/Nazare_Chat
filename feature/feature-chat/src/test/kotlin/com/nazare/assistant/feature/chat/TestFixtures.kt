package com.nazare.assistant.feature.chat

import com.nazare.assistant.database.entity.ConversationEntity
import com.nazare.assistant.database.entity.MessageEntity
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId

object TestFixtures {

    fun testConversation(
        id: String = "conv-1",
        title: String = "Test Chat",
        updatedAt: Long = 1000L,
        providerId: String = ProviderId.DEEPSEEK.name
    ) = ConversationEntity(id, title, updatedAt, providerId)

    fun testMessageEntity(
        id: String = "msg-1",
        conversationId: String = "conv-1",
        role: String = "user",
        content: String = "Hello",
        status: String = "success",
        createdAt: Long = 500L
    ) = MessageEntity(id, conversationId, role, content, status, createdAt)

    fun testRequest(
        content: String = "Hello",
        providerId: ProviderId = ProviderId.DEEPSEEK,
        model: String = "deepseek-v4-flash"
    ) = ChatRequest(
        messages = listOf(ChatMessage(ChatRole.USER, content)),
        providerId = providerId,
        model = model
    )

    fun testResult(content: String = "Hi there!") = ChatResult(
        message = ChatMessage(ChatRole.ASSISTANT, content)
    )

    fun testChatMessage(
        role: ChatRole = ChatRole.USER,
        content: String = "Hello"
    ) = ChatMessage(role, content)
}
