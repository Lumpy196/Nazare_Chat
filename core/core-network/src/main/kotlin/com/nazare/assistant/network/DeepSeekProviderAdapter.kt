package com.nazare.assistant.network

import android.util.Log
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
class DeepSeekProviderAdapter @Inject constructor(
    private val api: DeepSeekApiService,
    private val authManager: AuthManager,
    private val authInterceptor: AuthInterceptor
) : ChatProvider {

    override val id: ProviderId = ProviderId.DEEPSEEK

    override suspend fun nonStreamChat(request: ChatRequest): ChatResult {
        val token = authManager.getToken(id.name)
            ?: throw AuthException("未配置 API Key，请在设置页配置")
        authInterceptor.setToken(token)

        return try {
            val result = RetryPolicy.execute(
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
            Log.d("ATP_API", "apiResponse: endpoint=DeepSeek/v1/chat/completions, status=success, bodyLength=${result.message.content.length}")
            result
        } catch (e: Exception) {
            Log.d("ATP_API", "apiResponse: endpoint=DeepSeek/v1/chat/completions, status=error, error=${e.message}")
            throw e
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

    // Token key resolved via id.name (ProviderId.DEEPSEEK) — kept in sync with SettingsScreen
}

class AuthException(message: String) : Exception(message)
