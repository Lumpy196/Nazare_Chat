package com.nazare.assistant.network

import com.nazare.assistant.network.dto.AnthropicMessageRequest
import com.nazare.assistant.network.dto.AnthropicMessageResponse
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Streaming

interface AnthropicApiService {

    @POST("v1/messages")
    suspend fun messages(@Body request: AnthropicMessageRequest): AnthropicMessageResponse

    @Streaming
    @POST("v1/messages")
    suspend fun messagesStream(@Body request: AnthropicMessageRequest): Response<ResponseBody>
}
