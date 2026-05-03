package com.nazare.assistant.network

import com.nazare.assistant.network.dto.OpenAiChatRequest
import com.nazare.assistant.network.dto.OpenAiChatResponse
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Streaming

interface DeepSeekApiService {

    @POST("v1/chat/completions")
    suspend fun chatCompletions(@Body request: OpenAiChatRequest): OpenAiChatResponse

    @Streaming
    @POST("v1/chat/completions")
    suspend fun chatCompletionsStream(@Body request: OpenAiChatRequest): Response<ResponseBody>
}
