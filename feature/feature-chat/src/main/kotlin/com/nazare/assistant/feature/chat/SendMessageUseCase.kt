package com.nazare.assistant.feature.chat

import com.nazare.assistant.common.Result
import com.nazare.assistant.database.dao.ProviderConfigDao
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.provider.ProviderRepository
import javax.inject.Inject

class SendMessageUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
    private val providerRepository: ProviderRepository,
    private val providerConfigDao: ProviderConfigDao
) {
    suspend operator fun invoke(
        content: String,
        userMessageId: String,
        conversationId: String,
        history: List<ChatMessage>
    ): Result<ChatResult> {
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
        return chatRepository.sendMessage(
            conversationId = conversationId,
            providerId = providerId,
            request = request,
            userMessageId = userMessageId
        )
    }
}
