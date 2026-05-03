package com.nazare.assistant.network

import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ProviderId
import kotlinx.coroutines.flow.Flow

interface ChatProvider {
    val id: ProviderId
    suspend fun nonStreamChat(request: ChatRequest): ChatResult
    fun streamChat(request: ChatRequest): Flow<ChatEvent>
    fun estimateToken(request: ChatRequest): Int
    fun mapError(throwable: Throwable): ChatError
}
