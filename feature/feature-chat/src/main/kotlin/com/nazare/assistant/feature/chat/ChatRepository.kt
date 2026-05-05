package com.nazare.assistant.feature.chat

import com.nazare.assistant.common.Result
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.network.ChatException
import com.nazare.assistant.network.ErrorMapper
import com.nazare.assistant.network.ProviderFactory
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepository @Inject constructor(
    private val providerFactory: ProviderFactory
) {

    suspend fun sendMessage(providerId: ProviderId, request: ChatRequest): Result<ChatResult> {
        return try {
            val provider = providerFactory.select(providerId)
            val result = provider.nonStreamChat(request)
            Result.Success(result)
        } catch (e: Exception) {
            val chatError = ErrorMapper.map(e)
            Result.Error(ChatException(chatError))
        }
    }

    fun streamMessage(providerId: ProviderId, request: ChatRequest): Flow<ChatEvent> {
        val provider = providerFactory.select(providerId)
        return provider.streamChat(request)
    }
}
