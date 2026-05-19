package com.nazare.assistant.network

import android.util.Log
import com.google.gson.Gson
import com.nazare.assistant.common.LogTags
import com.google.gson.JsonSyntaxException
import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.model.TokenUsage
import com.nazare.assistant.network.NetworkConstants.CONTENT_TYPE_JSON
import com.nazare.assistant.network.NetworkConstants.DEEPSEEK_API_PATH
import com.nazare.assistant.network.NetworkConstants.DEEPSEEK_STREAM_URL
import com.nazare.assistant.network.NetworkConstants.RETRYABLE_HTTP_CODES
import com.nazare.assistant.network.NetworkConstants.SSE_DATA_PREFIX
import com.nazare.assistant.network.NetworkConstants.SSE_DONE_SENTINEL
import com.nazare.assistant.network.ProviderMessages.AUTH_TOKEN_MISSING
import com.nazare.assistant.network.ProviderMessages.LOG_NON_STREAM_ERROR
import com.nazare.assistant.network.ProviderMessages.LOG_NON_STREAM_SUCCESS
import com.nazare.assistant.network.ProviderMessages.LOG_STREAM_ERROR
import com.nazare.assistant.network.ProviderMessages.LOG_STREAM_SUCCESS
import com.nazare.assistant.network.ProviderMessages.EMPTY_RESPONSE_BODY
import com.nazare.assistant.network.ProviderMessages.SSE_PARSE_ERROR
import com.nazare.assistant.network.ProviderMessages.STREAMING_HTTP_FAILED
import com.nazare.assistant.network.dto.OpenAiStreamChunk
import com.nazare.assistant.network.dto.toChatResult
import com.nazare.assistant.network.dto.toOpenAiRequest
import com.nazare.assistant.provider.AuthManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
class DeepSeekProviderAdapter @Inject constructor(
    private val api: DeepSeekApiService,
    private val authManager: AuthManager,
    @Named("streaming") private val streamingClient: OkHttpClient,
    private val gson: Gson
) : ChatProvider {

    override val id: ProviderId = ProviderId.DEEPSEEK

    override suspend fun nonStreamChat(request: ChatRequest): ChatResult {
        val token = authManager.getToken(id.name)
            ?: throw AuthException(AUTH_TOKEN_MISSING)

        return try {
            val result = RetryPolicy.execute(
                shouldRetry = { e ->
                    when (e) {
                        is AuthException -> false
                        is retrofit2.HttpException -> e.code() in RETRYABLE_HTTP_CODES
                        is IOException -> true
                        else -> false
                    }
                }
            ) {
                val response = api.chatCompletions(request.toOpenAiRequest())
                response.toChatResult()
            }
            Log.d(LogTags.API, LOG_NON_STREAM_SUCCESS.format(
                request.requestId, DEEPSEEK_API_PATH, result.message.content.length))
            result
        } catch (e: Exception) {
            Log.d(LogTags.API, LOG_NON_STREAM_ERROR.format(
                request.requestId, DEEPSEEK_API_PATH, e.message))
            throw e
        }
    }

    override fun streamChat(request: ChatRequest): Flow<ChatEvent> = flow {
        val startTime = System.currentTimeMillis()
        var firstTokenTime = 0L
        var chunkCount = 0

        val token = authManager.getToken(id.name)
            ?: throw AuthException(AUTH_TOKEN_MISSING)

        val openAiRequest = request.toOpenAiRequest(stream = true)
        val jsonBody = gson.toJson(openAiRequest)

        val httpRequest = Request.Builder()
            .url(DEEPSEEK_STREAM_URL)
            .header(AuthInterceptor.HEADER_PROVIDER, id.name)
            .post(jsonBody.toRequestBody(CONTENT_TYPE_JSON.toMediaType()))
            .build()

        val response = streamingClient.newCall(httpRequest).execute()
        if (!response.isSuccessful) {
            val code = response.code
            response.close()
            throw when (code) {
                401, 403 -> AuthException("认证失败 (HTTP $code)")
                else -> IOException(STREAMING_HTTP_FAILED.format(code))
            }
        }

        val body = response.body ?: run {
            response.close()
            throw IOException(EMPTY_RESPONSE_BODY)
        }

        val source = body.source()
        val fullContent = StringBuilder()

        try {
            while (true) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith(SSE_DATA_PREFIX)) continue

                val jsonStr = line.removePrefix(SSE_DATA_PREFIX).trim()
                if (jsonStr == SSE_DONE_SENTINEL) break

                val chunk = try {
                    gson.fromJson(jsonStr, OpenAiStreamChunk::class.java)
                } catch (e: JsonSyntaxException) {
                    Log.w(LogTags.API, SSE_PARSE_ERROR.format(e.message))
                    continue
                }

                val choice = chunk.choices.firstOrNull() ?: continue
                val deltaContent = choice.delta.content
                if (deltaContent != null) {
                    if (firstTokenTime == 0L) {
                        firstTokenTime = System.currentTimeMillis()
                    }
                    chunkCount++
                    fullContent.append(deltaContent)
                    emit(ChatEvent.ChatDelta(deltaContent))
                }

                if (choice.finishReason == "stop") {
                    val tokenUsage = chunk.usage?.let {
                        TokenUsage(
                            promptTokens = it.promptTokens,
                            completionTokens = it.completionTokens,
                            totalTokens = it.totalTokens
                        )
                    }
                    val elapsed = System.currentTimeMillis() - startTime
                    val ttft = if (firstTokenTime > 0) firstTokenTime - startTime else elapsed
                    Log.d(LogTags.API, LOG_STREAM_SUCCESS.format(
                        request.requestId, fullContent.length, ttft, chunkCount, elapsed))
                    val perfLevel = when { ttft < 2000 -> "✓" ; ttft < 5000 -> "⚠" ; else -> "✗" }
                    Log.d(LogTags.PERF, "streamMetrics: provider=DeepSeek, ttft=${ttft}ms, chunks=$chunkCount, elapsed=${elapsed}ms, level=$perfLevel")
                    emit(ChatEvent.ChatDone(
                        fullContent = fullContent.toString(),
                        tokenUsage = tokenUsage
                    ))
                    return@flow
                }
            }
        } catch (e: IOException) {
            val elapsed = System.currentTimeMillis() - startTime
            val ttft = if (firstTokenTime > 0) firstTokenTime - startTime else -1L
            Log.d(LogTags.API, LOG_STREAM_ERROR.format(
                request.requestId, ttft, chunkCount, fullContent.length, elapsed))
            if (fullContent.isNotEmpty()) {
                emit(ChatEvent.ChatDone(fullContent = fullContent.toString(), tokenUsage = null))
            }
            throw e
        } finally {
            response.close()
        }
    }.flowOn(Dispatchers.IO)

    override fun estimateToken(request: ChatRequest): Int {
        return request.messages.sumOf { it.content.length / 4 }
    }

    override fun mapError(throwable: Throwable): ChatError {
        return ErrorMapper.map(throwable)
    }
}

class AuthException(message: String) : Exception(message)
