package com.nazare.assistant.network

import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ProviderId
import kotlinx.coroutines.flow.Flow

interface ChatProvider {
    val id: ProviderId

    /**
     * Returns a [Flow] of [ChatEvent] for real-time token-by-token output.
     *
     * Contract: every implementation MUST eventually emit a terminal event
     * ([ChatEvent.ChatDone]) or throw an exception.  A Flow that completes
     * without emitting ChatDone is a violation — callers rely on ChatDone
     * to finalize the UI state and persist the message.
     */
    fun streamChat(request: ChatRequest): Flow<ChatEvent>

    suspend fun nonStreamChat(request: ChatRequest): ChatResult
    fun estimateToken(request: ChatRequest): Int
    fun mapError(throwable: Throwable): ChatError
}
