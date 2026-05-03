package com.nazare.assistant.feature.chat

import com.nazare.assistant.common.Result
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import javax.inject.Inject

class SendMessageUseCase @Inject constructor(
    private val chatRepository: ChatRepository
) {
    suspend operator fun invoke(
        content: String,
        providerId: ProviderId,
        model: String,
        history: List<ChatMessage>
    ): Result<ChatResult> {
        val userMessage = ChatMessage(role = ChatRole.USER, content = content)
        val messages = history + userMessage
        val request = ChatRequest(
            messages = messages,
            providerId = providerId,
            model = model
        )
        return chatRepository.sendMessage(providerId, request)
    }
}
