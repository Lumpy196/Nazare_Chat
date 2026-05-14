package com.nazare.assistant.network

import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.network.ProviderMessages.COPILOT_NOT_IMPLEMENTED
import com.nazare.assistant.network.ProviderMessages.COPILOT_STUB_RESPONSE
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CopilotProviderAdapter @Inject constructor() : ChatProvider {

    override val id: ProviderId = ProviderId.COPILOT

    override suspend fun nonStreamChat(request: ChatRequest): ChatResult {
        throw AuthException(COPILOT_NOT_IMPLEMENTED)
    }

    override fun streamChat(request: ChatRequest): Flow<ChatEvent> = flow {
        emit(ChatEvent.ChatDone(fullContent = COPILOT_STUB_RESPONSE, tokenUsage = null))
    }

    override fun estimateToken(request: ChatRequest): Int {
        return request.messages.sumOf { it.content.length / 4 }
    }

    override fun mapError(throwable: Throwable): ChatError {
        return ErrorMapper.map(throwable)
    }
}
