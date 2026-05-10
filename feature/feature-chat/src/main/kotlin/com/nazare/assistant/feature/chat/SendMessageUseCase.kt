package com.nazare.assistant.feature.chat

import com.nazare.assistant.common.Result
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.provider.ProviderRepository
import javax.inject.Inject

class SendMessageUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
    private val providerRepository: ProviderRepository
) {
    suspend operator fun invoke(
        content: String,
        userMessageId: String,
        conversationId: String,
        history: List<ChatMessage>
    ): Result<ChatResult> {
        val providerId = providerRepository.getCurrentProvider()
        val model = when (providerId) {
            ProviderId.COPILOT -> "gpt-4.1"
            ProviderId.SECONDARY -> "deepseek-v4-flash"
        }
        val userMessage = ChatMessage(
            id = userMessageId,
            role = ChatRole.USER,
            content = content
        )
        val messages = history + userMessage
        val request = ChatRequest(
            messages = messages,
            providerId = providerId,
            model = model
        )
        return chatRepository.sendMessage(
            conversationId = conversationId,
            providerId = providerId,
            request = request,
            userMessageId = userMessageId
        )
    }
}
