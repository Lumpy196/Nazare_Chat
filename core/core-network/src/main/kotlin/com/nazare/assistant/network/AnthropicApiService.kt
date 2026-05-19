package com.nazare.assistant.network

import com.nazare.assistant.network.dto.AnthropicMessageRequest
import com.nazare.assistant.network.dto.AnthropicMessageResponse
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Streaming

interface AnthropicApiService {

    @Headers("X-Nazare-Provider: CLAUDE", "anthropic-version: 2023-06-01")
    @POST("v1/messages")
    suspend fun messages(@Body request: AnthropicMessageRequest): AnthropicMessageResponse

    @Headers("X-Nazare-Provider: CLAUDE", "anthropic-version: 2023-06-01")
    @Streaming
    @POST("v1/messages")
    suspend fun messagesStream(@Body request: AnthropicMessageRequest): Response<ResponseBody>
}
