package com.nazare.assistant.feature.chat

import com.nazare.assistant.database.dao.ProviderConfigDao
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.provider.ProviderRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class StreamMessageUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
    private val providerRepository: ProviderRepository,
    private val providerConfigDao: ProviderConfigDao
) {
    suspend operator fun invoke(
        content: String,
        userMessageId: String,
        conversationId: String,
        history: List<ChatMessage>
    ): Flow<ChatEvent> {
        val providerId = providerRepository.getCurrentProvider()
        val config = providerConfigDao.getById(providerId.name)
        val userMessage = ChatMessage(
            id = userMessageId,
            role = ChatRole.USER,
            content = content
        )
        val messages = history + userMessage
        val request = ChatRequest(
            messages = messages,
            providerId = providerId,
            model = config?.model ?: providerId.defaultModel,
            temperature = config?.temperature ?: 0.7,
            topP = config?.topP ?: 1.0,
            maxTokens = config?.maxTokens ?: 4096
        )
        return chatRepository.streamMessage(
            providerId = providerId,
            request = request
        )
    }
}
