package com.nazare.assistant.network

import com.nazare.assistant.network.dto.OpenAiChatRequest
import com.nazare.assistant.network.dto.OpenAiChatResponse
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Streaming

interface DeepSeekApiService {

    @Headers("X-Nazare-Provider: DEEPSEEK")
    @POST("v1/chat/completions")
    suspend fun chatCompletions(@Body request: OpenAiChatRequest): OpenAiChatResponse

    @Headers("X-Nazare-Provider: DEEPSEEK")
    @Streaming
    @POST("v1/chat/completions")
    suspend fun chatCompletionsStream(@Body request: OpenAiChatRequest): Response<ResponseBody>
}
