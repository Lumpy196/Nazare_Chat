package com.nazare.assistant.network

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.nazare.assistant.common.LogTags
import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.model.TokenUsage
import com.nazare.assistant.network.NetworkConstants.ANTHROPIC_API_PATH
import com.nazare.assistant.network.NetworkConstants.ANTHROPIC_API_VERSION
import com.nazare.assistant.network.NetworkConstants.ANTHROPIC_STREAM_URL
import com.nazare.assistant.network.NetworkConstants.CONTENT_TYPE_JSON
import com.nazare.assistant.network.NetworkConstants.RETRYABLE_HTTP_CODES
import com.nazare.assistant.network.ProviderMessages.AUTH_TOKEN_MISSING
import com.nazare.assistant.network.ProviderMessages.LOG_NON_STREAM_ERROR
import com.nazare.assistant.network.ProviderMessages.LOG_NON_STREAM_SUCCESS
import com.nazare.assistant.network.ProviderMessages.LOG_STREAM_ERROR
import com.nazare.assistant.network.ProviderMessages.LOG_STREAM_SUCCESS
import com.nazare.assistant.network.ProviderMessages.EMPTY_RESPONSE_BODY
import com.nazare.assistant.network.dto.AnthropicContentBlockDelta
import com.nazare.assistant.network.dto.AnthropicMessage
import com.nazare.assistant.network.dto.AnthropicMessageRequest
import com.nazare.assistant.network.dto.AnthropicMessageResponse
import com.nazare.assistant.network.dto.AnthropicContentBlockStop
import com.nazare.assistant.network.dto.AnthropicMessageDelta
import com.nazare.assistant.network.dto.AnthropicMessageStop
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
class AnthropicProviderAdapter @Inject constructor(
    private val api: AnthropicApiService,
    private val authManager: AuthManager,
    
    @Named("streaming") private val streamingClient: OkHttpClient,
    private val gson: Gson
) : ChatProvider {

    override val id: ProviderId = ProviderId.CLAUDE

    override suspend fun nonStreamChat(request: ChatRequest): ChatResult {
        val token = authManager.getToken(id.name)
            ?: throw AuthException(AUTH_TOKEN_MISSING)

        val userContent = request.messages.last().content
        val messages = request.messages
            .filter { it.role != ChatRole.SYSTEM }
            .map { AnthropicMessage(role = if (it.role == ChatRole.ASSISTANT) "assistant" else "user", content = it.content) }

        val systemMsg = request.messages.firstOrNull { it.role == ChatRole.SYSTEM }?.content

        val anthropicRequest = AnthropicMessageRequest(
            model = request.model,
            maxTokens = request.maxTokens,
            temperature = request.temperature,
            system = systemMsg,
            messages = messages,
            stream = false
        )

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
                api.messages(anthropicRequest)
            }
            val firstText = result.content.firstOrNull { it.type == "text" }?.text ?: ""
            Log.d(LogTags.API, LOG_NON_STREAM_SUCCESS.format(request.requestId, ANTHROPIC_API_PATH, firstText.length))
            ChatResult(
                message = ChatMessage(role = ChatRole.ASSISTANT, content = firstText),
                tokenUsage = result.usage?.let {
                    TokenUsage(promptTokens = it.inputTokens, completionTokens = it.outputTokens, totalTokens = it.inputTokens + it.outputTokens)
                }
            )
        } catch (e: Exception) {
            Log.d(LogTags.API, LOG_NON_STREAM_ERROR.format(request.requestId, ANTHROPIC_API_PATH, e.message))
            throw e
        }
    }

    override fun streamChat(request: ChatRequest): Flow<ChatEvent> = flow {
        val startTime = System.currentTimeMillis()
        var firstTokenTime = 0L
        var chunkCount = 0
        var outputTokens = 0

        val token = authManager.getToken(id.name)
            ?: throw AuthException(AUTH_TOKEN_MISSING)

        val userContent = request.messages.last().content
        val messages = request.messages
            .filter { it.role != ChatRole.SYSTEM }
            .map { AnthropicMessage(role = if (it.role == ChatRole.ASSISTANT) "assistant" else "user", content = it.content) }

        val systemMsg = request.messages.firstOrNull { it.role == ChatRole.SYSTEM }?.content

        val anthropicRequest = AnthropicMessageRequest(
            model = request.model,
            maxTokens = request.maxTokens,
            temperature = request.temperature,
            system = systemMsg,
            messages = messages,
            stream = true
        )
        val jsonBody = gson.toJson(anthropicRequest)

        val httpRequest = Request.Builder()
            .url(ANTHROPIC_STREAM_URL)
            .header(AuthInterceptor.HEADER_PROVIDER, id.name)
            .header("anthropic-version", ANTHROPIC_API_VERSION)
            .post(jsonBody.toRequestBody(CONTENT_TYPE_JSON.toMediaType()))
            .build()

        val response = streamingClient.newCall(httpRequest).execute()
        if (!response.isSuccessful) {
            val code = response.code
            response.close()
            throw when (code) {
                401, 403 -> AuthException("认证失败 (HTTP $code)")
                else -> IOException("Streaming request failed: HTTP $code")
            }
        }

        val body = response.body ?: run {
            response.close()
            throw IOException(EMPTY_RESPONSE_BODY)
        }

        val source = body.source()
        val fullContent = StringBuilder()
        var currentEvent: String? = null

        try {
            while (true) {
                val line = source.readUtf8Line() ?: break
                if (line.startsWith("event: ")) {
                    currentEvent = line.removePrefix("event: ").trim()
                    continue
                }
                if (!line.startsWith("data: ")) continue

                val jsonStr = line.removePrefix("data: ").trim()
                val eventType = currentEvent ?: "unknown"

                when (eventType) {
                    "content_block_delta" -> {
                        val delta = try {
                            gson.fromJson(jsonStr, AnthropicContentBlockDelta::class.java)
                        } catch (e: JsonSyntaxException) { continue }
                        val text = delta.delta.text ?: continue
                        if (firstTokenTime == 0L) firstTokenTime = System.currentTimeMillis()
                        chunkCount++
                        fullContent.append(text)
                        emit(ChatEvent.ChatDelta(text))
                    }
                    "message_delta" -> {
                        val msgDelta = try {
                            gson.fromJson(jsonStr, AnthropicMessageDelta::class.java)
                        } catch (e: JsonSyntaxException) { continue }
                        outputTokens = msgDelta.usage?.outputTokens ?: 0
                    }
                    "message_stop" -> {
                        val elapsed = System.currentTimeMillis() - startTime
                        val ttft = if (firstTokenTime > 0) firstTokenTime - startTime else elapsed
                        Log.d(LogTags.API, LOG_STREAM_SUCCESS.format(request.requestId, fullContent.length, ttft, chunkCount, elapsed))
                        emit(ChatEvent.ChatDone(
                            fullContent = fullContent.toString(),
                            tokenUsage = if (outputTokens > 0) TokenUsage(
                                promptTokens = 0, completionTokens = outputTokens, totalTokens = outputTokens
                            ) else null
                        ))
                        return@flow
                    }
                }
                currentEvent = null
            }
        } catch (e: IOException) {
            val elapsed = System.currentTimeMillis() - startTime
            val ttft = if (firstTokenTime > 0) firstTokenTime - startTime else -1L
            Log.d(LogTags.API, LOG_STREAM_ERROR.format(request.requestId, ttft, chunkCount, fullContent.length, elapsed))
            if (fullContent.isNotEmpty()) {
                emit(ChatEvent.ChatDone(fullContent = fullContent.toString(), tokenUsage = null))
            }
            throw e
        } finally {
            response.close()
        }
    }.flowOn(Dispatchers.IO)

    override fun estimateToken(request: ChatRequest): Int =
        request.messages.sumOf { it.content.length / 4 }

    override fun mapError(throwable: Throwable): ChatError =
        ErrorMapper.map(throwable)
}
