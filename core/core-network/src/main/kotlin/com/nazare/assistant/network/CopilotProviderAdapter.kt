package com.nazare.assistant.network

import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CopilotProviderAdapter @Inject constructor() : ChatProvider {

    override val id: ProviderId = ProviderId.COPILOT

    override suspend fun nonStreamChat(request: ChatRequest): ChatResult {
        error("Not implemented: Copilot API integration pending")
    }

    override fun streamChat(request: ChatRequest): Flow<ChatEvent> {
        return emptyFlow()
    }

    override fun estimateToken(request: ChatRequest): Int {
        return request.messages.sumOf { it.content.length / 4 }
    }

    override fun mapError(throwable: Throwable): ChatError {
        return ErrorMapper.map(throwable)
    }
}
