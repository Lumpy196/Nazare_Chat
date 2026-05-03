package com.nazare.assistant.network

import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.network.dto.toChatResult
import com.nazare.assistant.network.dto.toOpenAiRequest
import com.nazare.assistant.provider.AuthManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SecondaryProviderAdapter @Inject constructor(
    private val api: DeepSeekApiService,
    private val authManager: AuthManager,
    private val authInterceptor: AuthInterceptor
) : ChatProvider {

    override val id: ProviderId = ProviderId.SECONDARY

    override suspend fun nonStreamChat(request: ChatRequest): ChatResult {
        val token = authManager.getToken(TOKEN_KEY)
            ?: throw AuthException("DeepSeek API Key 未配置，请在设置页填写")

        authInterceptor.setToken(token)

        return RetryPolicy.execute(
            shouldRetry = { e ->
                when (e) {
                    is AuthException -> false
                    is retrofit2.HttpException -> e.code() in listOf(429, 500, 502, 503, 504)
                    is IOException -> true
                    else -> false
                }
            }
        ) {
            val response = api.chatCompletions(request.toOpenAiRequest())
            response.toChatResult()
        }
    }

    override fun streamChat(request: ChatRequest): Flow<ChatEvent> {
        return emptyFlow() // Sprint B
    }

    override fun estimateToken(request: ChatRequest): Int {
        return request.messages.sumOf { it.content.length / 4 }
    }

    override fun mapError(throwable: Throwable): ChatError {
        return ErrorMapper.map(throwable)
    }

    companion object {
        private const val TOKEN_KEY = "sk-6e185892f95c408e905da2db70ae7688"
        //private const val TOKEN_KEY = "deepseek"
    }
}

class AuthException(message: String) : Exception(message)
