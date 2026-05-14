package com.nazare.assistant.feature.chat

import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.provider.ProviderRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class StreamMessageUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
    private val providerRepository: ProviderRepository
) {
    operator fun invoke(
        content: String,
        userMessageId: String,
        conversationId: String,
        history: List<ChatMessage>
    ): Flow<ChatEvent> {
        val providerId = providerRepository.getCurrentProvider()
        val model = providerId.defaultModel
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
        return chatRepository.streamMessage(
            providerId = providerId,
            request = request
        )
    }
}
